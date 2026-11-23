import { Component, OnInit, inject } from '@angular/core';
import { DecimalPipe } from '@angular/common';
import { Router, RouterLink, ActivatedRoute } from '@angular/router';
import { DemandeCautionResponseDto } from '../../dtos/demande-caution-create.dto';
import { DemandeCautionService } from '../../services/demande-caution.service';
import { ConfirmDialogModule } from 'primeng/confirmdialog';
import { ConfirmationService, MenuItem, MessageService } from 'primeng/api';
import { SplitButtonModule } from 'primeng/splitbutton';
import { MAX_DEMANDES_IMPRESSION } from '../../impression-lot';
import { AuthService } from '../../../../auth/services/auth.service';

@Component({
  selector: 'app-demandes-caution-dashboard', standalone: true, imports: [RouterLink, DecimalPipe, ConfirmDialogModule, SplitButtonModule], providers: [ConfirmationService],
  template: `
    <p-confirmDialog></p-confirmDialog>
    <main class="page">
      <header class="heading"><div><p class="eyebrow">CAUTIONS · DEMANDES</p><h1>Demandes de caution</h1><p>Suivez, modifiez et imprimez les demandes internes de caution.</p></div><div class="header-actions"><p-splitButton label="Importer un fichier Excel" icon="pi pi-file-excel" severity="secondary" [model]="menuImport" appendTo="body" (onClick)="importer()"></p-splitButton><a class="primary" routerLink="nouvelle">Nouvelle demande</a></div></header>
      <section class="kpi" aria-label="Indicateur de demandes"><span class="kpi-number">{{ total }}</span><span><strong>À signer DT</strong><small>Demande enregistrée, formulaire à imprimer</small></span></section>
      <nav class="tabs" aria-label="Mode d’affichage"><button type="button" [class.active]="vue === 'tableau'" (click)="changerVue('tableau')">Tableau</button><button type="button" [class.active]="vue === 'kanban'" (click)="changerVue('kanban')">Kanban</button></nav>
      @if (vue === 'tableau') {
        <section class="panel"><div class="panel-heading"><div><h2>Demandes enregistrées</h2><p>Filtre par état : <strong>À signer DT</strong></p></div><div class="filters"><label>Rechercher <input type="search" [value]="recherche" (input)="changerRecherche($event)" placeholder="Référence, marché, maître d’ouvrage"></label><label>État <select [value]="filtre" (change)="changerFiltre($event)"><option value="">Tous les états</option><option value="A_SIGNER_DT">À signer DT</option></select></label></div></div>
          @if (loading) { <p role="status">Chargement des demandes…</p> } @else if (!demandes.length) { <div class="empty"><strong>Aucune demande à afficher</strong><span>Les demandes créées apparaîtront ici.</span></div> } @else {
            <div class="table-wrap"><table><thead><tr><th class="sel"><input type="checkbox" [checked]="toutesLaPageSelectionnees" [indeterminate]="pageSelectionPartielle" (change)="basculerPage($event)" aria-label="Sélectionner toutes les demandes de la page"></th><th>N°</th><th>Numéro · objet ou marché</th><th>Type</th><th>Montant caution</th><th>Date souhaitée</th><th>État</th><th>Actions</th></tr></thead><tbody>@for (d of demandes; track d.id) {<tr [class.selectionnee]="estSelectionnee(d.id)"><td class="sel"><input type="checkbox" [checked]="estSelectionnee(d.id)" (change)="basculer(d.id)" [attr.aria-label]="'Sélectionner la demande n° ' + d.id"></td><td>#{{ d.id }}</td><td><strong>{{ d.referenceContexte }}</strong><small>{{ d.nomMarche }}</small></td><td>{{ libelleType(d.typeCaution) }}</td><td>{{ d.montantCaution | number:'1.2-2' }} MAD</td><td>{{ d.dateSouhaitee }}</td><td><span class="badge">À signer DT</span></td><td class="actions"><a [routerLink]="['modifier', d.id]" title="Modifier la demande"><i class="pi pi-pencil" aria-hidden="true"></i> Modifier</a><a [routerLink]="['imprimer', d.id]" title="Ouvrir le formulaire imprimable"><i class="pi pi-print" aria-hidden="true"></i> Imprimer</a>@if (isSystemAdmin) {<button type="button" class="danger" (click)="supprimer(d)" title="Supprimer définitivement"><i class="pi pi-trash" aria-hidden="true"></i> Supprimer</button>}</td></tr>}</tbody></table></div>
          }
          @if (totalElements > taillePage) {<nav class="pager" aria-label="Pagination"><button type="button" [disabled]="page === 0" (click)="allerPage(page - 1)">Précédent</button><span>Page {{ page + 1 }} · {{ totalElements }} demandes</span><button type="button" [disabled]="(page + 1) * taillePage >= totalElements" (click)="allerPage(page + 1)">Suivant</button></nav>}
        </section>
      } @else {
        <section class="kanban" aria-label="Demandes par état"><article class="lane"><header><label class="lane-sel"><input type="checkbox" [checked]="toutesLaPageSelectionnees" [indeterminate]="pageSelectionPartielle" (change)="basculerPage($event)" aria-label="Sélectionner toutes les cartes de la colonne"> <span>À signer DT</span></label><b>{{ total }}</b></header><p class="lane-hint">Le statut change automatiquement selon l’avancement dans G-Banque : les cartes ne se déplacent pas à la main. Cochez des cartes pour imprimer un document groupé.</p>@for (d of demandes; track d.id) {<article class="card" [class.selectionnee]="estSelectionnee(d.id)"><label class="card-sel"><input type="checkbox" [checked]="estSelectionnee(d.id)" (change)="basculer(d.id)" [attr.aria-label]="'Sélectionner la demande n° ' + d.id"></label><button class="card-corps" type="button" (click)="ouvrirDansTableau()"><span class="card-top">Demande #{{ d.id }} <span class="badge">À signer DT</span></span><strong>{{ d.referenceContexte }} · {{ d.nomMarche }}</strong><span>{{ libelleType(d.typeCaution) }} · {{ d.montantCaution | number:'1.2-2' }} MAD</span><small>Souhaitée le {{ d.dateSouhaitee }}</small></button><footer class="card-actions"><a [routerLink]="['modifier', d.id]"><i class="pi pi-pencil" aria-hidden="true"></i> Modifier</a><a [routerLink]="['imprimer', d.id]"><i class="pi pi-print" aria-hidden="true"></i> Imprimer</a></footer></article>} @if (!demandes.length) {<div class="empty">Aucune demande dans cet état.</div>}</article></section>
      }
        @if (selection.size) {<aside class="barre-selection" role="region" aria-label="Demandes sélectionnées"><span class="compte">{{ selection.size }}</span><span class="texte"><strong>demande{{ selection.size > 1 ? 's sélectionnées' : ' sélectionnée' }}</strong><small>Un seul document à signer par la DT et la DAF</small></span><button type="button" class="lien" (click)="viderSelection()">Tout désélectionner</button><button type="button" class="imprimer" (click)="imprimerSelection()"><i class="pi pi-print" aria-hidden="true"></i> Imprimer le document groupé</button></aside>}
    </main>`,
  styles: [`:host{display:block;height:100%;overflow:auto}.page{max-width:1440px;margin:auto;padding:var(--space-6,1.5rem);display:grid;gap:var(--space-5,1.25rem);color:var(--text-color)}.heading{display:flex;justify-content:space-between;align-items:center;gap:1rem}.eyebrow{font-size:.75rem;letter-spacing:.08em;font-weight:700;color:var(--text-color-secondary);margin:0 0 .4rem}.heading h1{margin:0;font-size:1.7rem}.heading p{color:var(--text-color-secondary)}.header-actions{display:flex;align-items:center;gap:.75rem;flex-wrap:wrap}.primary{background:var(--primary-color);color:var(--primary-color-text);text-decoration:none;padding:.75rem 1rem;border-radius:var(--border-radius);font-weight:700}.kpi,.panel,.lane{background:var(--surface-card);border:1px solid var(--surface-border);border-radius:var(--border-radius);padding:1.25rem}.kpi{display:flex;align-items:center;gap:1rem;max-width:420px}.kpi-number{font-size:2rem;font-weight:750;color:var(--primary-color)}.kpi span:last-child{display:grid;gap:.25rem}.kpi small,.panel p,.lane-hint{color:var(--text-color-secondary)}.tabs{display:flex;border-bottom:1px solid var(--surface-border);gap:.5rem}.tabs button{padding:.8rem 1rem;border:0;border-bottom:2px solid transparent;background:transparent;color:var(--text-color-secondary);font:inherit;cursor:pointer}.tabs button.active{color:var(--primary-color);border-color:var(--primary-color);font-weight:700}.panel-heading{display:flex;justify-content:space-between;align-items:center;gap:1rem}.panel-heading h2{margin:0}.panel-heading p{margin:.35rem 0}.panel-heading label{display:flex;align-items:center;gap:.5rem}.panel select,.filters input{padding:.6rem;border:1px solid var(--surface-border);border-radius:var(--border-radius);background:var(--surface-card);color:var(--text-color)}.filters{display:flex;align-items:end;gap:1rem}.filters label{display:grid;gap:.35rem}.filters input{min-width:17rem}.table-wrap{overflow:auto}table{width:100%;border-collapse:collapse;margin-top:1rem}th,td{text-align:left;padding:.85rem .65rem;border-bottom:1px solid var(--surface-border);white-space:nowrap}th{font-size:.8rem;color:var(--text-color-secondary)}td small{display:block;color:var(--text-color-secondary);margin-top:.2rem}.badge{display:inline-flex;border-radius:999px;background:var(--yellow-100);color:var(--yellow-900);padding:.25rem .6rem;font-size:.78rem;font-weight:700}.empty{display:grid;gap:.4rem;padding:2rem;text-align:center;color:var(--text-color-secondary)}.kanban{display:grid;grid-template-columns:minmax(280px,460px)}.lane header,.card-top{display:flex;justify-content:space-between;align-items:center}.card-top{padding-right:2rem}.lane header{font-weight:700}.lane header b{background:var(--surface-ground);padding:.25rem .6rem;border-radius:999px}.card{position:relative;width:100%;display:grid;gap:.7rem;text-align:left;background:var(--surface-ground);color:var(--text-color);border:1px solid var(--surface-border);border-radius:var(--border-radius);padding:1rem;margin-top:.75rem;cursor:pointer}.card-sel{position:absolute;top:.9rem;right:.9rem;z-index:1}.card-sel input,.lane-sel input{width:1.1rem;height:1.1rem;cursor:pointer;accent-color:var(--primary-color)}.lane-sel{display:flex;align-items:center;gap:.5rem}.card-corps{display:grid;gap:.7rem;text-align:left;background:transparent;border:0;padding:0;color:inherit;font:inherit;cursor:pointer}.card-actions{display:flex;gap:1rem;border-top:1px solid var(--surface-border);padding-top:.6rem}.card-actions a{display:inline-flex;gap:.35rem;align-items:center;text-decoration:none}.card.selectionnee{border-color:var(--primary-color)}.card:hover{border-color:var(--primary-color)}.card small{color:var(--text-color-secondary)}a{color:var(--primary-color)}.actions{display:flex;gap:1rem;align-items:center}.actions a{display:inline-flex;gap:.35rem;align-items:center;text-decoration:none}.actions .danger{display:inline-flex;gap:.35rem;align-items:center;border:0;background:transparent;color:var(--red-600);font:inherit;cursor:pointer;padding:0}.pager{display:flex;justify-content:center;align-items:center;gap:1rem;padding:1rem}.pager button{padding:.55rem .9rem;border:1px solid var(--surface-border);border-radius:var(--border-radius);background:var(--surface-card);color:var(--text-color);cursor:pointer}.pager button:disabled{opacity:.5;cursor:default}td.sel,th.sel{width:2.5rem;padding-right:0}.sel input{width:1.1rem;height:1.1rem;cursor:pointer;accent-color:var(--primary-color)}tr.selectionnee td{background:color-mix(in srgb,var(--primary-color) 7%,transparent)}.barre-selection{position:sticky;bottom:1rem;display:flex;align-items:center;gap:1rem;margin:0 auto;max-width:760px;width:100%;padding:.75rem 1rem;background:var(--surface-card);border:1px solid var(--primary-color);border-radius:.75rem;box-shadow:0 10px 30px rgba(0,0,0,.18);z-index:10}.barre-selection .compte{min-width:2.2rem;height:2.2rem;display:grid;place-items:center;border-radius:50%;background:var(--primary-color);color:var(--primary-color-text);font-weight:750}.barre-selection .texte{display:grid;flex:1}.barre-selection small{color:var(--text-color-secondary)}.barre-selection .lien{border:0;background:transparent;color:var(--text-color-secondary);text-decoration:underline;font:inherit;cursor:pointer}.barre-selection .imprimer{display:inline-flex;gap:.5rem;align-items:center;border:0;border-radius:var(--border-radius);background:var(--primary-color);color:var(--primary-color-text);padding:.7rem 1rem;font:inherit;font-weight:700;cursor:pointer}@media(max-width:700px){.barre-selection{flex-wrap:wrap}.page{padding:1rem}.heading,.panel-heading{align-items:flex-start;flex-direction:column}.filters{align-items:stretch;flex-direction:column;width:100%}.filters input{min-width:0}.primary{width:100%;text-align:center}.kpi{max-width:none}.table-wrap{margin-inline:-.5rem}}`],
})
export class DemandesCautionDashboardComponent implements OnInit {
  private readonly service = inject(DemandeCautionService);
  private readonly router = inject(Router);
  private readonly route = inject(ActivatedRoute);
  private readonly confirmationService = inject(ConfirmationService);
  private readonly messageService = inject(MessageService);
  readonly isSystemAdmin = inject(AuthService).isSystemAdmin();
  demandes: DemandeCautionResponseDto[] = [];
  total = 0;
  totalElements = 0;
  page = 0;
  readonly taillePage = 20;
  recherche = '';
  loading = true;
  vue: 'tableau' | 'kanban' = 'tableau';
  /** Identifiants des demandes cochées, conservés d'une page de la liste à l'autre. */
  readonly selection = new Set<number>();
  filtre = '';
  readonly menuImport: MenuItem[] = [{ label: 'Télécharger le modèle Excel', icon: 'pi pi-download', command: () => this.telechargerModele() }];
  estSelectionnee(id: number): boolean { return this.selection.has(id); }
  basculer(id: number): void { if (!this.selection.delete(id)) this.selection.add(id); }
  get toutesLaPageSelectionnees(): boolean { return this.demandes.length > 0 && this.demandes.every(d => this.selection.has(d.id)); }
  get pageSelectionPartielle(): boolean { return !this.toutesLaPageSelectionnees && this.demandes.some(d => this.selection.has(d.id)); }
  basculerPage(event: Event): void {
    const cocher = (event.target as HTMLInputElement).checked;
    this.demandes.forEach(d => cocher ? this.selection.add(d.id) : this.selection.delete(d.id));
  }
  viderSelection(): void { this.selection.clear(); }
  imprimerSelection(): void {
    if (this.selection.size > MAX_DEMANDES_IMPRESSION) {
      this.messageService.add({ severity: 'warn', summary: 'Trop de demandes', detail: `Au plus ${MAX_DEMANDES_IMPRESSION} demandes peuvent être incluses à la fois.` });
      return;
    }
    this.router.navigate(['imprimer-lot'], { relativeTo: this.route, queryParams: { ids: [...this.selection].sort((a, b) => a - b).join(',') } });
  }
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
    this.route.queryParamMap.subscribe(params => { this.filtre = params.get('statut') ?? ''; this.charger(); });
  }
  changerVue(vue: 'tableau' | 'kanban'): void { this.vue = vue; this.page = 0; this.chargerListe(); }
  changerFiltre(event: Event): void { const value = (event.target as HTMLSelectElement).value; this.router.navigate([], { relativeTo: this.route, queryParams: { statut: value || null }, queryParamsHandling: 'merge' }); }
  changerRecherche(event: Event): void { this.recherche = (event.target as HTMLInputElement).value; this.page = 0; this.chargerListe(); }
  allerPage(page: number): void { this.page = page; this.chargerListe(); }
  ouvrirDansTableau(): void { this.vue = 'tableau'; this.router.navigate([], { relativeTo: this.route, queryParams: { statut: 'A_SIGNER_DT' }, queryParamsHandling: 'merge' }); }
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
          this.charger();
        },
      }),
    });
  }
  libelleType(type: string): string { return ({ PROVISOIRE: 'Provisoire', DEFINITIVE: 'Définitive', AVANCE: 'Restitution d’avance', RETENUE_GARANTIE: 'Retenue de garantie' } as Record<string, string>)[type] ?? type; }
  private charger(): void {
    this.loading = true;
    this.chargerListe();
    this.service.compter('A_SIGNER_DT').subscribe({ next: count => this.total = count, error: () => this.total = 0 });
  }
  private chargerListe(): void {
    this.loading = true;
    this.service.lister(this.filtre || null, this.recherche, this.page, this.vue === 'kanban' ? 100 : this.taillePage).subscribe({ next: result => { this.demandes = result.content; this.totalElements = result.totalElements; this.loading = false; }, error: () => { this.loading = false; } });
  }
}
