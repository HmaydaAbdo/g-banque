import { Component, DestroyRef, OnInit, inject } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { DatePipe, DecimalPipe } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { ConfirmationService, MessageService } from 'primeng/api';
import { ButtonModule } from 'primeng/button';
import { ConfirmDialogModule } from 'primeng/confirmdialog';
import { TooltipModule } from 'primeng/tooltip';
import { Subject, catchError, of, switchMap } from 'rxjs';
import { AuthService } from '../../../../auth/services/auth.service';
import { BanqueResponse } from '../../../comptes-bancaire/dtos/BanqueResponse';
import { BanqueService } from '../../../comptes-bancaire/services/BanqueService';
import { CompteAReboursComponent } from '../../components/compte-a-rebours/compte-a-rebours.component';
import { RefusDemandesComponent } from '../../components/refus-demandes/refus-demandes.component';
import { AffectationBanque, DisponibiliteLigne, MAX_DEMANDES_PAR_LOT, StatutDemande } from '../../dtos/circuit-demande.dto';
import { DemandeCautionResponseDto, LIBELLES_MODE_DEPOT, LIBELLES_TYPE_CAUTION } from '../../dtos/demande-caution-create.dto';
import { CircuitDemandeService } from '../../services/circuit-demande.service';
import { DemandeCautionService } from '../../services/demande-caution.service';

export type Direction = 'dt' | 'daf';

const STATUT_ATTENDU: Record<Direction, StatutDemande> = { dt: 'A_VALIDER_DT', daf: 'A_VALIDER_DAF' };

/** Parts (en %) de la barre d'une ligne de caution : déjà consommé, cette demande, dépassement. */
export interface PartsLigne { encours: number; demande: number; depassement: number; }

/**
 * Écran « À valider » (GBAN-78) : ce qui attend la décision de la Direction technique (directeur Marchés) ou de la
 * Direction financière (directeur Finance), l'ouverture la plus proche en premier. On coche, puis on valide en une fois
 * ou on refuse avec un motif. La DAF choisit la banque sur chaque ligne ; la ligne de caution consommée se calcule sur
 * les demandes cochées (leurs montants s'additionnent sur une même ligne). Un dépassement est signalé, jamais bloquant.
 */
@Component({
  selector: 'app-a-valider',
  standalone: true,
  imports: [RouterLink, FormsModule, DecimalPipe, DatePipe, ButtonModule, ConfirmDialogModule, TooltipModule, CompteAReboursComponent, RefusDemandesComponent],
  providers: [ConfirmationService],
  templateUrl: './a-valider.component.html',
  styleUrl: './a-valider.component.scss',
})
export class AValiderComponent implements OnInit {
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);
  private readonly demandesService = inject(DemandeCautionService);
  private readonly circuit = inject(CircuitDemandeService);
  private readonly banqueService = inject(BanqueService);
  private readonly confirmation = inject(ConfirmationService);
  private readonly messages = inject(MessageService);
  private readonly auth = inject(AuthService);
  private readonly destroyRef = inject(DestroyRef);

  /** Directions dont l'utilisateur prend les décisions (l'administrateur a les deux). */
  readonly directions: Direction[] = [
    ...(this.auth.isSystemAdmin() || this.auth.hasDepartmentRole('MARCHES', 'DIRECTOR') ? ['dt' as const] : []),
    ...(this.auth.isSystemAdmin() || this.auth.hasDepartmentRole('Finance', 'DIRECTOR') ? ['daf' as const] : []),
  ];
  direction: Direction = 'dt';

  demandes: DemandeCautionResponseDto[] = [];
  total = 0;
  chargement = true;
  erreur = false;
  readonly coches = new Set<number>();

  banques: BanqueResponse[] = [];
  erreurBanques = false;
  /** Banque choisie par demande (null tant qu'aucune). */
  choix: Record<number, number | null> = {};
  private lignes = new Map<number, DisponibiliteLigne>();
  calcul = false;
  erreurCalcul = false;
  private readonly aCalculer = new Subject<AffectationBanque[]>();
  /** Ligne dépliée (chiffres détaillés de la ligne de caution). */
  ouverte: number | null = null;

  enCours = false;
  refusOuvert = false;
  refusIds: number[] = [];

  ngOnInit(): void {
    // Une seule requête de calcul à la fois : la dernière sélection l'emporte sur les réponses en retard.
    this.aCalculer.pipe(
      switchMap(affectations => affectations.length
        ? this.circuit.disponibilites(affectations).pipe(catchError(() => of(null)))
        : of([] as DisponibiliteLigne[])),
      takeUntilDestroyed(this.destroyRef),
    ).subscribe(lignes => {
      this.calcul = false;
      this.erreurCalcul = lignes === null;
      this.lignes = new Map((lignes ?? []).map(l => [l.demandeId, l]));
    });

    if (!this.directions.length) { this.chargement = false; return; }
    const params = this.route.snapshot.queryParamMap;
    const demandee = params.get('direction') as Direction | null;
    this.direction = demandee && this.directions.includes(demandee) ? demandee : this.directions[0];
    const ids = (params.get('ids') ?? '').split(',').map(Number).filter(id => Number.isInteger(id) && id > 0);
    this.charger(ids);
  }

  changerDirection(direction: Direction): void {
    if (direction === this.direction) return;
    this.direction = direction;
    this.router.navigate([], { relativeTo: this.route, queryParams: { direction, ids: null }, queryParamsHandling: 'merge', replaceUrl: true });
    this.coches.clear();
    this.charger();
  }

  /** Charge les demandes en attente ; `aCocher` reprend la sélection faite dans la liste. */
  charger(aCocher: number[] = []): void {
    this.chargement = true;
    this.erreur = false;
    this.ouverte = null;
    if (this.direction === 'daf') this.chargerBanques();
    const direction = this.direction;
    this.demandesService.lister(STATUT_ATTENDU[direction], '', 0, MAX_DEMANDES_PAR_LOT).subscribe({
      next: page => {
        if (direction !== this.direction) return;
        this.demandes = page.content;
        this.total = page.totalElements;
        this.chargement = false;
        const presentes = new Set(this.demandes.map(d => d.id));
        [...this.coches, ...aCocher].forEach(id => presentes.has(id) ? this.coches.add(id) : this.coches.delete(id));
        this.demandes.forEach(d => this.choix[d.id] ??= d.banqueId);
        this.calculer();
      },
      error: () => { this.chargement = false; this.erreur = true; },
    });
  }

  chargerBanques(): void {
    if (this.banques.length) return;
    this.erreurBanques = false;
    this.banqueService.getAllBanques({}, 0, 200, 'nom,asc').subscribe({
      next: page => this.banques = page.content,
      error: () => this.erreurBanques = true,
    });
  }

  get cochees(): DemandeCautionResponseDto[] { return this.demandes.filter(d => this.coches.has(d.id)); }
  get montantCoche(): number { return this.cochees.reduce((somme, d) => somme + d.montantCaution, 0); }
  get toutCoche(): boolean { return this.demandes.length > 0 && this.demandes.every(d => this.coches.has(d.id)); }
  get banquesManquantes(): number { return this.direction === 'daf' ? this.cochees.filter(d => this.choix[d.id] == null).length : 0; }
  get nbDepassements(): number { return this.cochees.filter(d => this.lignes.get(d.id)?.depassement).length; }

  idsCoches(): number[] { return this.cochees.map(d => d.id); }

  basculer(demande: DemandeCautionResponseDto): void {
    if (!this.coches.delete(demande.id)) this.coches.add(demande.id);
    this.calculer();
  }

  basculerTout(): void {
    const cocher = !this.toutCoche;
    this.demandes.forEach(d => cocher ? this.coches.add(d.id) : this.coches.delete(d.id));
    this.calculer();
  }

  /** Choisir une banque coche la demande : c'est elle qu'on s'apprête à valider. */
  choisirBanque(demande: DemandeCautionResponseDto, banqueId: number | null): void {
    this.choix[demande.id] = banqueId;
    if (banqueId !== null) this.coches.add(demande.id);
    this.calculer();
  }

  calculer(): void {
    if (this.direction !== 'daf') return;
    const affectations = this.cochees.filter(d => this.choix[d.id] != null).map(d => ({ demandeId: d.id, banqueId: this.choix[d.id] }));
    this.lignes = new Map();
    this.erreurCalcul = false;
    this.calcul = affectations.length > 0;
    this.aCalculer.next(affectations);
  }

  ligne(demandeId: number): DisponibiliteLigne | undefined { return this.lignes.get(demandeId); }

  parts(ligne: DisponibiliteLigne): PartsLigne {
    const plafond = ligne.plafond ?? 0;
    const consomme = Math.max(0, plafond - (ligne.disponibleAvant ?? 0));
    const echelle = Math.max(plafond, consomme + ligne.montantDemande, 1);
    const dansLePlafond = Math.max(0, Math.min(ligne.montantDemande, plafond - consomme));
    return {
      encours: Math.min(consomme, plafond) / echelle * 100,
      demande: dansLePlafond / echelle * 100,
      // Tout ce qui dépasse le plafond est en orange, y compris quand l'encours le dépassait déjà avant la demande.
      depassement: Math.max(0, consomme + ligne.montantDemande - plafond) / echelle * 100,
    };
  }

  deplier(demandeId: number): void { this.ouverte = this.ouverte === demandeId ? null : demandeId; }

  valider(demandes: DemandeCautionResponseDto[]): void {
    const nombre = demandes.length;
    if (!nombre) return;
    const quoi = nombre > 1 ? `les ${nombre} demandes cochées` : `la demande n° ${demandes[0].id} (${demandes[0].referenceContexte})`;
    const suite = this.direction === 'dt'
      ? `${nombre > 1 ? 'Elles passeront' : 'Elle passera'} à la Direction financière.`
      : this.nbDepassements ? `${this.nbDepassements} dépassement${this.nbDepassements > 1 ? 's' : ''} de plafond (non bloquant).` : 'Les banques choisies sont enregistrées.';
    this.confirmation.confirm({
      header: this.direction === 'dt' ? 'Validation de la Direction technique' : 'Validation de la Direction financière',
      message: `Valider ${quoi} ? ${suite}`,
      icon: 'pi pi-check-circle', acceptLabel: 'Valider', rejectLabel: 'Annuler',
      rejectButtonStyleClass: 'p-button-text p-button-secondary',
      accept: () => this.envoyerValidation(demandes),
    });
  }

  private envoyerValidation(demandes: DemandeCautionResponseDto[]): void {
    this.enCours = true;
    const validation$ = this.direction === 'dt'
      ? this.circuit.validerParDt(demandes.map(d => d.id))
      : this.circuit.validerParDaf(demandes.map(d => ({ demandeId: d.id, banqueId: this.choix[d.id] })));
    validation$.subscribe({
      next: validees => this.terminer(demandes.map(d => d.id), 'Validé', `${validees.length} demande${validees.length > 1 ? 's validées' : ' validée'}.`),
      // Le motif de l'échec est affiché par l'intercepteur ; la liste est relue (une demande a pu changer d'état).
      error: () => { this.enCours = false; this.charger(); },
    });
  }

  ouvrirRefus(ids: number[]): void {
    this.refusIds = ids;
    this.refusOuvert = true;
  }

  refuser(motif: string): void {
    this.enCours = true;
    const ids = this.refusIds;
    const refus$ = this.direction === 'dt' ? this.circuit.refuserParDt(ids, motif) : this.circuit.refuserParDaf(ids, motif);
    refus$.subscribe({
      next: refusees => {
        this.refusOuvert = false;
        this.terminer(ids, 'Refusé', `${refusees.length} demande${refusees.length > 1 ? 's refusées' : ' refusée'}.`);
      },
      error: () => { this.enCours = false; },
    });
  }

  private terminer(ids: number[], resume: string, detail: string): void {
    this.enCours = false;
    ids.forEach(id => this.coches.delete(id));
    this.messages.add({ severity: 'success', summary: resume, detail });
    this.charger();
  }

  imprimer(ids: number[]): void { this.circuit.telechargerDocument(ids).subscribe(); }
  imprimerCochees(): void { this.imprimer(this.idsCoches()); }

  nature(demande: DemandeCautionResponseDto): string { return LIBELLES_TYPE_CAUTION[demande.typeCaution] ?? demande.typeCaution; }
  depot(demande: DemandeCautionResponseDto): string { return LIBELLES_MODE_DEPOT[demande.modeDepot]; }
}
