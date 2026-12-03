import { Component, OnInit, inject } from '@angular/core';
import { DatePipe, DecimalPipe } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { MessageService } from 'primeng/api';
import { forkJoin } from 'rxjs';
import { BanqueResponse } from '../../../comptes-bancaire/dtos/BanqueResponse';
import { BanqueService } from '../../../comptes-bancaire/services/BanqueService';
import { DemandeCautionResponseDto, LIBELLES_TYPE_CAUTION } from '../../dtos/demande-caution-create.dto';
import { AffectationBanque, DisponibiliteLigne, MAX_DEMANDES_PAR_LOT } from '../../dtos/circuit-demande.dto';
import { DemandeCautionService } from '../../services/demande-caution.service';
import { CircuitDemandeService } from '../../services/circuit-demande.service';
import { RefusDemandesComponent } from '../../components/refus-demandes/refus-demandes.component';

/**
 * Validation de la Direction financière (DAF) pour une ou plusieurs demandes « À valider DAF » : une étape par caution
 * pour choisir sa banque, avec la situation de la ligne de caution consommée (plafond, encours, disponible avant et
 * après), puis un récapitulatif d'où la DAF valide l'ensemble ou le refuse avec un motif. Un dépassement est signalé,
 * jamais bloquant ; les demandes qui consomment la même ligne s'additionnent dans le calcul du disponible.
 */
@Component({
  selector: 'app-validation-daf',
  standalone: true,
  imports: [RouterLink, FormsModule, DecimalPipe, DatePipe, RefusDemandesComponent],
  template: `
    @if (demandes.length) {
      <main class="page">
        <a class="retour" routerLink="/portail/demandes-caution"><i class="pi pi-arrow-left" aria-hidden="true"></i> Demandes de caution</a>
        <header class="heading">
          <p class="eyebrow">CAUTIONS · VALIDATION DE LA DIRECTION FINANCIÈRE</p>
          <h1>Choisir les banques et valider</h1>
          <p>Choisissez la banque de chaque caution. G-Banque vous montre la ligne de caution concernée et ce qu’il en restera, puis vous validez l’ensemble.</p>
        </header>

        <nav class="etapes" aria-label="Étapes">
          @for (demande of demandes; track demande.id; let i = $index) {
            <button type="button" [class.actif]="etape === i" [class.fait]="choix[demande.id] !== null && etape !== i" [class.alerte]="dispo(demande.id)?.depassement" (click)="aller(i)" [attr.aria-label]="'Caution ' + (i + 1)">{{ i + 1 }}</button>
          }
          <button type="button" class="recap" [class.actif]="etape === demandes.length" (click)="aller(demandes.length)">Récapitulatif</button>
        </nav>
        <p class="compteur"><strong>{{ nbChoisies }} / {{ demandes.length }}</strong> banque{{ demandes.length > 1 ? 's' : '' }} choisie{{ nbChoisies > 1 ? 's' : '' }}</p>

        @if (etape < demandes.length) {
          @for (demande of [demandes[etape]]; track demande.id) {
          <section class="carte" aria-live="polite">
            <div class="tete">
              <span class="rang">Caution {{ etape + 1 }} sur {{ demandes.length }}</span>
              <span class="badge">DC-{{ demande.id }}</span>
            </div>
            <h2>{{ demande.referenceContexte }}</h2>
            <p class="objet">{{ demande.nomMarche }}@if (demande.fournisseur) { · Fournisseur {{ demande.fournisseur }} }</p>
            <dl class="faits">
              <div><dt>Nature</dt><dd>{{ nature(demande) }}</dd></div>
              <div><dt>Montant demandé</dt><dd>{{ demande.montantCaution | number:'1.2-2' }} MAD</dd></div>
              <div><dt>Date souhaitée</dt><dd>{{ demande.dateSouhaitee | date:'dd/MM/yyyy' }}</dd></div>
              <div><dt>Modèle</dt><dd>{{ demande.modeleCaution === 'STANDARD' ? 'Standard de la banque' : 'Spécifique (exemple joint)' }}</dd></div>
              <div><dt>Validée par la DT</dt><dd>{{ demande.validationDtPar }}@if (demande.validationDtLe) { · {{ demande.validationDtLe | date:'dd/MM/yyyy' }} }</dd></div>
            </dl>

            <label class="champ">
              <span>Banque choisie <b aria-hidden="true">*</b></span>
              <select [ngModel]="choix[demande.id]" (ngModelChange)="choisir(demande, $event)">
                <option [ngValue]="null">— Choisir une banque —</option>
                @for (banque of banques; track banque.id) { <option [ngValue]="banque.id">{{ banque.nom }}</option> }
              </select>
            </label>

            @if (dispo(demande.id); as l) {
              @if (!l.ligneTrouvee) {
                <div class="ligne neutre"><i class="pi pi-info-circle" aria-hidden="true"></i><div><strong>Ligne non trouvée</strong><p>{{ l.message }}</p></div></div>
              } @else {
                <div class="ligne" [class.depasse]="l.depassement">
                  <div class="ligne-titre"><i class="pi" [class.pi-exclamation-triangle]="l.depassement" [class.pi-check-circle]="!l.depassement" aria-hidden="true"></i>
                    <strong>{{ l.natureLibelle }} — {{ l.banqueNom }}</strong><span class="type">{{ l.typeLigne === 'SPECIFIQUE' ? 'Ligne du marché' : 'Ligne générale' }}</span></div>
                  <div class="chiffres">
                    <div><span>Plafond</span><b>{{ l.plafond | number:'1.2-2' }}</b></div>
                    <div><span>Encours actuel</span><b>{{ l.encoursActuel | number:'1.2-2' }}</b></div>
                    <div><span>Disponible avant</span><b>{{ l.disponibleAvant | number:'1.2-2' }}</b></div>
                    <div><span>Cette caution</span><b>− {{ l.montantDemande | number:'1.2-2' }}</b></div>
                    <div class="reste"><span>Disponible après</span><b [class.negatif]="l.depassement">{{ l.disponibleApres | number:'1.2-2' }}</b></div>
                  </div>
                  @if (l.depassement) { <p class="msg">{{ l.message }}</p> }
                  @else { <p class="msg ok">Le plafond de la ligne est respecté. Montants en MAD.</p> }
                </div>
              }
            } @else if (choix[demande.id] !== null && calcul) { <p class="aide" role="status">Calcul de la ligne de caution…</p> }
          </section>
          }
          <footer class="nav">
            <button type="button" class="bouton secondaire" [disabled]="etape === 0" (click)="aller(etape - 1)"><i class="pi pi-arrow-left" aria-hidden="true"></i> Précédent</button>
            <button type="button" class="bouton" (click)="aller(etape + 1)">{{ etape === demandes.length - 1 ? 'Récapitulatif' : 'Suivant' }} <i class="pi pi-arrow-right" aria-hidden="true"></i></button>
          </footer>
        } @else {
          <section class="carte">
            <h2>Récapitulatif</h2>
            @if (nbDepassements) { <p class="msg alerte"><i class="pi pi-exclamation-triangle" aria-hidden="true"></i> {{ nbDepassements }} caution{{ nbDepassements > 1 ? 's dépassent' : ' dépasse' }} le plafond de leur ligne. Ce n’est pas bloquant.</p> }
            @if (nbChoisies < demandes.length) { <p class="msg alerte"><i class="pi pi-info-circle" aria-hidden="true"></i> {{ demandes.length - nbChoisies }} banque{{ demandes.length - nbChoisies > 1 ? 's restent' : ' reste' }} à choisir avant de valider.</p> }
            <div class="table-wrap"><table>
              <thead><tr><th>Réf.</th><th>Numéro · objet</th><th>Nature</th><th class="chiffre">Montant</th><th>Banque</th><th class="chiffre">Disponible après</th></tr></thead>
              <tbody>
                @for (demande of demandes; track demande.id; let i = $index) {
                  <tr [class.depasse]="dispo(demande.id)?.depassement" (click)="aller(i)">
                    <td>DC-{{ demande.id }}</td><td><strong>{{ demande.referenceContexte }}</strong><small>{{ demande.nomMarche }}</small></td><td>{{ nature(demande) }}</td><td class="chiffre">{{ demande.montantCaution | number:'1.2-2' }}</td>
                    <td>{{ nomBanque(choix[demande.id]) }}</td>
                    <td class="chiffre">@if (dispo(demande.id); as l) { @if (l.ligneTrouvee) { <span [class.negatif]="l.depassement">{{ l.disponibleApres | number:'1.2-2' }}</span> } @else { <span class="aide">pas de ligne</span> } } @else { — }</td>
                  </tr>
                }
              </tbody>
            </table></div>
            <p class="aide">Après votre validation, une demande à dépôt physique passe « À récupérer par secrétariat », une demande à dépôt électronique « À déposer sur le portail ».</p>
          </section>
          <footer class="nav">
            <button type="button" class="bouton secondaire" (click)="aller(demandes.length - 1)"><i class="pi pi-arrow-left" aria-hidden="true"></i> Précédent</button>
            <span class="actions-fin">
              <button type="button" class="bouton danger-contour" [disabled]="enCours" (click)="refusOuvert = true"><i class="pi pi-times-circle" aria-hidden="true"></i> Refuser</button>
              <button type="button" class="bouton" [disabled]="enCours || nbChoisies < demandes.length" (click)="valider()"><i class="pi pi-check" aria-hidden="true"></i> {{ enCours ? 'Validation…' : 'Valider ' + (demandes.length > 1 ? 'les ' + demandes.length + ' demandes' : 'la demande') }}</button>
            </span>
          </footer>
        }
        <app-refus-demandes [(visible)]="refusOuvert" [nombre]="demandes.length" [enCours]="enCours" (confirmer)="refuser($event)"></app-refus-demandes>
      </main>
    } @else if (erreur) {
      <main class="page"><p class="msg alerte" role="alert">{{ erreur }}</p><a routerLink="/portail/demandes-caution">Retour aux demandes</a></main>
    } @else {
      <main class="page"><p role="status">Chargement…</p></main>
    }`,
  styles: [`:host{display:block;height:100%;overflow:auto}.page{max-width:960px;margin:auto;padding:1.5rem;display:grid;gap:1.1rem;color:var(--text-color)}.retour{color:var(--primary-color);text-decoration:none;display:inline-flex;gap:.4rem;align-items:center}.heading h1{margin:0;font-size:1.7rem}.heading p{color:var(--text-color-secondary);margin:.3rem 0 0}.eyebrow{font-size:.75rem;letter-spacing:.08em;font-weight:700;margin:0 0 .4rem!important}.etapes{display:flex;gap:.5rem;flex-wrap:wrap;align-items:center}.etapes button{min-width:2.4rem;height:2.4rem;border-radius:999px;border:2px solid var(--surface-border);background:var(--surface-card);color:var(--text-color-secondary);font:inherit;font-weight:700;cursor:pointer}.etapes button.fait{border-color:var(--green-600);color:var(--green-700,var(--green-600))}.etapes button.alerte{border-color:var(--orange-500,#f59e0b);color:var(--orange-600,#d97706)}.etapes button.actif{background:var(--primary-color);border-color:var(--primary-color);color:var(--primary-color-text)}.etapes .recap{padding:0 1rem;margin-left:.4rem}.compteur{margin:0;color:var(--text-color-secondary)}.carte{background:var(--surface-card);border:1px solid var(--surface-border);border-radius:var(--border-radius);padding:1.4rem;display:grid;gap:.9rem}.carte h2{margin:0}.tete{display:flex;justify-content:space-between;align-items:center}.rang{font-size:.78rem;letter-spacing:.05em;text-transform:uppercase;color:var(--text-color-secondary);font-weight:700}.badge{background:var(--surface-ground);border-radius:999px;padding:.2rem .65rem;font-size:.8rem;font-weight:700}.objet{margin:-.5rem 0 0;color:var(--text-color-secondary)}.faits{display:grid;grid-template-columns:repeat(auto-fit,minmax(10rem,1fr));gap:.8rem;margin:0}.faits dt{font-size:.75rem;color:var(--text-color-secondary)}.faits dd{margin:.1rem 0 0;font-weight:600}.champ{display:grid;gap:.35rem}.champ select{padding:.7rem;border:1px solid var(--surface-border);border-radius:var(--border-radius);background:var(--surface-card);color:var(--text-color);font:inherit}.ligne{border:1px solid var(--green-500,#22c55e);border-radius:var(--border-radius);padding:1rem;display:grid;gap:.8rem;background:color-mix(in srgb,var(--green-500,#22c55e) 6%,var(--surface-card))}.ligne.depasse{border-color:var(--orange-500,#f59e0b);background:color-mix(in srgb,var(--orange-500,#f59e0b) 10%,var(--surface-card))}.ligne.neutre{display:flex;gap:.8rem;border-color:var(--surface-border);background:var(--surface-ground)}.ligne.neutre p{margin:.2rem 0 0}.ligne-titre{display:flex;gap:.6rem;align-items:center;flex-wrap:wrap}.type{margin-left:auto;font-size:.78rem;color:var(--text-color-secondary)}.chiffres{display:grid;grid-template-columns:repeat(auto-fit,minmax(8.5rem,1fr));gap:.6rem}.chiffres div{display:grid}.chiffres span{font-size:.75rem;color:var(--text-color-secondary)}.chiffres b{font-size:1.05rem;font-variant-numeric:tabular-nums}.reste{border-left:3px solid var(--primary-color);padding-left:.6rem}.negatif{color:var(--red-600)}.msg{margin:0;font-size:.9rem}.msg.ok{color:var(--text-color-secondary)}.msg.alerte{padding:.7rem 1rem;border-radius:var(--border-radius);background:color-mix(in srgb,var(--orange-500,#f59e0b) 14%,var(--surface-card));display:flex;gap:.6rem}.aide{color:var(--text-color-secondary);margin:0}.nav{display:flex;justify-content:space-between;gap:1rem;flex-wrap:wrap}.actions-fin{display:flex;gap:.75rem;flex-wrap:wrap}.bouton{display:inline-flex;gap:.5rem;align-items:center;border:0;background:var(--primary-color);color:var(--primary-color-text);padding:.75rem 1.1rem;border-radius:var(--border-radius);font:inherit;font-weight:700;cursor:pointer}.bouton.secondaire{background:transparent;color:var(--primary-color);border:1px solid var(--primary-color)}.bouton.danger-contour{background:transparent;color:var(--red-600,#dc2626);border:1px solid var(--red-600,#dc2626)}.bouton:disabled{opacity:.5;cursor:default}.table-wrap{overflow:auto}table{width:100%;border-collapse:collapse}th,td{text-align:left;padding:.7rem .55rem;border-bottom:1px solid var(--surface-border)}th{font-size:.78rem;color:var(--text-color-secondary)}tbody tr{cursor:pointer}tbody tr.depasse td{background:color-mix(in srgb,var(--orange-500,#f59e0b) 8%,transparent)}td small{display:block;color:var(--text-color-secondary)}.chiffre{text-align:right;white-space:nowrap}@media(max-width:700px){.page{padding:1rem}.nav,.actions-fin{flex-direction:column-reverse;width:100%}.bouton{justify-content:center}}`],
})
export class ValidationDafComponent implements OnInit {
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);
  private readonly demandesService = inject(DemandeCautionService);
  private readonly circuit = inject(CircuitDemandeService);
  private readonly banqueService = inject(BanqueService);
  private readonly messages = inject(MessageService);

  demandes: DemandeCautionResponseDto[] = [];
  banques: BanqueResponse[] = [];
  /** Banque choisie pour chaque demande (null tant qu'aucune). */
  choix: Record<number, number | null> = {};
  private dispos = new Map<number, DisponibiliteLigne>();
  etape = 0;
  erreur = '';
  calcul = false;
  enCours = false;
  refusOuvert = false;

  get nbChoisies(): number { return Object.values(this.choix).filter(b => b !== null).length; }
  get nbDepassements(): number { return [...this.dispos.values()].filter(l => l.depassement).length; }

  ngOnInit(): void {
    const ids = (this.route.snapshot.queryParamMap.get('ids') ?? '').split(',').map(Number).filter(id => Number.isInteger(id) && id > 0);
    if (!ids.length || ids.length > MAX_DEMANDES_PAR_LOT) {
      this.erreur = `Sélectionnez entre 1 et ${MAX_DEMANDES_PAR_LOT} demandes « À valider DAF » dans la liste.`;
      return;
    }
    this.banqueService.getAllBanques({}, 0, 200, 'nom,asc').subscribe(page => this.banques = page.content);
    forkJoin(ids.map(id => this.demandesService.consulter(id))).subscribe({
      next: demandes => {
        const horsEtat = demandes.filter(d => d.statut !== 'A_VALIDER_DAF');
        if (horsEtat.length) {
          this.erreur = `Ces demandes ne sont plus « À valider DAF » : ${horsEtat.map(d => 'DC-' + d.id).join(', ')}. Revenez à la liste.`;
          return;
        }
        this.demandes = [...demandes].sort((a, b) => a.id - b.id);
        this.demandes.forEach(d => this.choix[d.id] = d.banqueId);
        this.actualiser();
      },
      error: () => this.erreur = 'Impossible de charger ces demandes. Vérifiez qu’elles existent encore.',
    });
  }

  nature(demande: DemandeCautionResponseDto): string { return LIBELLES_TYPE_CAUTION[demande.typeCaution]; }
  dispo(demandeId: number): DisponibiliteLigne | undefined { return this.dispos.get(demandeId); }
  nomBanque(id: number | null | undefined): string { return id == null ? '—' : this.banques.find(b => b.id === id)?.nom ?? '—'; }
  aller(etape: number): void { this.etape = Math.max(0, Math.min(etape, this.demandes.length)); }

  choisir(demande: DemandeCautionResponseDto, banqueId: number | null): void {
    this.choix[demande.id] = banqueId;
    this.actualiser();
  }

  /** Recalcule la situation de toutes les lignes : le montant d'une caution réduit le disponible de la suivante sur la même ligne. */
  private actualiser(): void {
    const affectations = this.affectations();
    this.dispos = new Map([...this.dispos].filter(([id]) => this.choix[id] != null));
    if (!affectations.some(a => a.banqueId !== null)) { this.dispos.clear(); return; }
    this.calcul = true;
    this.circuit.disponibilites(affectations).subscribe({
      next: lignes => { this.dispos = new Map(lignes.map(l => [l.demandeId, l])); this.calcul = false; },
      error: () => { this.calcul = false; },
    });
  }

  private affectations(): AffectationBanque[] {
    return this.demandes.map(d => ({ demandeId: d.id, banqueId: this.choix[d.id] ?? null }));
  }

  valider(): void {
    this.enCours = true;
    this.circuit.validerParDaf(this.affectations()).subscribe({
      next: validees => {
        this.messages.add({ severity: 'success', summary: 'Validé', detail: `${validees.length} demande${validees.length > 1 ? 's validées' : ' validée'} par la Direction financière.` });
        this.router.navigate(['/portail/demandes-caution']);
      },
      error: () => { this.enCours = false; },
    });
  }

  refuser(motif: string): void {
    this.enCours = true;
    this.circuit.refuserParDaf(this.demandes.map(d => d.id), motif).subscribe({
      next: refusees => {
        this.refusOuvert = false;
        this.messages.add({ severity: 'success', summary: 'Refusé', detail: `${refusees.length} demande${refusees.length > 1 ? 's refusées' : ' refusée'}.` });
        this.router.navigate(['/portail/demandes-caution']);
      },
      error: () => { this.enCours = false; },
    });
  }
}
