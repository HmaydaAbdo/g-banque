import { Component, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormBuilder, FormsModule, ReactiveFormsModule, Validators } from '@angular/forms';
import { ButtonModule } from 'primeng/button';
import { InputTextModule } from 'primeng/inputtext';
import { InputNumberModule } from 'primeng/inputnumber';
import { CalendarModule } from 'primeng/calendar';
import { CheckboxModule } from 'primeng/checkbox';
import { DialogModule } from 'primeng/dialog';
import { TagModule } from 'primeng/tag';
import { MessageService } from 'primeng/api';
import { Observable } from 'rxjs';
import { finalize } from 'rxjs/operators';

import { AuthService } from '../../../../auth/services/auth.service';
import { ParametresCautionService } from '../../service/parametres-caution.service';
import {
  ChangementDateSouhaitee,
  FeteFeriee,
  ImpactJoursFeries,
  JourFerie,
  StatutJourFerie,
} from '../../dtos/JoursFeries';

/** Jours fériés d'une même date (une fête civile et une fête religieuse peuvent tomber le même jour). */
export interface LigneJourFerie {
  date: string;
  jours: JourFerie[];
  weekEnd: boolean;
}

type ModeDialogue = 'confirmer' | 'ajouter' | 'retirer' | 'fetes';

const LIBELLES_STATUT: Record<StatutJourFerie, string> = {
  AUTOMATIQUE: 'Automatique', ESTIMEE: 'Estimée', CONFIRMEE: 'Confirmée', AJOUTE: 'Ajouté',
};
const SEVERITE_STATUT: Record<StatutJourFerie, 'secondary' | 'warning' | 'success' | 'info'> = {
  AUTOMATIQUE: 'secondary', ESTIMEE: 'warning', CONFIRMEE: 'success', AJOUTE: 'info',
};

/** « aaaa-mm-jj » → date locale, sans décalage de fuseau. */
export function versDate(iso: string): Date {
  const [a, m, j] = iso.split('-').map(Number);
  return new Date(a, m - 1, j);
}

/** Date locale → « aaaa-mm-jj », sans décalage de fuseau. */
export function versIso(date: Date): string {
  const deux = (n: number) => String(n).padStart(2, '0');
  return `${date.getFullYear()}-${deux(date.getMonth() + 1)}-${deux(date.getDate())}`;
}

/** Regroupe les jours fériés par date, dans l'ordre du calendrier. */
export function lignesParDate(jours: JourFerie[]): LigneJourFerie[] {
  const parDate = new Map<string, JourFerie[]>();
  for (const jour of jours) {
    parDate.set(jour.date, [...(parDate.get(jour.date) ?? []), jour]);
  }
  return [...parDate.entries()].sort(([a], [b]) => a.localeCompare(b)).map(([date, liste]) => {
    const jourSemaine = versDate(date).getDay();
    return { date, jours: liste, weekEnd: jourSemaine === 0 || jourSemaine === 6 };
  });
}

/**
 * Jours fériés du domaine Caution (GBAN-82) : exclus des jours ouvrés pour la date souhaitée proposée, le compte à
 * rebours et l'urgence. Fêtes civiles connues d'office, fêtes religieuses estimées par le calendrier hégirien puis
 * confirmées ou corrigées, jours ponctuels ajoutés. Toute modification de l'administrateur passe par un aperçu des
 * dates souhaitées des demandes « À signer DT » qui changeront, puis par la confirmation qui les recalcule.
 * Finance et Marchés voient le calendrier en lecture seule.
 */
@Component({
  selector: 'app-jours-feries-caution',
  standalone: true,
  imports: [CommonModule, FormsModule, ReactiveFormsModule, ButtonModule, InputTextModule, InputNumberModule, CalendarModule,
    CheckboxModule, DialogModule, TagModule],
  styles: [`
    :host { display: contents; }
    .param-card { box-shadow: var(--shadow-sm); }
    .param-titre { font-size: var(--text-section); }
    .jf-table { width: 100%; border-collapse: collapse; font-size: var(--text-sm, .875rem); }
    .jf-table th { text-align: left; font-weight: 600; color: var(--text-color-secondary); padding: .5rem .75rem;
      border-bottom: 1px solid var(--surface-border); white-space: nowrap; }
    .jf-table td { padding: .5rem .75rem; border-bottom: 1px solid var(--surface-border); vertical-align: middle; }
    .jf-table tr:last-child td { border-bottom: none; }
    .jf-date { font-variant-numeric: tabular-nums; white-space: nowrap; }
    .jf-weekend td { color: var(--text-color-secondary); }
    .jf-weekend .jf-date { opacity: .7; }
    .jf-scroll { overflow-x: auto; }
    .jf-impact { max-height: 16rem; overflow-y: auto; }
    .jf-fleche { color: var(--text-color-secondary); margin: 0 .25rem; }
  `],
  template: `
<section class="surface-card border-round-xl border-1 surface-border p-3 param-card" aria-labelledby="titre-feries">
  <div class="flex align-items-center justify-content-between gap-2 flex-wrap mb-2">
    <h3 id="titre-feries" class="text-900 font-bold m-0 param-titre"><i class="pi pi-sun mr-2 text-500" aria-hidden="true"></i>Jours fériés</h3>
    <p-tag severity="secondary" value="Modifiable par l’administrateur"></p-tag>
  </div>
  <p class="m-0 mb-3 text-sm text-color-secondary">
    Ils sont exclus des jours ouvrés, comme les samedis et dimanches : date souhaitée proposée, compte à rebours et urgence.
    Les fêtes civiles sont connues d’office chaque année. Les fêtes religieuses sont estimées d’après le calendrier hégirien ;
    l’administrateur confirme ou corrige chaque date dès l’annonce officielle du ministère des Habous.
  </p>

  <div class="flex align-items-center justify-content-between gap-2 flex-wrap mb-3">
    <div class="flex align-items-center gap-3 flex-wrap">
      <div class="flex gap-1" role="group" aria-label="Année affichée">
        @for (a of annees; track a) {
          <button pButton type="button" class="p-button-sm" [class.p-button-outlined]="a !== annee" [label]="'' + a"
                  [attr.aria-pressed]="a === annee" (click)="choisirAnnee(a)"></button>
        }
      </div>
      @if (!loading && !erreur && aConfirmer > 0) {
        <span class="text-sm text-700"><p-tag severity="warning" value="Estimée" styleClass="mr-1"></p-tag>{{ aConfirmer }} date{{ aConfirmer > 1 ? 's' : '' }} à confirmer en {{ annee }}</span>
      }
    </div>
    @if (estAdmin) {
      <button pButton type="button" label="Ajouter un jour férié" icon="pi pi-plus" class="p-button-outlined p-button-sm"
              (click)="ouvrirAjout()"></button>
    }
  </div>

  @if (loading) {
    <div class="p-4 text-center text-500 text-sm"><i class="pi pi-spin pi-spinner mr-2" aria-hidden="true"></i>Chargement des jours fériés…</div>
  } @else if (erreur) {
    <div class="p-4 text-center text-sm" role="alert">
      <p class="m-0 mb-3 text-700">Les jours fériés n’ont pas pu être chargés.</p>
      <button pButton type="button" label="Réessayer" icon="pi pi-refresh" class="p-button-outlined" (click)="charger()"></button>
    </div>
  } @else if (lignes.length === 0) {
    <div class="p-4 text-center text-500 text-sm">Aucun jour férié en {{ annee }} : toutes les fêtes sont désactivées et aucun jour n’a été ajouté.</div>
  } @else {
    <div class="jf-scroll">
      <table class="jf-table" aria-describedby="legende-feries">
        <thead>
          <tr><th scope="col">Date</th><th scope="col">Fête</th><th scope="col">Type</th><th scope="col">Statut</th>
            @if (estAdmin) { <th scope="col"><span class="p-hidden-accessible">Action</span></th> }</tr>
        </thead>
        <tbody>
          @for (ligne of lignes; track ligne.date) {
            <tr [class.jf-weekend]="ligne.weekEnd">
              <td class="jf-date">{{ versDate(ligne.date) | date:'EEE dd/MM/yyyy' }}</td>
              <td class="text-900">{{ libelles(ligne) }}</td>
              <td>{{ types(ligne) }}</td>
              <td>
                <span class="flex align-items-center gap-1 flex-wrap">
                  @for (statut of statuts(ligne); track statut) {
                    <p-tag [severity]="severite(statut)" [value]="libelleStatut(statut)"></p-tag>
                  }
                  @if (ligne.weekEnd) { <span class="text-xs text-500">week-end</span> }
                </span>
              </td>
              @if (estAdmin) {
                <td class="text-right white-space-nowrap">
                  @for (jour of ligne.jours; track jour.libelle) {
                    @if (jour.type === 'RELIGIEUSE') {
                      <button pButton type="button" class="p-button-text p-button-sm" icon="pi pi-pencil"
                              label="Confirmer ou corriger" [attr.aria-label]="'Confirmer ou corriger ' + jour.libelle"
                              (click)="ouvrirConfirmation(jour)"></button>
                    } @else if (jour.statut === 'AJOUTE') {
                      <button pButton type="button" class="p-button-text p-button-sm p-button-danger" icon="pi pi-trash"
                              label="Retirer" [attr.aria-label]="'Retirer ' + jour.libelle" (click)="ouvrirRetrait(jour)"></button>
                    }
                  }
                </td>
              }
            </tr>
          }
        </tbody>
      </table>
    </div>
    <p id="legende-feries" class="m-0 mt-2 text-xs text-color-secondary">
      Un jour férié qui tombe un samedi ou un dimanche n’est pas reporté (ligne grisée : sans effet sur le calcul).
      Une date confirmée porte l’étiquette « Confirmée » et reste modifiable par l’administrateur. Un jour ajouté porte l’étiquette « Ajouté » et peut être retiré.
    </p>
  }
</section>

<section class="surface-card border-round-xl border-1 surface-border p-3 param-card" aria-labelledby="titre-fetes">
  <div class="flex align-items-center justify-content-between gap-2 flex-wrap mb-2">
    <h3 id="titre-fetes" class="text-900 font-bold m-0 param-titre"><i class="pi pi-list mr-2 text-500" aria-hidden="true"></i>Fêtes de chaque année</h3>
    <p-tag severity="secondary" value="Modifiable par l’administrateur"></p-tag>
  </div>
  <p class="m-0 mb-3 text-sm text-color-secondary">
    Fêtes appliquées chaque année et nombre de jours de chacune. Décocher une fête la retire du calcul dès l’enregistrement,
    pour toutes les années. La durée d’une fête civile est d’un jour ; celle d’une fête religieuse va de 1 à 5 jours.
  </p>
  @if (!loading && !erreur) {
    <div class="jf-scroll">
      <table class="jf-table">
        <thead>
          <tr><th scope="col">Appliquée</th><th scope="col">Fête</th><th scope="col">Type</th><th scope="col">Date</th><th scope="col">Jours</th></tr>
        </thead>
        <tbody>
          @for (fete of reglages; track fete.id) {
            <tr>
              <td>
                @if (estAdmin) {
                  <p-checkbox [(ngModel)]="fete.active" [binary]="true" [inputId]="'fete-' + fete.id"
                              [ariaLabel]="'Appliquer ' + fete.libelle"></p-checkbox>
                } @else {
                  {{ fete.active ? 'Oui' : 'Non' }}
                }
              </td>
              <td class="text-900"><label [attr.for]="estAdmin ? 'fete-' + fete.id : null">{{ fete.libelle }}</label></td>
              <td>{{ fete.type === 'CIVILE' ? 'Civile' : 'Religieuse' }}</td>
              <td>{{ fete.repere }}</td>
              <td>
                @if (estAdmin && fete.type === 'RELIGIEUSE') {
                  <p-inputNumber [(ngModel)]="fete.nombreJours" [min]="1" [max]="5" [showButtons]="false"
                                 [inputStyle]="{ width: '4.5rem' }" [ariaLabel]="'Nombre de jours de ' + fete.libelle"></p-inputNumber>
                } @else {
                  {{ fete.nombreJours }}
                }
              </td>
            </tr>
          }
        </tbody>
      </table>
    </div>
    @if (estAdmin) {
      <div class="flex justify-content-end align-items-center gap-3 mt-3">
        @if (!fetesModifiees) { <span class="text-sm text-500">Aucune modification</span> }
        <button pButton type="button" label="Enregistrer les fêtes" icon="pi pi-check" [disabled]="!fetesModifiees || !fetesValides"
                (click)="ouvrirReglageFetes()"></button>
      </div>
    }
  }
</section>

<p-dialog [(visible)]="dialogueVisible" [header]="titreDialogue" [modal]="true" [draggable]="false" styleClass="pg-dialog"
          [style]="{ width: '34rem' }" [breakpoints]="{ '640px': '95vw' }" (onHide)="fermer()">
  @if (mode === 'confirmer' && jourEnCours) {
    <p class="m-0 mb-3 text-sm text-700">
      Date estimée : {{ estimationLisible }}. Saisissez la date annoncée par le ministère des Habous.
    </p>
    <form [formGroup]="confirmationForm" class="flex flex-column gap-1 mb-3">
      <label for="premier-jour" class="text-sm font-medium text-700">Premier jour <span class="text-red-500">*</span></label>
      <p-calendar inputId="premier-jour" formControlName="premierJour" dateFormat="dd/mm/yy" [showIcon]="true" appendTo="body"
                  (onSelect)="apercu()"></p-calendar>
      @if ((jourEnCours.nombreJours ?? 1) > 1 && confirmationForm.value.premierJour) {
        <small class="text-color-secondary">Dernier jour : {{ dernierJour | date:'EEE dd/MM/yyyy' }}.</small>
      }
    </form>
  }
  @if (mode === 'ajouter') {
    <form [formGroup]="ajoutForm" class="flex flex-column gap-3 mb-3">
      <div class="flex flex-column gap-1">
        <label for="date-ponctuel" class="text-sm font-medium text-700">Date <span class="text-red-500">*</span></label>
        <p-calendar inputId="date-ponctuel" formControlName="date" dateFormat="dd/mm/yy" [showIcon]="true" appendTo="body"
                   ></p-calendar>
      </div>
      <div class="flex flex-column gap-1">
        <label for="libelle-ponctuel" class="text-sm font-medium text-700">Libellé <span class="text-red-500">*</span></label>
        <input pInputText id="libelle-ponctuel" formControlName="libelle" maxlength="120" placeholder="Pont, jour décrété…" />
        @if (ajoutForm.controls.libelle.invalid && ajoutForm.controls.libelle.touched) {
          <small class="p-error">Saisissez un libellé (120 caractères au plus).</small>
        }
      </div>
    </form>
  }
  @if (mode === 'retirer' && jourEnCours) {
    <p class="m-0 mb-3 text-sm text-700">
      Le {{ versDate(jourEnCours.date) | date:'EEEE dd/MM/yyyy' }} (« {{ jourEnCours.libelle }} ») redeviendra un jour ouvré.
    </p>
  }
  @if (mode === 'fetes') {
    <p class="m-0 mb-3 text-sm text-700">Les fêtes cochées et leur nombre de jours s’appliquent à toutes les années.</p>
  }

  <div aria-live="polite">
    @if (chargementApercu) {
      <p class="m-0 text-sm text-500"><i class="pi pi-spin pi-spinner mr-2" aria-hidden="true"></i>Calcul de l’effet sur les demandes…</p>
    } @else if (impact) {
      <h4 class="m-0 mb-1 text-sm font-bold text-900">Effet sur les demandes « À signer DT »</h4>
      @if (impact.changements.length === 0) {
        <p class="m-0 text-sm text-color-secondary">Aucune date souhaitée ne change.</p>
      } @else {
        <p class="m-0 mb-2 text-sm text-color-secondary">
          {{ impact.changements.length }} date{{ impact.changements.length > 1 ? 's souhaitées seront recalculées' : ' souhaitée sera recalculée' }},
          y compris celles saisies à la main. Le compte à rebours et l’urgence suivent. Les demandes dont la date ne change pas ne sont pas listées.
        </p>
        <div class="jf-impact">
          <table class="jf-table">
            <thead><tr><th scope="col">Demande</th><th scope="col">Ouverture</th><th scope="col">Date souhaitée</th></tr></thead>
            <tbody>
              @for (c of impact.changements; track c.demandeId) {
                <tr>
                  <td>#{{ c.demandeId }} · {{ c.referenceContexte }}</td>
                  <td class="jf-date">{{ versDate(c.dateOuverture) | date:'EEE dd/MM/yyyy' }}</td>
                  <td class="jf-date">{{ versDate(c.ancienneDate) | date:'dd/MM/yyyy' }}<span class="jf-fleche" aria-label="devient">→</span><strong>{{ versDate(c.nouvelleDate) | date:'dd/MM/yyyy' }}</strong></td>
                </tr>
              }
            </tbody>
          </table>
        </div>
      }
    }
  </div>

  <ng-template pTemplate="footer">
    <button pButton type="button" label="Annuler" icon="pi pi-times" class="p-button-text p-button-secondary" (click)="dialogueVisible = false"></button>
    @if (!impact) {
      <button pButton type="button" label="Voir l’effet" icon="pi pi-eye" [loading]="chargementApercu"
              [disabled]="chargementApercu || !saisieValide" (click)="apercu()"></button>
    } @else {
      <button pButton type="button" [label]="mode === 'retirer' ? 'Retirer et recalculer' : 'Confirmer et recalculer'" icon="pi pi-check"
              [loading]="enregistrement" [disabled]="enregistrement" (click)="enregistrer()"></button>
    }
  </ng-template>
</p-dialog>`
})
export class JoursFeriesCautionComponent implements OnInit {

  private readonly service = inject(ParametresCautionService);
  private readonly auth = inject(AuthService);
  private readonly messageService = inject(MessageService);
  private readonly fb = inject(FormBuilder);

  readonly estAdmin = this.auth.isSystemAdmin();
  readonly versDate = versDate;

  private readonly anneeCourante = new Date().getFullYear();
  readonly annees = [this.anneeCourante, this.anneeCourante + 1];
  annee = this.anneeCourante;

  loading = false;
  erreur = false;
  lignes: LigneJourFerie[] = [];
  aConfirmer = 0;
  /** Fêtes telles qu'enregistrées, et copie modifiable par l'administrateur. */
  private fetes: FeteFeriee[] = [];
  reglages: FeteFeriee[] = [];

  dialogueVisible = false;
  mode: ModeDialogue = 'confirmer';
  jourEnCours: JourFerie | null = null;
  impact: ImpactJoursFeries | null = null;
  chargementApercu = false;
  enregistrement = false;

  readonly confirmationForm = this.fb.group({ premierJour: this.fb.control<Date | null>(null, Validators.required) });
  readonly ajoutForm = this.fb.nonNullable.group({
    date: this.fb.control<Date | null>(null, Validators.required),
    libelle: ['', [Validators.required, Validators.maxLength(120), Validators.pattern(/\S/)]],
  });

  constructor() {
    // toute saisie rend l'aperçu affiché caduc
    this.confirmationForm.valueChanges.subscribe(() => this.impact = null);
    this.ajoutForm.valueChanges.subscribe(() => this.impact = null);
  }

  ngOnInit(): void {
    this.charger();
  }

  choisirAnnee(annee: number): void {
    if (annee === this.annee) return;
    this.annee = annee;
    this.charger();
  }

  charger(): void {
    this.loading = true;
    this.erreur = false;
    this.service.getJoursFeries(this.annee)
      .pipe(finalize(() => this.loading = false))
      .subscribe({
        next: calendrier => {
          this.lignes = lignesParDate(calendrier.jours);
          this.aConfirmer = calendrier.jours.filter(j => j.statut === 'ESTIMEE').length;
          this.fetes = calendrier.fetes;
          this.reglages = calendrier.fetes.map(f => ({ ...f }));
        },
        error: () => this.erreur = true,
      });
  }

  libelles(ligne: LigneJourFerie): string {
    return ligne.jours.map(j => j.libelle).join(' · ');
  }

  types(ligne: LigneJourFerie): string {
    const types = [...new Set(ligne.jours.map(j => j.type === 'CIVILE' ? 'Civile' : j.type === 'RELIGIEUSE' ? 'Religieuse' : 'Ajouté'))];
    return types.join(' · ');
  }

  statuts(ligne: LigneJourFerie): StatutJourFerie[] {
    return [...new Set(ligne.jours.map(j => j.statut))];
  }

  libelleStatut(statut: StatutJourFerie): string {
    return LIBELLES_STATUT[statut];
  }

  severite(statut: StatutJourFerie): 'secondary' | 'warning' | 'success' | 'info' {
    return SEVERITE_STATUT[statut];
  }

  get fetesModifiees(): boolean {
    return this.reglages.some((r, i) => r.active !== this.fetes[i]?.active || r.nombreJours !== this.fetes[i]?.nombreJours);
  }

  get fetesValides(): boolean {
    return this.reglages.every(r => Number.isInteger(r.nombreJours) && r.nombreJours >= 1 && r.nombreJours <= 5);
  }

  get titreDialogue(): string {
    switch (this.mode) {
      case 'confirmer': {
        const jour = this.jourEnCours;
        if (!jour) return '';
        const fete = jour.libelle.replace(/ \((1er|\d+e) jour\)$/, '');
        return `${fete} ${versDate(jour.premierJour ?? jour.date).getFullYear()} : confirmer ou corriger`;
      }
      case 'ajouter': return 'Ajouter un jour férié';
      case 'retirer': return 'Retirer un jour férié';
      default: return 'Enregistrer les fêtes';
    }
  }

  get estimationLisible(): string {
    const jour = this.jourEnCours;
    if (!jour?.premierJourEstime) return '';
    const debut = versDate(jour.premierJourEstime);
    const n = jour.nombreJours ?? 1;
    const format = (d: Date) => d.toLocaleDateString('fr-FR', { weekday: 'short', day: '2-digit', month: '2-digit', year: 'numeric' });
    if (n === 1) return format(debut);
    const fin = new Date(debut.getFullYear(), debut.getMonth(), debut.getDate() + n - 1);
    return `du ${format(debut)} au ${format(fin)}`;
  }

  get dernierJour(): Date | null {
    const debut = this.confirmationForm.value.premierJour;
    if (!debut || !this.jourEnCours) return null;
    return new Date(debut.getFullYear(), debut.getMonth(), debut.getDate() + (this.jourEnCours.nombreJours ?? 1) - 1);
  }

  get saisieValide(): boolean {
    switch (this.mode) {
      case 'confirmer': return this.confirmationForm.valid;
      case 'ajouter': return this.ajoutForm.valid;
      default: return true;
    }
  }

  ouvrirConfirmation(jour: JourFerie): void {
    this.ouvrir('confirmer', jour);
    this.confirmationForm.reset({ premierJour: jour.premierJour ? versDate(jour.premierJour) : null });
  }

  ouvrirAjout(): void {
    this.ouvrir('ajouter', null);
    this.ajoutForm.reset({ date: null, libelle: '' });
  }

  ouvrirRetrait(jour: JourFerie): void {
    this.ouvrir('retirer', jour);
    this.apercu();
  }

  ouvrirReglageFetes(): void {
    this.ouvrir('fetes', null);
    this.apercu();
  }

  private ouvrir(mode: ModeDialogue, jour: JourFerie | null): void {
    this.mode = mode;
    this.jourEnCours = jour;
    this.impact = null;
    this.dialogueVisible = true;
  }

  fermer(): void {
    this.jourEnCours = null;
    this.impact = null;
  }

  /** Effet de la modification sur les demandes « À signer DT », sans rien enregistrer. */
  apercu(): void {
    if (this.mode === 'ajouter') this.ajoutForm.markAllAsTouched();
    if (!this.saisieValide) return;
    this.impact = null;
    this.chargementApercu = true;
    this.appel(true).pipe(finalize(() => this.chargementApercu = false))
      .subscribe({ next: impact => this.impact = impact, error: () => this.impact = null });
  }

  enregistrer(): void {
    this.enregistrement = true;
    this.appel(false).pipe(finalize(() => this.enregistrement = false)).subscribe(impact => {
      this.dialogueVisible = false;
      this.messageService.add({ severity: 'success', summary: 'Succès', detail: this.messageSucces(impact.changements) });
      this.charger();
    });
  }

  private appel(apercu: boolean): Observable<ImpactJoursFeries> {
    switch (this.mode) {
      case 'confirmer': {
        const jour = this.jourEnCours!;
        return this.service.confirmerFete({ feteId: jour.feteId!, anneeHegire: jour.anneeHegire!,
          premierJour: versIso(this.confirmationForm.value.premierJour!) }, apercu);
      }
      case 'ajouter': {
        const saisie = this.ajoutForm.getRawValue();
        return this.service.ajouterJourFerie({ date: versIso(saisie.date!), libelle: saisie.libelle.trim() }, apercu);
      }
      case 'retirer':
        return this.service.retirerJourFerie(this.jourEnCours!.ponctuelId!, apercu);
      default:
        return this.service.reglerFetes(this.reglages.map(r => ({ id: r.id, active: r.active, nombreJours: r.nombreJours })), apercu);
    }
  }

  private messageSucces(changements: ChangementDateSouhaitee[]): string {
    const n = changements.length;
    const effet = n === 0 ? 'aucune date souhaitée ne change' : `${n} date${n > 1 ? 's souhaitées recalculées' : ' souhaitée recalculée'}`;
    return `Jours fériés enregistrés : ${effet}.`;
  }
}
