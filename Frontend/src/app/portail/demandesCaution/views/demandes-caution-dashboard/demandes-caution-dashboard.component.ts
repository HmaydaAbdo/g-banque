import { Component, OnInit, ViewChild, inject } from '@angular/core';
import { DatePipe, DecimalPipe, LowerCasePipe } from '@angular/common';
import { Router, RouterLink, ActivatedRoute } from '@angular/router';
import { forkJoin } from 'rxjs';
import { DemandeCautionResponseDto, LIBELLES_MODE_DEPOT, LIBELLES_TYPE_CAUTION, ModeDepot } from '../../dtos/demande-caution-create.dto';
import { AIDES_STATUT, LIBELLES_STATUT, MAX_DEMANDES_PAR_LOT, SEVERITES_STATUT, STATUTS_APRES_DAF, STATUTS_DU_CIRCUIT, StatutDemande } from '../../dtos/circuit-demande.dto';
import { DemandeCautionService } from '../../services/demande-caution.service';
import { CircuitDemandeService } from '../../services/circuit-demande.service';
import { ConfirmDialogModule } from 'primeng/confirmdialog';
import { ConfirmationService, MenuItem, MessageService } from 'primeng/api';
import { SplitButtonModule } from 'primeng/splitbutton';
import { ButtonModule } from 'primeng/button';
import { TableModule, TablePageEvent } from 'primeng/table';
import { TagModule } from 'primeng/tag';
import { TooltipModule } from 'primeng/tooltip';
import { AuthService } from '../../../../auth/services/auth.service';
import { CompteAReboursComponent } from '../../components/compte-a-rebours/compte-a-rebours.component';
import { RefusDemandesComponent } from '../../components/refus-demandes/refus-demandes.component';
import { CourrierBanqueComponent } from '../../components/courrier-banque/courrier-banque.component';
import { FiltreStatut, FriseCircuitComponent } from '../../components/frise-circuit/frise-circuit.component';
import { FicheDemandeComponent } from '../../components/fiche-demande/fiche-demande.component';

/** Colonne du Kanban : un état du circuit et ses demandes (l'état change à chaque validation ou refus, jamais par glisser-déposer). */
interface Colonne { statut: StatutDemande; demandes: DemandeCautionResponseDto[]; total: number; }

/** Direction qui refuse : la DT pour « À valider DT », la DAF pour « À valider DAF ». */
type Direction = 'DT' | 'DAF';

/**
 * Liste des demandes de caution (tableau ou Kanban) et circuit sans papier : toute demande, à tout état, s'imprime seule
 * ou cochée avec d'autres dans un seul PDF ; la Direction technique (directeur Marchés) valide ou refuse, en une fois
 * pour les demandes cochées ; la Direction financière (directeur Finance) choisit les banques et valide, ou refuse ;
 * Finance envoie le courrier à la banque une fois la DAF passée.
 */
@Component({
  selector: 'app-demandes-caution-dashboard', standalone: true, imports: [RouterLink, DecimalPipe, DatePipe, LowerCasePipe, ConfirmDialogModule, SplitButtonModule, ButtonModule, TableModule, TagModule, TooltipModule, CompteAReboursComponent, RefusDemandesComponent, CourrierBanqueComponent, FriseCircuitComponent, FicheDemandeComponent], providers: [ConfirmationService],
  template: `
    <p-confirmDialog></p-confirmDialog>
    <main class="page dc-pro">
      <header class="heading"><div><span class="dc-surtitre">Circuit sans papier</span><h1>Demandes de caution</h1><p>Suivez les demandes internes de caution, de la validation de la DT à la remise à la banque, et imprimez-les à tout moment.</p></div><div class="header-actions">@if (estDt || estDaf) {<a class="a-valider" routerLink="a-valider">À valider @if (nbAValider !== null) {<b>{{ nbAValider }}</b>}</a>}<p-splitButton label="Importer des appels d’offres" icon="pi pi-file-excel" pTooltip="Créer des demandes de caution provisoire depuis un fichier Excel d’appels d’offres" tooltipPosition="bottom" severity="secondary" [model]="menuImport" appendTo="body" (onClick)="importer()"></p-splitButton><a class="primary dc-bouton" routerLink="nouvelle"><i class="pi pi-plus" aria-hidden="true"></i> Nouvelle demande</a></div></header>
      <app-frise-circuit [compteurs]="compteurs" [actif]="vue === 'tableau' ? filtre : ''" (choisir)="filtrer($event)"></app-frise-circuit>
      <nav class="dc-segmente" aria-label="Mode d’affichage"><button type="button" [class.active]="vue === 'tableau'" [attr.aria-pressed]="vue === 'tableau'" (click)="changerVue('tableau')"><i class="pi pi-list" aria-hidden="true"></i> Tableau</button><button type="button" [class.active]="vue === 'kanban'" [attr.aria-pressed]="vue === 'kanban'" (click)="changerVue('kanban')"><i class="pi pi-th-large" aria-hidden="true"></i> Kanban</button></nav>
      @if (vue === 'tableau') {
        <section class="panel dc-bezel"><div class="panel-heading"><div><h2>Demandes enregistrées</h2><p>Filtre par état : <strong>{{ filtre ? libelle(filtre) : 'tous les états' }}</strong></p></div><div class="filters"><label>Rechercher <input type="search" [value]="recherche" (input)="changerRecherche($event)" placeholder="Référence, marché, maître d’ouvrage"></label></div></div>
          @if (loading) { <p role="status">Chargement des demandes…</p> } @else if (erreur) { <div class="empty" role="alert"><strong>Les demandes n’ont pas pu être chargées</strong><button type="button" class="lien" (click)="recharger()"><i class="pi pi-refresh"></i> Réessayer</button></div> } @else if (!demandes.length) { <div class="empty"><strong>Aucune demande à afficher</strong><span>Les demandes créées apparaîtront ici.</span></div> } @else {
            <p-table [value]="demandes" dataKey="id" [lazy]="true" [paginator]="totalElements > 0" [rows]="taillePage" [first]="page * taillePage" [totalRecords]="totalElements"
                     [rowsPerPageOptions]="[10, 20, 50]" [showCurrentPageReport]="true" currentPageReportTemplate="{first}–{last} sur {totalRecords}"
                     (onPage)="changerPageTable($event)" styleClass="p-datatable-sm" rowHover [tableStyle]="{ 'min-width': '0' }">
              <ng-template pTemplate="header"><tr>
                <th class="sel" (click)="$event.stopPropagation()"><input type="checkbox" [checked]="toutesLaPageSelectionnees" [indeterminate]="pageSelectionPartielle" (change)="basculerPage($event)" aria-label="Sélectionner toutes les demandes de la page"></th>
                <th>Ouverture</th><th>N°</th><th>Numéro</th><th>Type</th><th>Dépôt</th><th class="text-right">Montant caution</th><th>Date souhaitée</th><th>État</th><th class="text-center">Actions</th>
              </tr></ng-template>
              <ng-template pTemplate="body" let-d><tr class="ligne" [class.selectionnee]="estSelectionnee(d.id)" (click)="ouvrirFiche(d)" title="Cliquez pour ouvrir la fiche de la demande">
                <td class="sel" (click)="$event.stopPropagation()"><input type="checkbox" [checked]="estSelectionnee(d.id)" (change)="basculer(d)" [attr.aria-label]="'Sélectionner la demande n° ' + d.id"></td>
                <td class="ouverture">@if (d.dateOuverture) {{{ d.dateOuverture | date:'dd/MM/yyyy' }}<app-compte-a-rebours [valeur]="d.compteARebours"></app-compte-a-rebours>} @else {<span class="vide">—</span>}</td>
                <td>#{{ d.id }}</td>
                <td class="font-semibold">{{ d.referenceContexte }}</td>
                <td>{{ libelleType(d.typeCaution) }}</td>
                <td>{{ libelleDepot(d.modeDepot) }}</td>
                <td class="text-right">{{ d.montantCaution | number:'1.2-2' }} MAD</td>
                <td>{{ d.dateSouhaitee | date:'dd/MM/yyyy' }}</td>
                <td><p-tag [value]="libelle(d.statut)" [severity]="severite(d.statut)" [pTooltip]="d.statut === 'REFUSEE' ? (d.motifRefus ?? '') : (d.banqueNom ?? '')" tooltipPosition="top"></p-tag>@if (d.demandeManuscrite) {<small>{{ d.demandeSigneeNomFichier ? 'Demande signée jointe' : 'À remplir à la main' }}</small>}</td>
                <td (click)="$event.stopPropagation()"><div class="flex align-items-center justify-content-center gap-1">
                  @if (d.statut === 'A_VALIDER_DT') {<a pButton [routerLink]="['modifier', d.id]" icon="pi pi-pencil" class="p-button-rounded p-button-text p-button-secondary p-button-sm" pTooltip="Modifier la demande" tooltipPosition="top" aria-label="Modifier la demande"></a>}
                  <button pButton type="button" icon="pi pi-print" class="p-button-rounded p-button-text p-button-secondary p-button-sm" (click)="imprimer([d.id])" pTooltip="Imprimer la demande (PDF)" tooltipPosition="top" aria-label="Imprimer la demande (PDF)"></button>
                  @if (estDt && d.statut === 'A_VALIDER_DT') {<button pButton type="button" icon="pi pi-check" class="p-button-rounded p-button-text p-button-success p-button-sm" (click)="validerDt([d])" pTooltip="Valider (DT)" tooltipPosition="top" aria-label="Valider (DT)"></button>}
                  @if (estDaf && d.statut === 'A_VALIDER_DAF') {<button pButton type="button" icon="pi pi-building-columns" class="p-button-rounded p-button-text p-button-success p-button-sm" (click)="validerDaf([d.id])" pTooltip="Choisir la banque et valider (DAF)" tooltipPosition="top" aria-label="Choisir la banque et valider (DAF)"></button>}
                  @if (directionPour(d.statut); as direction) {<button pButton type="button" icon="pi pi-times-circle" class="p-button-rounded p-button-text p-button-danger p-button-sm" (click)="ouvrirRefus(direction, [d.id])" [pTooltip]="'Refuser (' + direction + ')'" tooltipPosition="top" [attr.aria-label]="'Refuser (' + direction + ')'"></button>}
                  @if (estFinance && apresDaf(d.statut)) {<button pButton type="button" icon="pi pi-envelope" class="p-button-rounded p-button-text p-button-sm" (click)="ouvrirCourrier(d.id)" pTooltip="Courrier à la banque" tooltipPosition="top" aria-label="Courrier à la banque"></button>}
                  @if (isSystemAdmin && d.statut === 'A_VALIDER_DT') {<button pButton type="button" icon="pi pi-trash" class="p-button-rounded p-button-text p-button-danger p-button-sm" (click)="supprimer(d)" pTooltip="Supprimer définitivement" tooltipPosition="top" aria-label="Supprimer définitivement"></button>}
                </div></td>
              </tr></ng-template>
            </p-table>
          }
        </section>
      } @else if (erreur) {
        <section class="panel dc-bezel"><div class="empty" role="alert"><strong>Les demandes n’ont pas pu être chargées</strong><button type="button" class="lien" (click)="recharger()"><i class="pi pi-refresh"></i> Réessayer</button></div></section>
      } @else {
        <section class="kanban" aria-label="Demandes par état">
          @for (colonne of colonnes; track colonne.statut) {
            <article class="lane dc-bezel"><header><span>{{ libelle(colonne.statut) }}</span><b>{{ colonne.total }}</b></header>
              <p class="lane-hint">{{ aide(colonne.statut) }}</p>
              @for (d of colonne.demandes; track d.id) {<article class="card" [class.selectionnee]="estSelectionnee(d.id)" (click)="ouvrirFiche(d)" title="Cliquez pour ouvrir la fiche de la demande"><label class="card-sel" (click)="$event.stopPropagation()"><input type="checkbox" [checked]="estSelectionnee(d.id)" (change)="basculer(d)" [attr.aria-label]="'Sélectionner la demande n° ' + d.id"></label><span class="card-corps"><span class="card-top">Demande #{{ d.id }}</span><strong>{{ d.referenceContexte }} · {{ d.nomMarche }}</strong>@if (d.dateOuverture) {<span class="card-ouverture">Ouverture le {{ d.dateOuverture | date:'dd/MM/yyyy' }} <app-compte-a-rebours [valeur]="d.compteARebours"></app-compte-a-rebours></span>}<span>{{ libelleType(d.typeCaution) }} · {{ d.montantCaution | number:'1.2-2' }} MAD</span><span class="card-depot">Dépôt {{ libelleDepot(d.modeDepot) | lowercase }}</span>@if (d.demandeManuscrite) {<span class="card-depot">{{ d.demandeSigneeNomFichier ? 'Demande signée jointe' : 'À remplir à la main' }}</span>}<small>Souhaitée le {{ d.dateSouhaitee | date:'dd/MM/yyyy' }}@if (d.banqueNom) { · {{ d.banqueNom }} }</small>@if (d.motifRefus) {<small class="card-motif">Motif : {{ d.motifRefus }}</small>}</span><footer class="card-actions" (click)="$event.stopPropagation()">@if (d.statut === 'A_VALIDER_DT') {<a [routerLink]="['modifier', d.id]"><i class="pi pi-pencil" aria-hidden="true"></i> Modifier</a>}<button type="button" class="lien" (click)="imprimer([d.id])"><i class="pi pi-print" aria-hidden="true"></i> Imprimer</button></footer></article>}
              @if (!colonne.demandes.length) {<div class="empty">Aucune demande dans cet état.</div>}
            </article>
          }
        </section>
      }
    </main>
    @if (selection.size) {<aside class="barre-selection" role="region" aria-label="Demandes sélectionnées"><span class="compte">{{ selection.size }}</span><span class="texte"><strong>demande{{ selection.size > 1 ? 's sélectionnées' : ' sélectionnée' }}</strong><small>{{ aideSelection }}</small></span><button type="button" class="lien" (click)="viderSelection()">Tout désélectionner</button>
      <span class="barre-actions">
        @if (actionSelection === 'DT') {<button type="button" class="secondaire danger" (click)="ouvrirRefus('DT', idsSelection)"><i class="pi pi-times-circle" aria-hidden="true"></i> Refuser</button><button type="button" class="valider" (click)="validerDt(selectionnees)"><i class="pi pi-check" aria-hidden="true"></i> Valider (DT)</button>}
        @if (actionSelection === 'DAF') {<button type="button" class="secondaire danger" (click)="ouvrirRefus('DAF', idsSelection)"><i class="pi pi-times-circle" aria-hidden="true"></i> Refuser</button><button type="button" class="valider" (click)="validerDaf(idsSelection)"><i class="pi pi-building-columns" aria-hidden="true"></i> Banques et validation (DAF)</button>}
        <button type="button" class="imprimer" (click)="imprimerSelection()"><i class="pi pi-print" aria-hidden="true"></i> Imprimer (PDF)</button>
      </span></aside>}
    <app-refus-demandes [(visible)]="refusOuvert" [nombre]="refusIds.length" [enCours]="refusEnCours" (confirmer)="refuser($event)"></app-refus-demandes>
    <app-courrier-banque></app-courrier-banque>
    <app-fiche-demande [visible]="enFiche !== null" (visibleChange)="!$event && fermerFiche()" [fiche]="enFiche" [demande]="enFiche"
                       [surtitre]="enFiche ? 'Demande n° ' + enFiche.id + ' · ' + libelleType(enFiche.typeCaution) : ''" [compteARebours]="enFiche?.compteARebours ?? null"
                       [peutModifier]="enFiche?.statut === 'A_VALIDER_DT'" (imprimer)="enFiche && imprimer([enFiche.id])" (modifier)="modifierDepuisFiche()"
                       (formulaireVierge)="formulaireVierge()" (joindreSignee)="joindreSignee($event)" (retirerSignee)="retirerSignee()" (telechargerSignee)="telechargerSignee()"></app-fiche-demande>`,
  styles: [`:host{display:block;height:100%;overflow:auto}.page{max-width:1440px;margin:auto;padding:2rem 2rem 3rem;display:grid;gap:1.6rem;color:var(--color-text-primary)}.page>*{min-width:0}.heading{display:flex;justify-content:space-between;align-items:flex-end;gap:1.5rem}.heading>div:first-child{display:grid;gap:.5rem;justify-items:start}.a-valider{display:inline-flex;align-items:center;gap:.5rem;min-height:2.5rem;padding:0 .5rem 0 1.1rem;border-radius:var(--radius-full);background:var(--color-primary-light);color:var(--color-primary-text);text-decoration:none;font-weight:600;box-shadow:inset 0 0 0 1px color-mix(in srgb,var(--color-primary) 25%,transparent);transition:transform .35s cubic-bezier(.32,.72,0,1)}.a-valider:active{transform:scale(.97)}.a-valider b{min-width:1.75rem;padding:.15rem .5rem;border-radius:var(--radius-full);background:var(--color-surface);text-align:center;font-variant-numeric:tabular-nums}.a-valider:focus-visible{outline:2px solid var(--color-border-focus);outline-offset:2px}.heading h1{margin:0;font-size:2.1rem;font-weight:700;line-height:1.1}.heading p{margin:0;max-width:40rem;color:var(--color-text-secondary)}.header-actions{display:flex;align-items:center;gap:.6rem;flex-wrap:wrap;justify-content:flex-end}.panel,.lane{padding:1.4rem}.panel p,.lane-hint{color:var(--color-text-secondary)}.lane-hint{font-size:.85rem;line-height:1.45}.panel-heading{display:flex;justify-content:space-between;align-items:center;gap:1rem}.panel-heading h2{margin:0;font-size:1.25rem;font-weight:650}.panel-heading p{margin:.35rem 0}.panel-heading label{display:flex;align-items:center;gap:.5rem}.filters{display:flex;align-items:end;gap:1rem}.filters label{display:grid;gap:.35rem}.filters input{height:2.6rem;padding:0 .9rem;font:inherit;min-width:17rem}th,tr.ligne>td{white-space:nowrap}td small{display:block;color:var(--text-color-secondary);margin-top:.2rem}.vide{color:var(--text-color-secondary)}td.ouverture{font-variant-numeric:tabular-nums}td.ouverture app-compte-a-rebours{display:block;margin-top:.25rem}.card-ouverture{display:flex;flex-wrap:wrap;align-items:center;gap:.4rem;font-size:.85rem;color:var(--text-color-secondary)}.empty{display:grid;justify-items:center;gap:.4rem;padding:2rem;text-align:center;color:var(--text-color-secondary)}.kanban{display:grid;grid-template-columns:repeat(auto-fit,minmax(280px,1fr));gap:1rem;align-items:start}.lane header,.card-top{display:flex;justify-content:space-between;align-items:center}.card-top{justify-content:flex-start;gap:.4rem;padding-right:2rem}.lane header{font-weight:700}.lane header b{background:var(--dc-voile-fort);padding:.2rem .6rem;border-radius:999px;font-variant-numeric:tabular-nums}.card{position:relative;width:100%;display:grid;gap:.6rem;text-align:left;background:var(--color-surface);color:var(--color-text-primary);border:0;border-radius:16px;padding:1rem 1.05rem;margin-top:.75rem;box-shadow:0 0 0 1px var(--dc-filet),0 10px 24px -18px rgba(15,23,42,.35);transition:transform .45s cubic-bezier(.32,.72,0,1),box-shadow .45s cubic-bezier(.32,.72,0,1)}.card:hover{transform:translateY(-2px);box-shadow:0 0 0 1px var(--dc-filet),0 18px 32px -20px rgba(15,23,42,.45)}.card-sel{position:absolute;top:.9rem;right:.9rem;z-index:1}.card-sel input,.sel input{width:1.1rem;height:1.1rem;cursor:pointer;accent-color:var(--primary-color)}.card-sel input:disabled,.sel input:disabled{cursor:not-allowed;opacity:.4}.card-corps{display:grid;gap:.7rem}.card-actions{display:flex;gap:1rem;border-top:1px solid var(--dc-filet);padding-top:.6rem}.card-actions a{display:inline-flex;gap:.35rem;align-items:center;text-decoration:none}.card.selectionnee{box-shadow:0 0 0 2px var(--color-primary),0 10px 24px -18px rgba(15,23,42,.35)}.card small,.card-depot{color:var(--color-text-secondary)}a:not(.dc-bouton){color:var(--color-primary)}.lien{display:inline-flex;gap:.35rem;align-items:center;border:0;background:transparent;color:var(--primary-color);font:inherit;cursor:pointer;padding:0}td.sel,th.sel{width:2.5rem}tr.ligne,.card{cursor:pointer}tr.selectionnee td{background:color-mix(in srgb,var(--primary-color) 7%,transparent)}.barre-selection{position:sticky;bottom:1.25rem;display:flex;align-items:center;gap:1rem;margin:0 auto;max-width:1040px;width:calc(100% - 2rem);padding:.6rem .7rem .6rem .8rem;background:color-mix(in srgb,var(--color-surface) 82%,transparent);backdrop-filter:blur(18px) saturate(1.4);border:0;border-radius:var(--radius-full);box-shadow:0 0 0 1px var(--dc-filet,rgba(0,0,0,.08)),0 24px 48px -20px rgba(15,23,42,.4);z-index:10;animation:dc-entree .5s cubic-bezier(.32,.72,0,1) both}.barre-selection .compte{min-width:2.2rem;height:2.2rem;display:grid;place-items:center;border-radius:50%;background:var(--primary-color);color:var(--primary-color-text);font-weight:750}.barre-selection .texte{display:grid;flex:1}.barre-selection small{color:var(--text-color-secondary)}.barre-selection .lien{color:var(--text-color-secondary);text-decoration:underline}.barre-selection .imprimer{border:0;background:var(--primary-color);color:var(--primary-color-text)}.barre-actions{display:flex;gap:.5rem;flex-wrap:wrap}.barre-selection .imprimer,.barre-selection .valider,.barre-selection .secondaire{display:inline-flex;gap:.5rem;align-items:center;border-radius:var(--radius-full);padding:.65rem 1.1rem;font:inherit;font-weight:600;cursor:pointer}.barre-selection .valider{border:0;background:var(--green-600,#16a34a);color:#fff}.barre-selection .secondaire{background:transparent;border:1px solid var(--dc-filet);color:var(--color-text-primary)}.barre-selection .secondaire.danger{border-color:var(--red-600,#dc2626);color:var(--red-600,#dc2626)}.card-motif{color:var(--red-600,#dc2626)!important}@media(max-width:700px){.barre-actions{width:100%}.barre-actions button{flex:1;justify-content:center}.page{padding:1rem}.heading,.panel-heading{align-items:flex-start;flex-direction:column}.filters{align-items:stretch;flex-direction:column;width:100%}.filters input{min-width:0}.primary{width:100%}.barre-selection{border-radius:1.25rem;flex-wrap:wrap}}`],
})
export class DemandesCautionDashboardComponent implements OnInit {
  private readonly service = inject(DemandeCautionService);
  private readonly circuit = inject(CircuitDemandeService);
  private readonly router = inject(Router);
  private readonly route = inject(ActivatedRoute);
  private readonly confirmationService = inject(ConfirmationService);
  private readonly messageService = inject(MessageService);
  private readonly auth = inject(AuthService);
  @ViewChild(CourrierBanqueComponent) private courrier?: CourrierBanqueComponent;

  readonly isSystemAdmin = this.auth.isSystemAdmin();
  /** Direction technique : directeur du département Marchés (ou administrateur). */
  readonly estDt = this.isSystemAdmin || this.auth.hasDepartmentRole('MARCHES', 'DIRECTOR');
  /** Direction financière : directeur du département Finance (ou administrateur). */
  readonly estDaf = this.isSystemAdmin || this.auth.hasDepartmentRole('Finance', 'DIRECTOR');
  /** Courrier à la banque : service Finance (ou administrateur). */
  readonly estFinance = this.isSystemAdmin || this.auth.belongsToDepartment('Finance');
  readonly statuts = STATUTS_DU_CIRCUIT;
  demandes: DemandeCautionResponseDto[] = [];
  colonnes: Colonne[] = STATUTS_DU_CIRCUIT.map(statut => ({ statut, demandes: [], total: 0 }));
  totalElements = 0;
  page = 0;
  taillePage = 20;
  recherche = '';
  loading = true;
  erreur = false;
  vue: 'tableau' | 'kanban' = 'tableau';
  /** Demandes cochées (par identifiant), conservées d'une page de la liste à l'autre ; toutes s'impriment, quel que soit leur état. */
  readonly selection = new Map<number, DemandeCautionResponseDto>();
  filtre: '' | StatutDemande = '';
  readonly menuImport: MenuItem[] = [{ label: 'Télécharger le modèle d’appels d’offres', icon: 'pi pi-download', command: () => this.telechargerModele() }];

  refusOuvert = false;
  refusEnCours = false;
  refusDirection: Direction = 'DT';
  refusIds: number[] = [];

  estSelectionnee(id: number): boolean { return this.selection.has(id); }
  basculer(d: DemandeCautionResponseDto): void { if (!this.selection.delete(d.id)) this.selection.set(d.id, d); }
  get selectionnees(): DemandeCautionResponseDto[] { return [...this.selection.values()].sort((a, b) => a.id - b.id); }
  get idsSelection(): number[] { return this.selectionnees.map(d => d.id); }
  /** Action de validation proposée pour la sélection : seulement si toutes les demandes cochées attendent la même direction. */
  get actionSelection(): Direction | null {
    const etats = new Set(this.selectionnees.map(d => d.statut));
    if (etats.size !== 1) return null;
    if (etats.has('A_VALIDER_DT') && this.estDt) return 'DT';
    if (etats.has('A_VALIDER_DAF') && this.estDaf) return 'DAF';
    return null;
  }
  get aideSelection(): string {
    if (this.actionSelection === 'DT') return 'Toutes « À valider DT » : validez-les ou refusez-les en une fois, ou imprimez-les';
    if (this.actionSelection === 'DAF') return 'Toutes « À valider DAF » : choisissez les banques et validez, ou refusez';
    return 'Un seul PDF interne, quel que soit leur état';
  }
  private get visibles(): DemandeCautionResponseDto[] { return this.vue === 'kanban' ? this.colonnes.flatMap(c => c.demandes) : this.demandes; }
  get toutesLaPageSelectionnees(): boolean { return this.visibles.length > 0 && this.visibles.every(d => this.selection.has(d.id)); }
  get pageSelectionPartielle(): boolean { return !this.toutesLaPageSelectionnees && this.visibles.some(d => this.selection.has(d.id)); }
  basculerPage(event: Event): void {
    const cocher = (event.target as HTMLInputElement).checked;
    this.visibles.forEach(d => cocher ? this.selection.set(d.id, d) : this.selection.delete(d.id));
  }
  viderSelection(): void { this.selection.clear(); }

  private assezPeu(ids: number[]): boolean {
    if (ids.length <= MAX_DEMANDES_PAR_LOT) return true;
    this.messageService.add({ severity: 'warn', summary: 'Trop de demandes', detail: `Au plus ${MAX_DEMANDES_PAR_LOT} demandes peuvent être traitées en une fois.` });
    return false;
  }

  /** Télécharge le document interne (PDF) de ces demandes : rien n'est enregistré, la sélection est conservée. */
  imprimer(ids: number[]): void {
    if (this.assezPeu(ids)) this.circuit.telechargerDocument(ids).subscribe();
  }
  imprimerSelection(): void { this.imprimer(this.idsSelection); }

  validerDt(demandes: DemandeCautionResponseDto[]): void {
    const ids = demandes.map(d => d.id);
    if (!this.assezPeu(ids)) return;
    this.confirmationService.confirm({
      header: 'Validation de la Direction technique',
      message: ids.length > 1 ? `Valider les ${ids.length} demandes sélectionnées ? Elles passeront à la Direction financière.`
        : `Valider la demande n° ${ids[0]} (${demandes[0].referenceContexte}) ? Elle passera à la Direction financière.`,
      icon: 'pi pi-check-circle', acceptLabel: 'Valider', rejectLabel: 'Annuler',
      accept: () => this.circuit.validerParDt(ids).subscribe(validees => {
        ids.forEach(id => this.selection.delete(id));
        this.messageService.add({ severity: 'success', summary: 'Validé', detail: `${validees.length} demande${validees.length > 1 ? 's validées' : ' validée'} par la DT.` });
        this.actualiser();
      }),
    });
  }

  /** La DAF choisit la banque de chaque demande sur l'écran « À valider », avec la situation des lignes de caution. */
  validerDaf(ids: number[]): void {
    if (this.assezPeu(ids)) this.router.navigate(['a-valider'], { relativeTo: this.route, queryParams: { direction: 'daf', ids: ids.join(',') } });
  }

  /** La DT refuse ce qui est « À valider DT », la DAF ce qui est « À valider DAF ». */
  directionPour(statut: StatutDemande): Direction | null {
    if (statut === 'A_VALIDER_DT' && this.estDt) return 'DT';
    if (statut === 'A_VALIDER_DAF' && this.estDaf) return 'DAF';
    return null;
  }
  ouvrirRefus(direction: Direction, ids: number[]): void {
    if (!this.assezPeu(ids)) return;
    this.refusDirection = direction;
    this.refusIds = ids;
    this.refusOuvert = true;
  }
  refuser(motif: string): void {
    this.refusEnCours = true;
    const ids = this.refusIds;
    const refus$ = this.refusDirection === 'DT' ? this.circuit.refuserParDt(ids, motif) : this.circuit.refuserParDaf(ids, motif);
    refus$.subscribe({
      next: refusees => {
        this.refusEnCours = false;
        this.refusOuvert = false;
        ids.forEach(id => this.selection.delete(id));
        this.messageService.add({ severity: 'success', summary: 'Refusé', detail: `${refusees.length} demande${refusees.length > 1 ? 's refusées' : ' refusée'}.` });
        this.actualiser();
      },
      error: () => { this.refusEnCours = false; },
    });
  }

  apresDaf(statut: StatutDemande): boolean { return STATUTS_APRES_DAF.includes(statut); }
  ouvrirCourrier(demandeId: number): void { this.courrier?.ouvrir(demandeId); }

  libelle(statut: StatutDemande): string { return LIBELLES_STATUT[statut]; }
  /** Aide d'une colonne du Kanban (les indicateurs par état sont sur les tableaux de bord Finance et Marchés, GBAN-86). */
  aide(statut: StatutDemande): string { return AIDES_STATUT[statut] + '. L’état change à chaque validation ou refus : pas de déplacement manuel.'; }

  importer(): void { this.router.navigate(['import'], { relativeTo: this.route }); }
  telechargerModele(): void {
    this.service.telechargerModele().subscribe(blob => {
      const lien = document.createElement('a');
      lien.href = URL.createObjectURL(blob);
      lien.download = 'modele-import-demandes-caution.xlsx';
      lien.click();
      URL.revokeObjectURL(lien.href);
    });
  }
  ngOnInit(): void {
    this.compter();
    this.route.queryParamMap.subscribe(params => { this.filtre = (params.get('statut') ?? '') as '' | StatutDemande; this.chargerListe(); });
  }
  changerVue(vue: 'tableau' | 'kanban'): void { this.vue = vue; this.page = 0; this.chargerListe(); }
  /** Filtre posé par la frise (il reste dans l'adresse, comme les liens des tableaux de bord) ; un filtre ramène au tableau. */
  filtrer(statut: FiltreStatut): void {
    this.vue = 'tableau';
    this.page = 0;
    if (statut === this.filtre) { this.chargerListe(); return; }
    this.router.navigate([], { relativeTo: this.route, queryParams: { statut: statut || null }, queryParamsHandling: 'merge' });
  }
  changerRecherche(event: Event): void { this.recherche = (event.target as HTMLInputElement).value; this.page = 0; this.chargerListe(); }
  changerPageTable(event: TablePageEvent): void { this.taillePage = event.rows; this.page = Math.floor(event.first / event.rows); this.chargerListe(); }
  /** Demande ouverte dans sa fiche (clic sur une ligne du tableau ou une carte du Kanban). */
  enFiche: DemandeCautionResponseDto | null = null;
  ouvrirFiche(demande: DemandeCautionResponseDto): void { this.enFiche = demande; }
  fermerFiche(): void { this.enFiche = null; }

  /** Demande remplie à la main (GBAN-96) : formulaire vierge de la banque, jamais prérempli. */
  formulaireVierge(): void {
    if (this.enFiche) this.circuit.telechargerFormulaireBanque(this.enFiche.id).subscribe();
  }
  telechargerSignee(): void {
    if (this.enFiche?.demandeSigneeNomFichier) this.circuit.telechargerDemandeSignee(this.enFiche.id, this.enFiche.demandeSigneeNomFichier).subscribe();
  }
  joindreSignee(fichier: File): void {
    if (this.enFiche) this.circuit.joindreDemandeSignee(this.enFiche.id, fichier).subscribe(maj => this.apresScan(maj, 'Demande signée jointe', `${fichier.name} est jointe à la demande n° ${maj.id}.`));
  }
  retirerSignee(): void {
    if (this.enFiche) this.circuit.retirerDemandeSignee(this.enFiche.id).subscribe(maj => this.apresScan(maj, 'Demande signée retirée', `Le scan est retiré de la demande n° ${maj.id}.`));
  }
  private apresScan(maj: DemandeCautionResponseDto, titre: string, detail: string): void {
    this.enFiche = maj;
    this.messageService.add({ severity: 'success', summary: titre, detail });
    this.actualiser();
  }
  modifierDepuisFiche(): void {
    const demande = this.enFiche;
    this.fermerFiche();
    if (demande) this.router.navigate(['modifier', demande.id], { relativeTo: this.route });
  }
  severite(statut: StatutDemande): 'warning' | 'info' | 'success' | 'danger' { return SEVERITES_STATUT[statut]; }
  supprimer(demande: DemandeCautionResponseDto): void {
    this.confirmationService.confirm({
      message: `Supprimer définitivement la demande n° ${demande.id} (${demande.referenceContexte}) ? Cette action est irréversible.`,
      header: 'Confirmer la suppression',
      icon: 'pi pi-trash',
      acceptLabel: 'Supprimer',
      rejectLabel: 'Annuler',
      acceptButtonStyleClass: 'p-button-danger',
      accept: () => this.service.supprimer(demande.id).subscribe({
        next: () => {
          this.selection.delete(demande.id);
          this.messageService.add({ severity: 'success', summary: 'Supprimée', detail: `Demande n° ${demande.id} supprimée.` });
          this.actualiser();
        },
      }),
    });
  }
  libelleDepot(mode: ModeDepot): string { return LIBELLES_MODE_DEPOT[mode]; }
  libelleType(type: DemandeCautionResponseDto['typeCaution']): string { return LIBELLES_TYPE_CAUTION[type] ?? type; }
  recharger(): void { this.chargerListe(); }

  /** Nombre de demandes par état, pour la frise et le bouton « À valider » ; indisponible, la liste reste utilisable. */
  compteurs: Record<StatutDemande, number> | null = null;
  get nbAValider(): number | null {
    if (!this.compteurs) return null;
    return (this.estDt ? this.compteurs.A_VALIDER_DT : 0) + (this.estDaf ? this.compteurs.A_VALIDER_DAF : 0);
  }
  private compter(): void {
    forkJoin(this.statuts.map(statut => this.service.compter(statut))).subscribe({
      next: nombres => this.compteurs = Object.fromEntries(this.statuts.map((statut, i) => [statut, nombres[i]])) as Record<StatutDemande, number>,
      error: () => this.compteurs = null,
    });
  }

  /** Après une action sur les demandes : la liste et les nombres changent. */
  private actualiser(): void {
    this.compter();
    this.chargerListe();
  }

  private chargerListe(): void {
    this.loading = true;
    this.erreur = false;
    if (this.vue === 'kanban') {
      forkJoin(this.statuts.map(statut => this.service.lister(statut, this.recherche, 0, 100))).subscribe({
        next: resultats => { this.colonnes = this.statuts.map((statut, i) => ({ statut, demandes: resultats[i].content, total: resultats[i].totalElements })); this.loading = false; },
        error: () => { this.loading = false; this.erreur = true; },
      });
      return;
    }
    this.service.lister(this.filtre || null, this.recherche, this.page, this.taillePage).subscribe({ next: result => { this.demandes = result.content; this.totalElements = result.totalElements; this.loading = false; }, error: () => { this.loading = false; this.erreur = true; } });
  }
}
