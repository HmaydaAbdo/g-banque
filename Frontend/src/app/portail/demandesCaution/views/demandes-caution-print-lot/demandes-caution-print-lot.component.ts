import { Component, OnInit, inject } from '@angular/core';
import { DecimalPipe, DatePipe } from '@angular/common';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { forkJoin } from 'rxjs';
import { DemandeCautionResponseDto } from '../../dtos/demande-caution-create.dto';
import { MAX_DEMANDES_IMPRESSION } from '../../impression-lot';
import { DemandeCautionService } from '../../services/demande-caution.service';

/**
 * Impression d'un lot : UN seul document regroupant les demandes choisies (tableau avec une colonne « Banque » que la DAF
 * renseigne pour chaque caution), signé une seule fois par la DT et par la DAF.
 * Les identifiants viennent du paramètre d'adresse « ids » (ex. ?ids=12,13,14).
 */
@Component({
  selector: 'app-demandes-caution-print-lot', standalone: true, imports: [RouterLink, DecimalPipe, DatePipe],
  template: `
    <main class="lot">
      <div class="barre">
        <a routerLink="/portail/demandes-caution"><i class="pi pi-arrow-left" aria-hidden="true"></i> Retour aux demandes</a>
        @if (demandes.length) {
          <div class="resume"><strong>{{ demandes.length }} demande{{ demandes.length > 1 ? 's' : '' }} dans le document</strong><span>{{ total | number:'1.2-2' }} MAD de cautions demandées · un seul document à signer</span></div>
          <button type="button" (click)="imprimer()"><i class="pi pi-print" aria-hidden="true"></i> Imprimer le document</button>
        }
      </div>
      @if (chargement) { <p class="etat" role="status">Préparation du document…</p> }
      @else if (erreur) { <p class="etat erreur" role="alert">{{ erreur }}</p> }
      @if (demandes.length) {
        <article class="document">
          <header class="brand"><img src="assets/staportLogo.png" alt="Staport"><div><strong>STAPORT</strong><span>Rdc N° 2, Avenue Yacoub El Marini</span><span>Résidence Jnane El Harti, Guéliz</span><span>40000 Marrakech, Maroc</span></div></header>
          <p class="doc-label">DIRECTION · DEMANDE INTERNE</p>
          <h1>Demande d’émission de cautions bancaires</h1>
          <p class="ref">{{ demandes.length }} caution{{ demandes.length > 1 ? 's' : '' }} · Émise le {{ aujourdhui | date:'dd/MM/yyyy' }}</p>
          <table>
            <thead><tr><th>Réf.</th><th>Numéro · objet ou marché</th><th>Ville</th><th>Nature</th><th class="num">Montant (MAD)</th><th>Date souhaitée</th><th>Modèle</th><th class="banque">Banque (DAF)</th></tr></thead>
            <tbody>@for (d of demandes; track d.id) {<tr><td>DC-{{ d.id }}</td><td><strong>{{ d.referenceContexte }}</strong><small>{{ d.nomMarche }}</small></td><td>{{ d.villeExecution || '—' }}</td><td>{{ typeLabel(d.typeCaution) }}</td><td class="num">{{ d.montantCaution | number:'1.2-2' }}</td><td>{{ d.dateSouhaitee | date:'dd/MM/yyyy' }}</td><td>{{ d.modeleCaution === 'STANDARD' ? 'Standard' : 'Spécifique (exemple joint)' }}</td><td class="banque"></td></tr>}</tbody>
            <tfoot><tr><td colspan="4">Total des cautions demandées</td><td class="num">{{ total | number:'1.2-2' }}</td><td colspan="3"></td></tr></tfoot>
          </table>
          <p class="instruction">Après signature de la Direction technique et de la Direction financière, le service Marchés numérise ce document signé et le rattache à chacune des demandes concernées dans G-Banque.</p>
          <div class="signatures">
            <section><h2>Direction technique (DT)</h2><p>Bon pour demande d’émission des {{ demandes.length }} caution{{ demandes.length > 1 ? 's' : '' }} ci-dessus</p><div class="signature-space"></div><span>Nom, date et signature</span></section>
            <section><h2>Direction financière (DF)</h2><p>Banque indiquée pour chaque caution et validation financière</p><div class="signature-space"></div><span>Nom, date et signature</span></section>
          </div>
          <footer>Document interne G-Banque · Demandes {{ references }} · Statut : À signer DT</footer>
        </article>
      }
    </main>`,
  styles: [`:host{display:block;height:100%;overflow:auto;background:var(--surface-ground);color:var(--text-color)}.lot{max-width:1100px;margin:auto;padding:0 1.5rem 2rem}.barre{position:sticky;top:0;z-index:5;display:flex;align-items:center;justify-content:space-between;gap:1rem;flex-wrap:wrap;padding:1rem 0;margin-bottom:1rem;background:var(--surface-ground);border-bottom:1px solid var(--surface-border)}.barre a{color:var(--primary-color);text-decoration:none;display:inline-flex;gap:.4rem;align-items:center}.resume{display:grid;gap:.15rem;flex:1;min-width:14rem}.resume span{font-size:.85rem;color:var(--text-color-secondary)}.barre button{border:0;border-radius:var(--border-radius);background:var(--primary-color);color:var(--primary-color-text);padding:.75rem 1.1rem;font-weight:700;cursor:pointer;display:inline-flex;gap:.5rem;align-items:center}.etat{padding:2rem;text-align:center;color:var(--text-color-secondary)}.erreur{color:var(--red-600)}.document{background:white;color:#18212b;padding:2.5rem;box-shadow:var(--card-shadow);display:grid;gap:1.1rem}.brand{display:flex;justify-content:space-between;align-items:center;border-bottom:2px solid #163a63;padding-bottom:1rem}.brand img{max-width:180px;max-height:70px;object-fit:contain}.brand div{display:grid;text-align:right;font-size:.85rem}.doc-label{color:#45647e;letter-spacing:.12em;font-size:.75rem;font-weight:700;margin:0}.document h1{font-size:1.6rem;margin:0}.ref{color:#526170;margin:0}table{width:100%;border-collapse:collapse;font-size:.85rem}th{text-align:left;font-size:.72rem;letter-spacing:.04em;text-transform:uppercase;color:#45647e;border-bottom:2px solid #163a63;padding:.5rem .45rem}td{padding:.6rem .45rem;border-bottom:1px solid #d3dce4;vertical-align:top}td small{display:block;color:#526170;margin-top:.15rem}tr{break-inside:avoid}.num{text-align:right;white-space:nowrap}.banque{width:20%;min-width:7rem}td.banque{border-left:1px dashed #9daab5;background:#f7f9fb}tfoot td{font-weight:700;border-bottom:0;border-top:2px solid #163a63}.instruction{padding:.85rem;background:#eef4f8;border-left:3px solid #39719b;font-size:.9rem;margin:0}.signatures{display:grid;grid-template-columns:1fr 1fr;gap:1.5rem;break-inside:avoid}.signatures section{border:1px solid #aab6c2;padding:1rem;min-height:190px}.signatures h2{font-size:1rem;margin:0 0 .4rem}.signatures p,.signatures span{font-size:.85rem;color:#526170}.signature-space{height:75px}.document footer{border-top:1px solid #d3dce4;padding-top:.6rem;font-size:.75rem;color:#526170}@media print{@page{size:A4 landscape;margin:12mm}:host{overflow:visible;height:auto;background:white}.lot{max-width:none;padding:0}.barre{display:none}.document{box-shadow:none;padding:0;gap:.8rem}thead{display:table-header-group}}@media(max-width:650px){.lot{padding:0 .75rem 1.5rem}.document{padding:1rem;overflow-x:auto}.signatures{grid-template-columns:1fr}}`],
})
export class DemandesCautionPrintLotComponent implements OnInit {
  private readonly route = inject(ActivatedRoute);
  private readonly service = inject(DemandeCautionService);
  demandes: DemandeCautionResponseDto[] = [];
  chargement = true;
  erreur = '';

  readonly aujourdhui = new Date();
  get references(): string { return this.demandes.map(d => 'DC-' + d.id).join(', '); }
  typeLabel(type: string): string { return ({ PROVISOIRE: 'Provisoire', DEFINITIVE: 'Définitive', AVANCE: 'Restitution d’avance', RETENUE_GARANTIE: 'Retenue de garantie' } as Record<string, string>)[type] ?? type; }

  get total(): number { return this.demandes.reduce((somme, d) => somme + (d.montantCaution ?? 0), 0); }

  ngOnInit(): void {
    const ids = [...new Set((this.route.snapshot.queryParamMap.get('ids') ?? '').split(',').map(Number).filter(id => Number.isInteger(id) && id > 0))];
    if (!ids.length) { this.chargement = false; this.erreur = 'Aucune demande à imprimer : sélectionnez des demandes dans la liste.'; return; }
    if (ids.length > MAX_DEMANDES_IMPRESSION) { this.chargement = false; this.erreur = `Au plus ${MAX_DEMANDES_IMPRESSION} demandes peuvent être incluses à la fois (${ids.length} demandés).`; return; }
    forkJoin(ids.map(id => this.service.consulter(id))).subscribe({
      next: demandes => { this.demandes = demandes; this.chargement = false; },
      error: () => { this.chargement = false; this.erreur = 'Impossible de charger toutes les demandes sélectionnées. Vérifiez qu’elles existent encore.'; },
    });
  }
  imprimer(): void { window.print(); }
}
