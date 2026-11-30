import { Component, OnInit, inject } from '@angular/core';
import { DatePipe, DecimalPipe, LowerCasePipe } from '@angular/common';
import { Router, RouterLink, ActivatedRoute } from '@angular/router';
import { forkJoin } from 'rxjs';
import { CompteARebours, DemandeCautionResponseDto, LIBELLES_MODE_DEPOT, ModeDepot } from '../../dtos/demande-caution-create.dto';
import { AIDES_STATUT, LIBELLES_STATUT, STATUTS_DU_CIRCUIT, StatutDemande } from '../../dtos/dossier-signature.dto';
import { DemandeCautionService } from '../../services/demande-caution.service';
import { DossierSignatureService } from '../../services/dossier-signature.service';
import { MAX_DEMANDES_IMPRESSION } from '../../impression-lot';
import { ConfirmDialogModule } from 'primeng/confirmdialog';
import { ConfirmationService, MenuItem, MessageService } from 'primeng/api';
import { SplitButtonModule } from 'primeng/splitbutton';
import { ButtonModule } from 'primeng/button';
import { TableModule, TablePageEvent } from 'primeng/table';
import { TagModule } from 'primeng/tag';
import { TooltipModule } from 'primeng/tooltip';
import { AuthService } from '../../../../auth/services/auth.service';
import { ParametresCautionService } from '../../../cautions/service/parametres-caution.service';
import { CompteAReboursComponent } from '../../components/compte-a-rebours/compte-a-rebours.component';

/** Colonne du Kanban : un état du circuit et ses demandes (l'état change tout seul, jamais par glisser-déposer). */
interface Colonne { statut: StatutDemande; demandes: DemandeCautionResponseDto[]; total: number; }

@Component({
  selector: 'app-demandes-caution-dashboard', standalone: true, imports: [RouterLink, DecimalPipe, DatePipe, LowerCasePipe, ConfirmDialogModule, SplitButtonModule, ButtonModule, TableModule, TagModule, TooltipModule, CompteAReboursComponent], providers: [ConfirmationService],
  template: `
    <p-confirmDialog></p-confirmDialog>
    <main class="page">
      <header class="heading"><div><p class="eyebrow">CAUTIONS · DEMANDES</p><h1>Demandes de caution</h1><p>Suivez, modifiez et téléchargez les demandes internes de caution, de la signature de la DT jusqu’à la remise à la banque.</p></div><div class="header-actions"><p-splitButton label="Importer un fichier Excel" icon="pi pi-file-excel" severity="secondary" [model]="menuImport" appendTo="body" (onClick)="importer()"></p-splitButton><a class="primary" routerLink="nouvelle">Nouvelle demande</a></div></header>
      <nav class="tabs" aria-label="Mode d’affichage"><button type="button" [class.active]="vue === 'tableau'" (click)="changerVue('tableau')">Tableau</button><button type="button" [class.active]="vue === 'kanban'" (click)="changerVue('kanban')">Kanban</button></nav>
      <p class="legende" aria-label="Compte à rebours avant l’ouverture"><span>Triées par date d’ouverture, la plus proche en premier.</span><span><app-compte-a-rebours [valeur]="exemplesLegende.depassee"></app-compte-a-rebours> ouverture passée</span><span><app-compte-a-rebours [valeur]="exemplesLegende.urgente"></app-compte-a-rebours> {{ delaiTexte }} ou moins avant l’ouverture</span><span><app-compte-a-rebours [valeur]="exemplesLegende.delais"></app-compte-a-rebours> dans les délais</span></p>
      @if (vue === 'tableau') {
        <section class="panel"><div class="panel-heading"><div><h2>Demandes enregistrées</h2><p>Filtre par état : <strong>{{ filtre ? libelle(filtre) : 'tous les états' }}</strong></p></div><div class="filters"><label>Rechercher <input type="search" [value]="recherche" (input)="changerRecherche($event)" placeholder="Référence, marché, maître d’ouvrage"></label><label>État <select (change)="changerFiltre($event)"><option value="" [selected]="!filtre">Tous les états</option>@for (statut of statuts; track statut) {<option [value]="statut" [selected]="filtre === statut">{{ libelle(statut) }}</option>}</select></label></div></div>
          @if (loading) { <p role="status">Chargement des demandes…</p> } @else if (!demandes.length) { <div class="empty"><strong>Aucune demande à afficher</strong><span>Les demandes créées apparaîtront ici.</span></div> } @else {
            <p-table [value]="demandes" dataKey="id" [lazy]="true" [paginator]="totalElements > 0" [rows]="taillePage" [first]="page * taillePage" [totalRecords]="totalElements"
                     [rowsPerPageOptions]="[10, 20, 50]" [showCurrentPageReport]="true" currentPageReportTemplate="{first}–{last} sur {totalRecords}"
                     (onPage)="changerPageTable($event)" styleClass="p-datatable-sm" rowHover [expandedRowKeys]="lignesOuvertes" [tableStyle]="{ 'min-width': '0' }">
              <ng-template pTemplate="header"><tr>
                <th class="sel" (click)="$event.stopPropagation()"><input type="checkbox" [checked]="toutesLaPageSelectionnees" [indeterminate]="pageSelectionPartielle" (change)="basculerPage($event)" aria-label="Sélectionner toutes les demandes de la page"></th>
                <th>Ouverture</th><th>N°</th><th>Numéro</th><th>Type</th><th>Dépôt</th><th class="text-right">Montant caution</th><th>Date souhaitée</th><th>État</th><th class="text-center">Actions</th>
              </tr></ng-template>
              <ng-template pTemplate="body" let-d let-ouverte="expanded"><tr class="ligne" [class.selectionnee]="estSelectionnee(d.id)" (click)="basculerLigne(d.id)" [attr.aria-expanded]="ouverte" title="Cliquez pour afficher l’objet">
                <td class="sel" (click)="$event.stopPropagation()"><input type="checkbox" [checked]="estSelectionnee(d.id)" [disabled]="!estSelectionnable(d)" (change)="basculer(d.id)" [attr.aria-label]="'Sélectionner la demande n° ' + d.id" [title]="estSelectionnable(d) ? '' : raisonNonSelectionnable(d)"></td>
                <td class="ouverture">@if (d.dateOuverture) {{{ d.dateOuverture | date:'dd/MM/yyyy' }}<app-compte-a-rebours [valeur]="d.compteARebours"></app-compte-a-rebours>} @else {<span class="vide">—</span>}</td>
                <td>#{{ d.id }}</td>
                <td class="font-semibold">{{ d.referenceContexte }}</td>
                <td>{{ libelleType(d.typeCaution) }}</td>
                <td>{{ libelleDepot(d.modeDepot) }}</td>
                <td class="text-right">{{ d.montantCaution | number:'1.2-2' }} MAD</td>
                <td>{{ d.dateSouhaitee | date:'dd/MM/yyyy' }}</td>
                <td><p-tag [value]="libelle(d.statut)" [severity]="severite(d.statut)" [pTooltip]="d.banqueNom ?? ''" tooltipPosition="top"></p-tag></td>
                <td (click)="$event.stopPropagation()"><div class="flex align-items-center justify-content-center gap-1">
                  @if (d.statut === 'A_SIGNER_DT') {<a pButton [routerLink]="['modifier', d.id]" icon="pi pi-pencil" class="p-button-rounded p-button-text p-button-secondary p-button-sm" pTooltip="Modifier la demande" tooltipPosition="top" aria-label="Modifier la demande"></a>}
                  @if (d.dossierId) {<a pButton [routerLink]="['dossier', d.dossierId]" icon="pi pi-folder-open" class="p-button-rounded p-button-text p-button-sm" pTooltip="Suivre la signature" tooltipPosition="top" aria-label="Suivre la signature"></a>} @else {<button pButton type="button" icon="pi pi-download" class="p-button-rounded p-button-text p-button-sm" (click)="telechargerUne(d)" pTooltip="Télécharger le PDF de cette demande" tooltipPosition="top" aria-label="Télécharger le PDF de cette demande"></button>}
                  @if (isSystemAdmin && d.statut === 'A_SIGNER_DT') {<button pButton type="button" icon="pi pi-trash" class="p-button-rounded p-button-text p-button-danger p-button-sm" (click)="supprimer(d)" pTooltip="Supprimer définitivement" tooltipPosition="top" aria-label="Supprimer définitivement"></button>}
                </div></td>
              </tr></ng-template>
              <ng-template pTemplate="rowexpansion" let-d><tr class="detail"><td colspan="10"><span class="detail-libelle">Objet</span> {{ d.nomMarche || '—' }}@if (d.banqueNom) { <span class="detail-libelle">Banque</span> {{ d.banqueNom }} }</td></tr></ng-template>
            </p-table>
          }
        </section>
      } @else {
        <section class="kanban" aria-label="Demandes par état">
          @for (colonne of colonnes; track colonne.statut) {
            <article class="lane"><header><span>{{ libelle(colonne.statut) }}</span><b>{{ colonne.total }}</b></header>
              <p class="lane-hint">{{ aide(colonne.statut) }}</p>
              @for (d of colonne.demandes; track d.id) {<article class="card" [class.selectionnee]="estSelectionnee(d.id)"><label class="card-sel"><input type="checkbox" [checked]="estSelectionnee(d.id)" [disabled]="!estSelectionnable(d)" (change)="basculer(d.id)" [attr.aria-label]="'Sélectionner la demande n° ' + d.id" [title]="estSelectionnable(d) ? '' : raisonNonSelectionnable(d)"></label><span class="card-corps"><span class="card-top">Demande #{{ d.id }}@if (d.dossierId) { · <a [routerLink]="['dossier', d.dossierId]">Suivi</a> }</span><strong>{{ d.referenceContexte }} · {{ d.nomMarche }}</strong>@if (d.dateOuverture) {<span class="card-ouverture">Ouverture le {{ d.dateOuverture | date:'dd/MM/yyyy' }} <app-compte-a-rebours [valeur]="d.compteARebours"></app-compte-a-rebours></span>}<span>{{ libelleType(d.typeCaution) }} · {{ d.montantCaution | number:'1.2-2' }} MAD</span><span class="card-depot">Dépôt {{ libelleDepot(d.modeDepot) | lowercase }}</span><small>Souhaitée le {{ d.dateSouhaitee }}@if (d.banqueNom) { · {{ d.banqueNom }} }</small></span><footer class="card-actions">@if (d.statut === 'A_SIGNER_DT') {<a [routerLink]="['modifier', d.id]"><i class="pi pi-pencil" aria-hidden="true"></i> Modifier</a>}@if (d.dossierId) {<a [routerLink]="['dossier', d.dossierId]"><i class="pi pi-folder-open" aria-hidden="true"></i> Document</a>} @else {<button type="button" class="lien" (click)="telechargerUne(d)"><i class="pi pi-download" aria-hidden="true"></i> Télécharger</button>}</footer></article>}
              @if (!colonne.demandes.length) {<div class="empty">Aucune demande dans cet état.</div>}
            </article>
          }
        </section>
      }
    </main>
    @if (selection.size) {<aside class="barre-selection" role="region" aria-label="Demandes sélectionnées"><span class="compte">{{ selection.size }}</span><span class="texte"><strong>demande{{ selection.size > 1 ? 's sélectionnées' : ' sélectionnée' }}</strong><small>Un seul PDF à signer par la DT et la DAF</small></span><button type="button" class="lien" (click)="viderSelection()">Tout désélectionner</button><button type="button" class="imprimer" (click)="telechargerSelection()"><i class="pi pi-download" aria-hidden="true"></i> Télécharger le PDF des demandes sélectionnées</button></aside>}`,
  styles: [`:host{display:block;height:100%;overflow:auto}.page{max-width:1440px;margin:auto;padding:var(--space-6,1.5rem);display:grid;gap:var(--space-5,1.25rem);color:var(--text-color)}.page>*{min-width:0}.heading{display:flex;justify-content:space-between;align-items:center;gap:1rem}.eyebrow{font-size:.75rem;letter-spacing:.08em;font-weight:700;color:var(--text-color-secondary);margin:0 0 .4rem}.heading h1{margin:0;font-size:1.7rem}.heading p{color:var(--text-color-secondary)}.header-actions{display:flex;align-items:center;gap:.75rem;flex-wrap:wrap}.primary{background:var(--primary-color);color:var(--primary-color-text);text-decoration:none;padding:.75rem 1rem;border-radius:var(--border-radius);font-weight:700}.panel,.lane{background:var(--surface-card);border:1px solid var(--surface-border);border-radius:var(--border-radius);padding:1.25rem}.panel p,.lane-hint{color:var(--text-color-secondary)}.tabs{display:flex;border-bottom:1px solid var(--surface-border);gap:.5rem}.tabs button{padding:.8rem 1rem;border:0;border-bottom:2px solid transparent;background:transparent;color:var(--text-color-secondary);font:inherit;cursor:pointer}.tabs button.active{color:var(--primary-color);border-color:var(--primary-color);font-weight:700}.panel-heading{display:flex;justify-content:space-between;align-items:center;gap:1rem}.panel-heading h2{margin:0}.panel-heading p{margin:.35rem 0}.panel-heading label{display:flex;align-items:center;gap:.5rem}.panel select,.filters input{padding:.6rem;border:1px solid var(--surface-border);border-radius:var(--border-radius);background:var(--surface-card);color:var(--text-color)}.filters{display:flex;align-items:end;gap:1rem}.filters label{display:grid;gap:.35rem}.filters input{min-width:17rem}th{font-size:.8rem;color:var(--text-color-secondary)}th,tr.ligne>td{white-space:nowrap}td small{display:block;color:var(--text-color-secondary);margin-top:.2rem}.vide{color:var(--text-color-secondary)}td.ouverture{font-variant-numeric:tabular-nums}td.ouverture app-compte-a-rebours{display:block;margin-top:.25rem}.legende{display:flex;flex-wrap:wrap;align-items:center;gap:.5rem 1.25rem;margin:0;font-size:.85rem;color:var(--text-color-secondary)}.legende>span{display:inline-flex;align-items:center;gap:.4rem}.card-ouverture{display:flex;flex-wrap:wrap;align-items:center;gap:.4rem;font-size:.85rem;color:var(--text-color-secondary)}.empty{display:grid;gap:.4rem;padding:2rem;text-align:center;color:var(--text-color-secondary)}.kanban{display:grid;grid-template-columns:repeat(auto-fit,minmax(280px,1fr));gap:1rem;align-items:start}.lane header,.card-top{display:flex;justify-content:space-between;align-items:center}.card-top{justify-content:flex-start;gap:.4rem;padding-right:2rem}.lane header{font-weight:700}.lane header b{background:var(--surface-ground);padding:.25rem .6rem;border-radius:999px}.card{position:relative;width:100%;display:grid;gap:.7rem;text-align:left;background:var(--surface-ground);color:var(--text-color);border:1px solid var(--surface-border);border-radius:var(--border-radius);padding:1rem;margin-top:.75rem}.card-sel{position:absolute;top:.9rem;right:.9rem;z-index:1}.card-sel input,.sel input{width:1.1rem;height:1.1rem;cursor:pointer;accent-color:var(--primary-color)}.card-sel input:disabled,.sel input:disabled{cursor:not-allowed;opacity:.4}.card-corps{display:grid;gap:.7rem}.card-actions{display:flex;gap:1rem;border-top:1px solid var(--surface-border);padding-top:.6rem}.card-actions a{display:inline-flex;gap:.35rem;align-items:center;text-decoration:none}.card.selectionnee{border-color:var(--primary-color)}.card small,.card-depot{color:var(--text-color-secondary)}a{color:var(--primary-color)}.lien{display:inline-flex;gap:.35rem;align-items:center;border:0;background:transparent;color:var(--primary-color);font:inherit;cursor:pointer;padding:0}td.sel,th.sel{width:2.5rem}tr.ligne{cursor:pointer}tr.detail td{background:var(--surface-ground);color:var(--text-color-secondary);padding:.6rem 1rem}.detail-libelle{font-weight:700;color:var(--text-color);margin-right:.35rem}.detail-libelle:not(:first-child){margin-left:1.5rem}tr.selectionnee td{background:color-mix(in srgb,var(--primary-color) 7%,transparent)}.barre-selection{position:sticky;bottom:1rem;display:flex;align-items:center;gap:1rem;margin:0 auto;max-width:760px;width:calc(100% - 2rem);padding:.75rem 1rem;background:var(--surface-card);border:1px solid var(--primary-color);border-radius:.75rem;box-shadow:0 10px 30px rgba(0,0,0,.18);z-index:10}.barre-selection .compte{min-width:2.2rem;height:2.2rem;display:grid;place-items:center;border-radius:50%;background:var(--primary-color);color:var(--primary-color-text);font-weight:750}.barre-selection .texte{display:grid;flex:1}.barre-selection small{color:var(--text-color-secondary)}.barre-selection .lien{color:var(--text-color-secondary);text-decoration:underline}.barre-selection .imprimer{display:inline-flex;gap:.5rem;align-items:center;border:0;border-radius:var(--border-radius);background:var(--primary-color);color:var(--primary-color-text);padding:.7rem 1rem;font:inherit;font-weight:700;cursor:pointer}@media(max-width:700px){.page{padding:1rem}.heading,.panel-heading{align-items:flex-start;flex-direction:column}.filters{align-items:stretch;flex-direction:column;width:100%}.filters input{min-width:0}.primary{width:100%;text-align:center}.barre-selection{flex-wrap:wrap}}`],
})
export class DemandesCautionDashboardComponent implements OnInit {
  private readonly service = inject(DemandeCautionService);
  private readonly dossiers = inject(DossierSignatureService);
  private readonly parametres = inject(ParametresCautionService);
  private readonly router = inject(Router);
  private readonly route = inject(ActivatedRoute);
  private readonly confirmationService = inject(ConfirmationService);
  private readonly messageService = inject(MessageService);
  readonly isSystemAdmin = inject(AuthService).isSystemAdmin();
  readonly statuts = STATUTS_DU_CIRCUIT;
  /** Délai en jours ouvrés des paramètres des cautions, rappelé dans la légende du compte à rebours (GBAN-81). */
  delaiJoursOuvres: number | null = null;
  /** Étiquettes d'exemple de la légende, rendues par le même composant que les lignes. */
  readonly exemplesLegende: Record<'depassee' | 'urgente' | 'delais', CompteARebours> = {
    depassee: { jours: -1, urgence: 'DEPASSEE' }, urgente: { jours: 2, urgence: 'URGENTE' }, delais: { jours: 12, urgence: 'DANS_LES_DELAIS' },
  };
  get delaiTexte(): string { return this.delaiJoursOuvres === null ? 'Délai en jours ouvrés' : `${this.delaiJoursOuvres} jour${this.delaiJoursOuvres > 1 ? 's' : ''} ouvré${this.delaiJoursOuvres > 1 ? 's' : ''}`; }
  demandes: DemandeCautionResponseDto[] = [];
  colonnes: Colonne[] = STATUTS_DU_CIRCUIT.map(statut => ({ statut, demandes: [], total: 0 }));
  totalElements = 0;
  page = 0;
  taillePage = 20;
  recherche = '';
  loading = true;
  vue: 'tableau' | 'kanban' = 'tableau';
  /** Identifiants des demandes cochées, conservés d'une page de la liste à l'autre. */
  readonly selection = new Set<number>();
  filtre: '' | StatutDemande = '';
  readonly menuImport: MenuItem[] = [{ label: 'Télécharger le modèle Excel', icon: 'pi pi-download', command: () => this.telechargerModele() }];

  estSelectionnee(id: number): boolean { return this.selection.has(id); }
  /** Seule une demande « À signer DT » qui ne figure pas déjà dans un document peut être regroupée dans un nouveau document. */
  estSelectionnable(d: DemandeCautionResponseDto): boolean { return d.statut === 'A_SIGNER_DT' && d.dossierId === null; }
  raisonNonSelectionnable(d: DemandeCautionResponseDto): string {
    return d.dossierId !== null ? 'Déjà téléchargée : consultez son suivi' : 'Cette demande est déjà signée par la DT';
  }
  basculer(id: number): void { if (!this.selection.delete(id)) this.selection.add(id); }
  private get visibles(): DemandeCautionResponseDto[] { return (this.vue === 'kanban' ? this.colonnes.flatMap(c => c.demandes) : this.demandes).filter(d => this.estSelectionnable(d)); }
  get toutesLaPageSelectionnees(): boolean { return this.visibles.length > 0 && this.visibles.every(d => this.selection.has(d.id)); }
  get pageSelectionPartielle(): boolean { return !this.toutesLaPageSelectionnees && this.visibles.some(d => this.selection.has(d.id)); }
  basculerPage(event: Event): void {
    const cocher = (event.target as HTMLInputElement).checked;
    this.visibles.forEach(d => cocher ? this.selection.add(d.id) : this.selection.delete(d.id));
  }
  viderSelection(): void { this.selection.clear(); }

  /** Ouvre le document de signature des demandes cochées et télécharge son PDF généré par le serveur. */
  telechargerSelection(): void {
    if (this.selection.size > MAX_DEMANDES_IMPRESSION) {
      this.messageService.add({ severity: 'warn', summary: 'Trop de demandes', detail: `Au plus ${MAX_DEMANDES_IMPRESSION} demandes peuvent figurer dans un même document.` });
      return;
    }
    this.ouvrirDocument([...this.selection].sort((a, b) => a - b));
  }

  /** Télécharge une seule demande : elle forme son propre document de signature. */
  telechargerUne(demande: DemandeCautionResponseDto): void { this.ouvrirDocument([demande.id]); }

  private ouvrirDocument(ids: number[]): void {
    this.dossiers.ouvrirEtTelecharger(ids).subscribe(dossier => {
      this.selection.clear();
      this.router.navigate(['dossier', dossier.id], { relativeTo: this.route });
    });
  }

  libelle(statut: StatutDemande): string { return LIBELLES_STATUT[statut]; }
  /** Aide d'une colonne du Kanban (les indicateurs par état sont sur les tableaux de bord Finance et Marchés, GBAN-86). */
  aide(statut: StatutDemande): string { return AIDES_STATUT[statut] + '. Le statut change automatiquement : pas de déplacement manuel.'; }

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
    this.parametres.getParametres().subscribe({ next: p => this.delaiJoursOuvres = p.delaiJoursOuvres, error: () => { /* la légende garde son libellé générique */ } });
    this.route.queryParamMap.subscribe(params => { this.filtre = (params.get('statut') ?? '') as '' | StatutDemande; this.chargerListe(); });
  }
  changerVue(vue: 'tableau' | 'kanban'): void { this.vue = vue; this.page = 0; this.chargerListe(); }
  changerFiltre(event: Event): void { const value = (event.target as HTMLSelectElement).value; this.router.navigate([], { relativeTo: this.route, queryParams: { statut: value || null }, queryParamsHandling: 'merge' }); }
  changerRecherche(event: Event): void { this.recherche = (event.target as HTMLInputElement).value; this.page = 0; this.chargerListe(); }
  changerPageTable(event: TablePageEvent): void { this.taillePage = event.rows; this.page = Math.floor(event.first / event.rows); this.chargerListe(); }
  /** Lignes dépliées (clé = identifiant de la demande) : l'objet n'est affiché qu'au clic sur la ligne. */
  lignesOuvertes: Record<number, boolean> = {};
  basculerLigne(id: number): void { if (this.lignesOuvertes[id]) delete this.lignesOuvertes[id]; else this.lignesOuvertes[id] = true; this.lignesOuvertes = { ...this.lignesOuvertes }; }
  severite(statut: StatutDemande): 'warning' | 'info' | 'success' { return ({ A_SIGNER_DT: 'warning', A_SIGNER_DAF: 'info', A_RECUPERER_SECRETARIAT: 'success' } as const)[statut]; }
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
          this.chargerListe();
        },
      }),
    });
  }
  libelleDepot(mode: ModeDepot): string { return LIBELLES_MODE_DEPOT[mode]; }
  libelleType(type: string): string { return ({ PROVISOIRE: 'Provisoire', DEFINITIVE: 'Définitive', AVANCE: 'Restitution d’avance', RETENUE_GARANTIE: 'Retenue de garantie' } as Record<string, string>)[type] ?? type; }
  private chargerListe(): void {
    this.loading = true;
    if (this.vue === 'kanban') {
      forkJoin(this.statuts.map(statut => this.service.lister(statut, this.recherche, 0, 100))).subscribe({
        next: resultats => { this.colonnes = this.statuts.map((statut, i) => ({ statut, demandes: resultats[i].content, total: resultats[i].totalElements })); this.loading = false; },
        error: () => { this.loading = false; },
      });
      return;
    }
    this.service.lister(this.filtre || null, this.recherche, this.page, this.taillePage).subscribe({ next: result => { this.demandes = result.content; this.totalElements = result.totalElements; this.loading = false; }, error: () => { this.loading = false; } });
  }
}
