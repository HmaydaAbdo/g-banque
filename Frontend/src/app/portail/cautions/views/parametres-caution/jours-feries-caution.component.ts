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
import { TableModule } from 'primeng/table';
import { TooltipModule } from 'primeng/tooltip';
import { SelectButtonModule } from 'primeng/selectbutton';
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

type ModeDialogue = 'confirmer' | 'ajouter' | 'retirer' | 'fete';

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

/** Samedi ou dimanche : déjà non ouvré. */
export function estWeekEnd(iso: string): boolean {
  const jour = versDate(iso).getDay();
  return jour === 0 || jour === 6;
}

/** Regroupe les jours fériés par date, dans l'ordre du calendrier. */
export function lignesParDate(jours: JourFerie[]): LigneJourFerie[] {
  const parDate = new Map<string, JourFerie[]>();
  for (const jour of jours) {
    parDate.set(jour.date, [...(parDate.get(jour.date) ?? []), jour]);
  }
  return [...parDate.entries()].sort(([a], [b]) => a.localeCompare(b))
    .map(([date, liste]) => ({ date, jours: liste, weekEnd: estWeekEnd(date) }));
}

/**
 * Jours non ouvrés du domaine Caution (GBAN-82, GBAN-89) : samedis, dimanches et jours fériés, exclus des jours ouvrés
 * pour la date souhaitée proposée, le compte à rebours et l'urgence. L'année en cours et la suivante sont enregistrées
 * chaque 1er janvier. Toute modification de l'administrateur est enregistrée aussitôt : les jours non ouvrés sont
 * réécrits et les dates souhaitées des demandes « À valider DT » recalculées ; celles qui ont changé sont affichées.
 * Finance et Marchés voient le calendrier en lecture seule.
 */
@Component({
  selector: 'app-jours-feries-caution',
  standalone: true,
  imports: [CommonModule, FormsModule, ReactiveFormsModule, ButtonModule, InputTextModule, InputNumberModule, CalendarModule,
    CheckboxModule, DialogModule, TagModule, TableModule, TooltipModule, SelectButtonModule],
  styles: [`
    :host { display: contents; }
    .jf-date { font-variant-numeric: tabular-nums; white-space: nowrap; }
    .jf-weekend td { color: var(--color-text-muted); }
    .jf-resume { font-variant-numeric: tabular-nums; }
    .jf-fleche { color: var(--color-text-muted); margin: 0 .35rem; }
  `],
  template: `
<section class="pg-section" aria-labelledby="titre-calendrier">
  <div class="pg-section__head">
    <h3 id="titre-calendrier" class="pg-section__title">Jours non ouvrés</h3>
    <div class="flex align-items-center gap-2 flex-wrap">
      <p-selectButton [options]="annees" [ngModel]="annee" (ngModelChange)="choisirAnnee($event)" [allowEmpty]="false"
                      optionLabel="label" optionValue="value" ariaLabelledBy="titre-calendrier" styleClass="p-button-sm"></p-selectButton>
      @if (estAdmin) {
        <button pButton type="button" label="Ajouter un jour férié" icon="pi pi-plus" class="p-button-outlined p-button-sm"
                (click)="ouvrirAjout()"></button>
      }
    </div>
  </div>
  <p class="pg-section__desc">
    Samedis, dimanches et jours fériés sont exclus des jours ouvrés : date souhaitée proposée, compte à rebours et urgence.
    L’année en cours et la suivante sont enregistrées automatiquement chaque 1er janvier. Les fêtes religieuses sont
    estimées d’après le calendrier hégirien ; l’administrateur confirme ou corrige chaque date dès l’annonce officielle du
    ministère des Habous. Chaque modification recalcule aussitôt les dates souhaitées des demandes « À valider DT ».
  </p>

  @if (!loading && !erreur) {
    <div class="flex align-items-center gap-2 flex-wrap text-sm jf-resume" aria-live="polite">
      @if (enregistreeLe) {
        <span class="text-700">
          {{ annee }} enregistrée le {{ enregistreeLe | date:'dd/MM/yyyy à HH:mm' }} :
          <strong class="text-900">{{ nombreWeekEnds }}</strong> samedis et dimanches,
          <strong class="text-900">{{ lignes.length }}</strong> jour{{ lignes.length > 1 ? 's' : '' }} férié{{ lignes.length > 1 ? 's' : '' }}.
        </span>
      } @else {
        <span class="text-700">{{ annee }} n’est pas encore enregistrée : jours fériés calculés, enregistrés le 1er janvier.</span>
      }
      @if (aConfirmer > 0) {
        <p-tag severity="warning" [value]="aConfirmer + ' date' + (aConfirmer > 1 ? 's' : '') + ' à confirmer'"></p-tag>
      }
    </div>
  }

  <div class="pg-table">
    <p-table [value]="erreur ? [] : lignes" [loading]="loading" dataKey="date" styleClass="p-datatable-sm" [rowHover]="true"
             [showLoader]="false" [rowTrackBy]="suivreLigne">
      <ng-template pTemplate="header">
        <tr>
          <th scope="col">Date</th>
          <th scope="col">Fête</th>
          <th scope="col">Type</th>
          <th scope="col">Statut</th>
          @if (estAdmin) { <th scope="col" class="text-center" style="width: 7rem">Actions</th> }
        </tr>
      </ng-template>
      <ng-template pTemplate="body" let-ligne>
        <tr [class.jf-weekend]="ligne.weekEnd">
          <td class="jf-date">
            {{ versDate(ligne.date) | date:'EEE dd/MM/yyyy' }}
            @if (ligne.weekEnd) {
              <i class="pi pi-info-circle ml-1 text-xs" pTooltip="Samedi ou dimanche : déjà non ouvré, le jour férié n’est pas reporté."
                 tooltipPosition="top" aria-label="Tombe un samedi ou un dimanche : sans effet sur le calcul"></i>
            }
          </td>
          <td class="text-900">{{ libelles(ligne) }}</td>
          <td>{{ types(ligne) }}</td>
          <td>
            <span class="flex align-items-center gap-1 flex-wrap">
              @for (statut of statuts(ligne); track statut) {
                <p-tag [severity]="severite(statut)" [value]="libelleStatut(statut)"></p-tag>
              }
            </span>
          </td>
          @if (estAdmin) {
            <td>
              <div class="flex align-items-center justify-content-center gap-1">
                @for (jour of ligne.jours; track jour.libelle) {
                  @if (jour.type === 'RELIGIEUSE') {
                    <button pButton type="button" icon="pi pi-pencil" [rounded]="true" [text]="true" severity="secondary"
                            [pTooltip]="'Confirmer ou corriger : ' + jour.libelle" tooltipPosition="top"
                            [attr.aria-label]="'Confirmer ou corriger ' + jour.libelle" (click)="ouvrirConfirmation(jour)"></button>
                  } @else if (jour.statut === 'AJOUTE') {
                    <button pButton type="button" icon="pi pi-trash" [rounded]="true" [text]="true" severity="danger"
                            [pTooltip]="'Retirer : ' + jour.libelle" tooltipPosition="top"
                            [attr.aria-label]="'Retirer ' + jour.libelle" (click)="ouvrirRetrait(jour)"></button>
                  }
                }
              </div>
            </td>
          }
        </tr>
      </ng-template>
      <ng-template pTemplate="loadingbody">
        <tr><td [attr.colspan]="colonnes" class="text-center p-4 text-500 text-sm">
          <i class="pi pi-spin pi-spinner mr-2" aria-hidden="true"></i>Chargement des jours fériés…</td></tr>
      </ng-template>
      <ng-template pTemplate="emptymessage">
        <tr><td [attr.colspan]="colonnes">
          @if (erreur) {
            <div class="flex flex-column align-items-center gap-2 py-4" role="alert">
              <span class="text-700 text-sm">Les jours fériés n’ont pas pu être chargés.</span>
              <button pButton type="button" label="Réessayer" icon="pi pi-refresh" class="p-button-text p-button-sm" (click)="charger()"></button>
            </div>
          } @else {
            <div class="flex flex-column align-items-center gap-1 py-4 text-center">
              <span class="text-700 text-sm font-medium">Aucun jour férié en {{ annee }}</span>
              <span class="text-500 text-sm">Toutes les fêtes sont désactivées et aucun jour n’a été ajouté.</span>
            </div>
          }
        </td></tr>
      </ng-template>
    </p-table>
  </div>
</section>

<section class="pg-section" aria-labelledby="titre-fetes">
  <div class="pg-section__head">
    <h3 id="titre-fetes" class="pg-section__title">Fêtes de chaque année</h3>
  </div>
  <p class="pg-section__desc">
    Fêtes appliquées chaque année et nombre de jours de chacune. Une fête retirée du calcul l’est pour toutes les années.
    Une fête civile dure un jour ; une fête religieuse de 1 à 5 jours.
  </p>
  <div class="pg-table">
    <p-table [value]="erreur ? [] : fetes" [loading]="loading" [showLoader]="false" dataKey="id" styleClass="p-datatable-sm" [rowHover]="true">
      <ng-template pTemplate="header">
        <tr>
          <th scope="col">Fête</th>
          <th scope="col">Type</th>
          <th scope="col">Date</th>
          <th scope="col" class="text-right">Jours</th>
          <th scope="col">Appliquée</th>
          @if (estAdmin) { <th scope="col" class="text-center" style="width: 7rem">Actions</th> }
        </tr>
      </ng-template>
      <ng-template pTemplate="body" let-fete>
        <tr>
          <td class="text-900">{{ fete.libelle }}</td>
          <td>{{ fete.type === 'CIVILE' ? 'Civile' : 'Religieuse' }}</td>
          <td>{{ fete.repere }}</td>
          <td class="text-right jf-date">{{ fete.nombreJours }}</td>
          <td><p-tag [severity]="fete.active ? 'success' : 'secondary'" [value]="fete.active ? 'Oui' : 'Non'"></p-tag></td>
          @if (estAdmin) {
            <td>
              <div class="flex justify-content-center">
                <button pButton type="button" icon="pi pi-pencil" [rounded]="true" [text]="true" severity="secondary"
                        [pTooltip]="'Modifier : ' + fete.libelle" tooltipPosition="top" [attr.aria-label]="'Modifier ' + fete.libelle"
                        (click)="ouvrirFete(fete)"></button>
              </div>
            </td>
          }
        </tr>
      </ng-template>
      <ng-template pTemplate="loadingbody">
        <tr><td [attr.colspan]="colonnesFetes" class="text-center p-4 text-500 text-sm">
          <i class="pi pi-spin pi-spinner mr-2" aria-hidden="true"></i>Chargement des fêtes…</td></tr>
      </ng-template>
      <ng-template pTemplate="emptymessage">
        <tr><td [attr.colspan]="colonnesFetes" class="text-center p-4 text-500 text-sm">
          {{ erreur ? 'Les fêtes n’ont pas pu être chargées.' : 'Aucune fête paramétrée.' }}</td></tr>
      </ng-template>
    </p-table>
  </div>
  @if (!estAdmin) { <p class="pg-section__readonly">Lecture seule : modifiable par l’administrateur système.</p> }
</section>

<p-dialog [(visible)]="dialogueVisible" [header]="titreDialogue" [modal]="true" [draggable]="false" styleClass="pg-dialog"
          [style]="{ width: '30rem' }" [breakpoints]="{ '640px': '95vw' }" (onHide)="fermer()">
  @if (mode === 'confirmer' && jourEnCours) {
    <form [formGroup]="confirmationForm" (ngSubmit)="enregistrer()" class="flex flex-column gap-1">
      <p class="m-0 mb-2 text-sm text-700">Date estimée : {{ estimationLisible }}.</p>
      <label for="premier-jour" class="text-sm font-medium text-700">Premier jour annoncé <span class="text-red-500">*</span></label>
      <p-calendar inputId="premier-jour" formControlName="premierJour" dateFormat="dd/mm/yy" [showIcon]="true" [showOnFocus]="false" appendTo="body"></p-calendar>
      @if ((jourEnCours.nombreJours ?? 1) > 1 && confirmationForm.value.premierJour) {
        <small class="text-color-secondary">Dernier jour : {{ dernierJour | date:'EEE dd/MM/yyyy' }}.</small>
      } @else {
        <small class="text-color-secondary">Date annoncée par le ministère des Habous.</small>
      }
    </form>
  }
  @if (mode === 'ajouter') {
    <form [formGroup]="ajoutForm" (ngSubmit)="enregistrer()" class="flex flex-column gap-3">
      <div class="flex flex-column gap-1">
        <label for="date-ponctuel" class="text-sm font-medium text-700">Date <span class="text-red-500">*</span></label>
        <p-calendar inputId="date-ponctuel" formControlName="date" dateFormat="dd/mm/yy" [showIcon]="true" [showOnFocus]="false" appendTo="body"></p-calendar>
        @if (ajoutForm.controls.date.invalid && ajoutForm.controls.date.touched) {
          <small class="p-error">Choisissez la date dans le calendrier.</small>
        }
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
    <p class="m-0 text-sm text-700">
      Le {{ versDate(jourEnCours.date) | date:'EEEE dd/MM/yyyy' }} (« {{ jourEnCours.libelle }} »)
      {{ estWeekEnd(jourEnCours.date) ? 'ne sera plus férié ; il reste non ouvré (samedi ou dimanche).' : 'redeviendra un jour ouvré.' }}
    </p>
  }
  @if (mode === 'fete' && feteEnCours) {
    <div class="flex flex-column gap-3">
      <div class="flex align-items-center gap-2">
        <p-checkbox [(ngModel)]="feteEnCours.active" [binary]="true" inputId="fete-active"></p-checkbox>
        <label for="fete-active" class="text-sm text-900">Appliquer cette fête chaque année</label>
      </div>
      <div class="flex flex-column gap-1">
        <label for="fete-jours" class="text-sm font-medium text-700">Nombre de jours</label>
        @if (feteEnCours.type === 'RELIGIEUSE') {
          <p-inputNumber inputId="fete-jours" [(ngModel)]="feteEnCours.nombreJours" [min]="1" [max]="5" [useGrouping]="false"
                         [inputStyle]="{ width: '6rem' }"></p-inputNumber>
          <small class="text-color-secondary">De 1 à 5 jours.</small>
        } @else {
          <span class="text-900">1 jour <small class="text-color-secondary">(fête civile)</small></span>
        }
      </div>
    </div>
  }
  <p class="m-0 mt-3 text-xs text-color-secondary">
    L’enregistrement recalcule aussitôt les dates souhaitées des demandes « À valider DT » concernées, y compris celles saisies à la main.
  </p>

  <ng-template pTemplate="footer">
    <button pButton type="button" label="Annuler" class="p-button-text p-button-secondary" (click)="dialogueVisible = false"></button>
    <button pButton type="button" [label]="mode === 'retirer' ? 'Retirer' : 'Enregistrer'" [icon]="mode === 'retirer' ? 'pi pi-trash' : 'pi pi-check'"
            [class.p-button-danger]="mode === 'retirer'" [loading]="enregistrement" [disabled]="enregistrement || !saisieValide"
            (click)="enregistrer()"></button>
  </ng-template>
</p-dialog>

<p-dialog [(visible)]="resultatVisible" header="Dates souhaitées recalculées" [modal]="true" [draggable]="false" styleClass="pg-dialog"
          [style]="{ width: '40rem' }" [breakpoints]="{ '720px': '95vw' }">
  <p class="m-0 mb-3 text-sm text-700">
    {{ changements.length }} demande{{ changements.length > 1 ? 's' : '' }} « À valider DT » change{{ changements.length > 1 ? 'nt' : '' }}
    de date souhaitée. Le compte à rebours et l’urgence suivent.
  </p>
  <div class="pg-table">
    <p-table [value]="changements" dataKey="demandeId" styleClass="p-datatable-sm" [scrollable]="true" scrollHeight="18rem">
      <ng-template pTemplate="header">
        <tr><th scope="col">Demande</th><th scope="col">Ouverture</th><th scope="col">Date souhaitée</th></tr>
      </ng-template>
      <ng-template pTemplate="body" let-c>
        <tr>
          <td>#{{ c.demandeId }} {{ c.referenceContexte }}</td>
          <td class="jf-date">{{ versDate(c.dateOuverture) | date:'dd/MM/yyyy' }}</td>
          <td class="jf-date">{{ versDate(c.ancienneDate) | date:'dd/MM/yyyy' }}<i class="pi pi-arrow-right jf-fleche text-xs" aria-label="devient"></i><strong>{{ versDate(c.nouvelleDate) | date:'dd/MM/yyyy' }}</strong></td>
        </tr>
      </ng-template>
    </p-table>
  </div>
  <ng-template pTemplate="footer">
    <button pButton type="button" label="Fermer" (click)="resultatVisible = false"></button>
  </ng-template>
</p-dialog>`
})
export class JoursFeriesCautionComponent implements OnInit {

  private readonly service = inject(ParametresCautionService);
  private readonly messageService = inject(MessageService);
  private readonly fb = inject(FormBuilder);

  readonly estAdmin = inject(AuthService).isSystemAdmin();
  readonly versDate = versDate;
  readonly estWeekEnd = estWeekEnd;
  readonly suivreLigne = (_: number, ligne: LigneJourFerie) => ligne.date;

  private readonly anneeCourante = new Date().getFullYear();
  readonly annees = [this.anneeCourante, this.anneeCourante + 1].map(a => ({ label: String(a), value: a }));
  annee = this.anneeCourante;

  loading = false;
  erreur = false;
  lignes: LigneJourFerie[] = [];
  fetes: FeteFeriee[] = [];
  aConfirmer = 0;
  enregistreeLe: string | null = null;
  nombreWeekEnds = 0;

  dialogueVisible = false;
  mode: ModeDialogue = 'confirmer';
  jourEnCours: JourFerie | null = null;
  /** Copie modifiable de la fête ouverte dans le dialogue. */
  feteEnCours: FeteFeriee | null = null;
  enregistrement = false;

  resultatVisible = false;
  changements: ChangementDateSouhaitee[] = [];

  readonly confirmationForm = this.fb.group({ premierJour: this.fb.control<Date | null>(null, Validators.required) });
  readonly ajoutForm = this.fb.nonNullable.group({
    date: this.fb.control<Date | null>(null, Validators.required),
    libelle: ['', [Validators.required, Validators.maxLength(120), Validators.pattern(/\S/)]],
  });

  get colonnes(): number {
    return this.estAdmin ? 5 : 4;
  }

  get colonnesFetes(): number {
    return this.estAdmin ? 6 : 5;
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
          this.enregistreeLe = calendrier.enregistreeLe;
          this.nombreWeekEnds = calendrier.nombreWeekEnds;
        },
        error: () => this.erreur = true,
      });
  }

  libelles(ligne: LigneJourFerie): string {
    return ligne.jours.map(j => j.libelle).join(', ');
  }

  types(ligne: LigneJourFerie): string {
    const types = [...new Set(ligne.jours.map(j => j.type === 'CIVILE' ? 'Civile' : j.type === 'RELIGIEUSE' ? 'Religieuse' : 'Ajouté'))];
    return types.join(', ');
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
      default: return this.feteEnCours?.libelle ?? '';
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
      case 'fete': {
        const f = this.feteEnCours;
        const origine = this.fetes.find(x => x.id === f?.id);
        return !!f && !!origine && Number.isInteger(f.nombreJours) && f.nombreJours >= 1 && f.nombreJours <= 5
          && (f.active !== origine.active || f.nombreJours !== origine.nombreJours);
      }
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
  }

  ouvrirFete(fete: FeteFeriee): void {
    this.ouvrir('fete', null);
    this.feteEnCours = { ...fete };
  }

  private ouvrir(mode: ModeDialogue, jour: JourFerie | null): void {
    this.mode = mode;
    this.jourEnCours = jour;
    this.feteEnCours = null;
    this.dialogueVisible = true;
  }

  fermer(): void {
    this.jourEnCours = null;
    this.feteEnCours = null;
  }

  /** Enregistre la modification : les dates souhaitées des demandes « À valider DT » sont recalculées dans la foulée. */
  enregistrer(): void {
    if (this.mode === 'ajouter') this.ajoutForm.markAllAsTouched();
    if (!this.saisieValide || this.enregistrement) return;
    this.enregistrement = true;
    this.appel().pipe(finalize(() => this.enregistrement = false)).subscribe(impact => {
      this.dialogueVisible = false;
      this.afficherEffet(impact);
      this.charger();
    });
  }

  private appel(): Observable<ImpactJoursFeries> {
    switch (this.mode) {
      case 'confirmer': {
        const jour = this.jourEnCours!;
        return this.service.confirmerFete({ feteId: jour.feteId!, anneeHegire: jour.anneeHegire!,
          premierJour: versIso(this.confirmationForm.value.premierJour!) });
      }
      case 'ajouter': {
        const saisie = this.ajoutForm.getRawValue();
        return this.service.ajouterJourFerie({ date: versIso(saisie.date!), libelle: saisie.libelle.trim() });
      }
      case 'retirer':
        return this.service.retirerJourFerie(this.jourEnCours!.ponctuelId!);
      default: {
        const modifiee = this.feteEnCours!;
        return this.service.reglerFetes(this.fetes.map(f => f.id === modifiee.id ? modifiee : f)
          .map(f => ({ id: f.id, active: f.active, nombreJours: f.nombreJours })));
      }
    }
  }

  /** Aucune date changée : un message suffit. Sinon, la liste des demandes recalculées. */
  private afficherEffet(impact: ImpactJoursFeries): void {
    if (impact.changements.length === 0) {
      this.messageService.add({ severity: 'success', summary: 'Succès', detail: 'Jours non ouvrés enregistrés : aucune date souhaitée ne change.' });
      return;
    }
    this.changements = impact.changements;
    this.resultatVisible = true;
  }
}
