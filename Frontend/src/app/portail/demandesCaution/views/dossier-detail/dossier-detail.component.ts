import { Component, OnInit, inject } from '@angular/core';
import { DatePipe, DecimalPipe } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { ConfirmationService, MessageService } from 'primeng/api';
import { ConfirmDialogModule } from 'primeng/confirmdialog';
import { DialogModule } from 'primeng/dialog';
import { AuthService } from '../../../../auth/services/auth.service';
import { ApercuCourrier, DossierSignature, LIBELLES_STATUT, STATUTS_DU_CIRCUIT, StatutDemande } from '../../dtos/dossier-signature.dto';
import { DossierSignatureService } from '../../services/dossier-signature.service';

/**
 * Document de signature d'un ou plusieurs demandes : suivi du circuit (DT → DAF → secrétariat), dépôt des scans signés,
 * saisie des banques et courriers aux banques. Chaque action n'est proposée qu'à l'état et au service qui conviennent.
 */
@Component({
  selector: 'app-dossier-detail',
  standalone: true,
  imports: [RouterLink, DatePipe, DecimalPipe, FormsModule, ConfirmDialogModule, DialogModule],
  providers: [ConfirmationService],
  template: `
    <p-confirmDialog></p-confirmDialog>
    @if (dossier; as d) {
      <main class="page">
        <a class="retour" routerLink="/portail/demandes-caution"><i class="pi pi-arrow-left" aria-hidden="true"></i> Demandes de caution</a>
        <header class="heading">
          <div>
            <p class="eyebrow">CAUTIONS · DOCUMENT DE SIGNATURE</p>
            <h1>Document DS-{{ d.id }}</h1>
            <p>{{ d.demandes.length }} demande{{ d.demandes.length > 1 ? 's' : '' }} · {{ d.total | number:'1.2-2' }} MAD · créé le {{ d.createdAt | date:'dd/MM/yyyy' }} par {{ d.creePar }}</p>
          </div>
          <a class="primary" [routerLink]="['imprimer']"><i class="pi pi-print" aria-hidden="true"></i> Imprimer le document</a>
        </header>

        <ol class="circuit" aria-label="Avancement du circuit">
          @for (etat of etats; track etat; let i = $index) {
            <li [class.actif]="etat === d.statut" [class.fait]="i < indexStatut(d.statut)"><span class="rond">{{ i < indexStatut(d.statut) ? '✓' : i + 1 }}</span><span>{{ libelle(etat) }}</span></li>
          }
        </ol>

        <section class="carte etape" aria-live="polite">
          @switch (d.statut) {
            @case ('A_SIGNER_DT') {
              <h2>Prochaine étape : signature de la Direction technique</h2>
              <p>Imprimez le document et faites-le signer par la DT. Le service Marchés dépose ensuite le scan du document signé : toutes les demandes passent alors à « À signer DAF ».</p>
              <div class="actions">
                @if (peutMarches) { <label class="bouton"><i class="pi pi-upload" aria-hidden="true"></i> Déposer le scan signé par la DT<input type="file" accept=".pdf,.png,.jpg,.jpeg" (change)="deposerDt($event)" hidden></label> }
                @else { <p class="aide">Le dépôt du scan est réservé au service Marchés.</p> }
                <button type="button" class="lien danger" (click)="defaire()"><i class="pi pi-times" aria-hidden="true"></i> Défaire ce document</button>
              </div>
            }
            @case ('A_SIGNER_DAF') {
              <h2>Prochaine étape : choix des banques et signature de la DAF</h2>
              <p>Téléchargez et imprimez le document signé par la DT, puis remettez-le à la DAF : elle choisit la banque de chaque caution et signe l’ensemble. Saisissez ensuite ces banques dans G-Banque avant de déposer le document signé par les deux directions.</p>
              <div class="actions">
                <button type="button" class="bouton secondaire" (click)="telecharger('dt')"><i class="pi pi-download" aria-hidden="true"></i> Télécharger le scan signé par la DT</button>
                @if (peutFinance) {
                  <a class="bouton" [routerLink]="['banques']"><i class="pi pi-building-columns" aria-hidden="true"></i> {{ nbBanques(d) ? 'Revoir les banques' : 'Saisir les banques' }}</a>
                  @if (nbBanques(d) === d.demandes.length) {
                    <label class="bouton"><i class="pi pi-upload" aria-hidden="true"></i> Déposer le scan signé DT + DAF<input type="file" accept=".pdf,.png,.jpg,.jpeg" (change)="deposerSigne($event)" hidden></label>
                  } @else {
                    <span class="aide">{{ nbBanques(d) }} / {{ d.demandes.length }} banque{{ d.demandes.length > 1 ? 's' : '' }} saisie{{ nbBanques(d) > 1 ? 's' : '' }} : complétez-les pour déposer le document signé.</span>
                  }
                } @else { <p class="aide">La saisie des banques et le dépôt du document signé par la DAF sont réservés au service Finance.</p> }
                @if (peutMarches) { <label class="lien"><i class="pi pi-refresh" aria-hidden="true"></i> Remplacer le scan de la DT<input type="file" accept=".pdf,.png,.jpg,.jpeg" (change)="deposerDt($event)" hidden></label> }
              </div>
            }
            @case ('A_RECUPERER_SECRETARIAT') {
              <h2>Prochaine étape : le secrétariat récupère la demande papier</h2>
              <p>Les banques sont saisies et le document porte les deux signatures. Le secrétariat remet la demande papier au coursier, qui la dépose à la banque. Finance peut envoyer à chaque banque le courrier standard avec la demande et le modèle en pièces jointes.</p>
              <div class="actions">
                <button type="button" class="bouton secondaire" (click)="telecharger('signe')"><i class="pi pi-download" aria-hidden="true"></i> Télécharger le document signé</button>
              </div>
            }
          }
        </section>

        <section class="carte">
          <h2>Demandes du document</h2>
          <div class="table-wrap"><table>
            <thead><tr><th>Réf.</th><th>Numéro · objet ou marché</th><th>Nature</th><th class="num">Montant (MAD)</th><th>Modèle</th><th>Banque</th></tr></thead>
            <tbody>
              @for (demande of d.demandes; track demande.id) {
                <tr><td>DC-{{ demande.id }}</td><td><strong>{{ demande.referenceContexte }}</strong><small>{{ demande.nomMarche }}</small></td><td>{{ nature(demande.typeCaution) }}</td><td class="num">{{ demande.montantCaution | number:'1.2-2' }}</td><td>{{ demande.modeleCaution === 'STANDARD' ? 'Standard' : 'Spécifique' }}</td><td>@if (demande.banqueNom) { {{ demande.banqueNom }} } @else { <span class="aide">à saisir</span> }</td></tr>
              }
            </tbody>
          </table></div>
        </section>

        <section class="carte">
          <h2>Documents signés</h2>
          <ul class="liste">
            <li><strong>Signé par la DT</strong> @if (d.scanDt) { <span>{{ d.scanDt.nomFichier }} — déposé par {{ d.scanDt.deposePar }} le {{ d.scanDt.deposeLe | date:'dd/MM/yyyy HH:mm' }}</span><button type="button" class="lien" (click)="telecharger('dt')">Télécharger</button> } @else { <span class="aide">Pas encore déposé</span> }</li>
            <li><strong>Signé par la DT et la DAF</strong> @if (d.scanSigne) { <span>{{ d.scanSigne.nomFichier }} — déposé par {{ d.scanSigne.deposePar }} le {{ d.scanSigne.deposeLe | date:'dd/MM/yyyy HH:mm' }}</span><button type="button" class="lien" (click)="telecharger('signe')">Télécharger</button> } @else { <span class="aide">Pas encore déposé</span> }</li>
          </ul>
        </section>

        @if (d.statut === 'A_RECUPERER_SECRETARIAT') {
          <section class="carte">
            <h2>Courriers aux banques</h2>
            @if (!peutFinance) { <p class="aide">L’envoi des courriers est réservé au service Finance.</p> }
            <ul class="liste">
              @for (banque of banques(d); track banque.id) {
                <li><strong>{{ banque.nom }}</strong><span>{{ banque.nombre }} caution{{ banque.nombre > 1 ? 's' : '' }}@if (dernierEnvoi(d, banque.id); as envoi) { · envoyé le {{ envoi.envoyeLe | date:'dd/MM/yyyy HH:mm' }} à {{ envoi.destinataires }} (par {{ envoi.envoyePar }}) }</span>
                  @if (peutFinance) { <button type="button" class="bouton secondaire" (click)="preparerCourrier(banque.id)"><i class="pi pi-envelope" aria-hidden="true"></i> {{ dernierEnvoi(d, banque.id) ? 'Renvoyer le courrier' : 'Préparer le courrier' }}</button> }
                </li>
              }
            </ul>
          </section>
        }
      </main>

      <p-dialog [(visible)]="courrierOuvert" [modal]="true" [style]="{ width: 'min(52rem, 96vw)' }" header="Courrier à la banque" [draggable]="false">
        @if (apercu; as a) {
          <div class="courrier">
            <p class="courrier-banque"><i class="pi pi-building-columns" aria-hidden="true"></i> {{ a.banqueNom }} · {{ a.nombreCautions }} caution{{ a.nombreCautions > 1 ? 's' : '' }}</p>
            @if (a.dejaEnvoye) { <p class="alerte">Un courrier a déjà été envoyé à cette banque pour ce document. Vous pouvez le renvoyer.</p> }
            <label class="champ"><span>Destinataire(s) — adresses séparées par une virgule <b>*</b></span><input type="text" [(ngModel)]="destinataires" placeholder="agence@banque.ma"></label>
            <label class="champ"><span>En copie (Finance, Marchés, secrétariat…)</span><input type="text" [(ngModel)]="copies" placeholder="finance@staport.ma, marches@staport.ma, secretariat@staport.ma"></label>
            <p class="champ-aide">Les adresses saisies sont mémorisées sur ce poste pour cette banque.</p>
            <p class="objet"><strong>Objet :</strong> {{ a.objet }}</p>
            <div class="apercu" [innerHTML]="a.corpsHtml"></div>
            <p class="pieces"><strong>Pièces jointes :</strong></p>
            <ul class="pieces-liste">@for (piece of a.piecesJointes; track piece) { <li><i class="pi pi-paperclip" aria-hidden="true"></i> {{ piece }}</li> }</ul>
          </div>
          <ng-template pTemplate="footer">
            <button type="button" class="bouton secondaire" (click)="courrierOuvert = false">Annuler</button>
            <button type="button" class="bouton" [disabled]="envoiEnCours || !destinataires.trim()" (click)="envoyerCourrier()"><i class="pi pi-send" aria-hidden="true"></i> {{ envoiEnCours ? 'Envoi…' : 'Envoyer le courrier' }}</button>
          </ng-template>
        }
      </p-dialog>
    } @else if (erreur) {
      <main class="page"><p class="alerte" role="alert">{{ erreur }}</p><a routerLink="/portail/demandes-caution">Retour aux demandes</a></main>
    } @else {
      <main class="page"><p role="status">Chargement du document…</p></main>
    }`,
  styles: [`:host{display:block;height:100%;overflow:auto}.page{max-width:1100px;margin:auto;padding:1.5rem;display:grid;gap:1.25rem;color:var(--text-color)}.retour{color:var(--primary-color);text-decoration:none;display:inline-flex;gap:.4rem;align-items:center}.heading{display:flex;justify-content:space-between;align-items:center;gap:1rem;flex-wrap:wrap}.heading h1{margin:0;font-size:1.7rem}.heading p{color:var(--text-color-secondary);margin:.3rem 0 0}.eyebrow{font-size:.75rem;letter-spacing:.08em;font-weight:700;color:var(--text-color-secondary);margin:0 0 .4rem!important}.primary,.bouton{display:inline-flex;gap:.5rem;align-items:center;border:0;background:var(--primary-color);color:var(--primary-color-text);text-decoration:none;padding:.7rem 1rem;border-radius:var(--border-radius);font:inherit;font-weight:700;cursor:pointer}.bouton.secondaire{background:transparent;color:var(--primary-color);border:1px solid var(--primary-color)}.bouton:disabled{opacity:.5;cursor:default}.circuit{display:flex;gap:0;list-style:none;margin:0;padding:0;background:var(--surface-card);border:1px solid var(--surface-border);border-radius:var(--border-radius);overflow:hidden}.circuit li{flex:1;display:flex;align-items:center;gap:.65rem;padding:.9rem 1rem;color:var(--text-color-secondary);border-right:1px solid var(--surface-border)}.circuit li:last-child{border-right:0}.circuit .rond{width:1.7rem;height:1.7rem;display:grid;place-items:center;border-radius:50%;border:2px solid var(--surface-border);font-size:.8rem;font-weight:700}.circuit li.actif{color:var(--text-color);font-weight:700;background:color-mix(in srgb,var(--primary-color) 8%,transparent)}.circuit li.actif .rond{background:var(--primary-color);border-color:var(--primary-color);color:var(--primary-color-text)}.circuit li.fait .rond{background:var(--green-600);border-color:var(--green-600);color:#fff}.carte{background:var(--surface-card);border:1px solid var(--surface-border);border-radius:var(--border-radius);padding:1.25rem}.carte h2{margin:0 0 .6rem;font-size:1.05rem}.etape{border-color:var(--primary-color)}.etape p{margin:0 0 1rem;color:var(--text-color-secondary)}.actions{display:flex;gap:.75rem;align-items:center;flex-wrap:wrap}.aide{color:var(--text-color-secondary);font-size:.88rem}.lien{display:inline-flex;gap:.4rem;align-items:center;border:0;background:transparent;color:var(--primary-color);font:inherit;cursor:pointer;text-decoration:underline;padding:0}.lien.danger{color:var(--red-600)}.table-wrap{overflow:auto}table{width:100%;border-collapse:collapse}th,td{text-align:left;padding:.7rem .55rem;border-bottom:1px solid var(--surface-border)}th{font-size:.78rem;color:var(--text-color-secondary)}td small{display:block;color:var(--text-color-secondary)}.num{text-align:right;white-space:nowrap}.liste{list-style:none;margin:0;padding:0;display:grid;gap:.7rem}.liste li{display:flex;gap:.9rem;align-items:center;flex-wrap:wrap}.liste li span{color:var(--text-color-secondary)}.courrier{display:grid;gap:.75rem}.courrier-banque{font-weight:700;margin:0}.champ{display:grid;gap:.3rem}.champ input{padding:.6rem;border:1px solid var(--surface-border);border-radius:var(--border-radius);background:var(--surface-card);color:var(--text-color)}.champ-aide{margin:0;font-size:.8rem;color:var(--text-color-secondary)}.objet{margin:0}.apercu{border:1px solid var(--surface-border);border-radius:var(--border-radius);padding:1rem;background:#fff;color:#1f2933;max-height:18rem;overflow:auto}.pieces{margin:0}.pieces-liste{margin:0;padding-left:1.1rem}.alerta,.alerte{padding:.7rem 1rem;border-radius:var(--border-radius);background:color-mix(in srgb,var(--orange-500,#f59e0b) 14%,var(--surface-card));margin:0}@media(max-width:700px){.circuit{flex-direction:column}.circuit li{border-right:0;border-bottom:1px solid var(--surface-border)}.page{padding:1rem}}`],
})
export class DossierDetailComponent implements OnInit {
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);
  private readonly service = inject(DossierSignatureService);
  private readonly messages = inject(MessageService);
  private readonly confirmation = inject(ConfirmationService);
  private readonly auth = inject(AuthService);

  readonly etats = STATUTS_DU_CIRCUIT;
  dossier: DossierSignature | null = null;
  erreur = '';

  courrierOuvert = false;
  apercu: ApercuCourrier | null = null;
  destinataires = '';
  copies = '';
  envoiEnCours = false;

  /** Dépôt du scan DT : service Marchés ; banques, scan DT + DAF et courriers : service Finance (administrateur : les deux). */
  get peutMarches(): boolean { return this.auth.isSystemAdmin() || this.auth.belongsToDepartment('MARCHES'); }
  get peutFinance(): boolean { return this.auth.isSystemAdmin() || this.auth.belongsToDepartment('Finance'); }

  ngOnInit(): void {
    const id = Number(this.route.snapshot.paramMap.get('id'));
    if (!Number.isInteger(id) || id <= 0) { this.erreur = 'Document introuvable.'; return; }
    this.service.consulter(id).subscribe({ next: d => this.dossier = d, error: () => this.erreur = 'Impossible de charger ce document. Vérifiez qu’il existe encore.' });
  }

  libelle(statut: StatutDemande): string { return LIBELLES_STATUT[statut]; }
  indexStatut(statut: StatutDemande): number { return this.etats.indexOf(statut); }
  nature(type: string): string { return ({ PROVISOIRE: 'Provisoire', DEFINITIVE: 'Définitive', AVANCE: 'Restitution d’avance', RETENUE_GARANTIE: 'Retenue de garantie' } as Record<string, string>)[type] ?? type; }
  nbBanques(d: DossierSignature): number { return d.demandes.filter(x => x.banqueId !== null).length; }

  /** Banques du document avec le nombre de cautions qui leur sont destinées. */
  banques(d: DossierSignature): { id: number; nom: string; nombre: number }[] {
    const parBanque = new Map<number, { id: number; nom: string; nombre: number }>();
    d.demandes.forEach(x => {
      if (x.banqueId === null) return;
      const courante = parBanque.get(x.banqueId) ?? { id: x.banqueId, nom: x.banqueNom ?? '', nombre: 0 };
      courante.nombre++;
      parBanque.set(x.banqueId, courante);
    });
    return [...parBanque.values()];
  }

  dernierEnvoi(d: DossierSignature, banqueId: number) { return d.envois.find(e => e.banqueId === banqueId) ?? null; }

  deposerDt(event: Event): void {
    const fichier = this.fichierChoisi(event);
    if (!fichier || !this.dossier) return;
    this.service.deposerScanDt(this.dossier.id, fichier).subscribe(d => {
      this.dossier = d;
      this.messages.add({ severity: 'success', summary: 'Scan déposé', detail: 'Les demandes passent à « À signer DAF ».' });
    });
  }

  deposerSigne(event: Event): void {
    const fichier = this.fichierChoisi(event);
    if (!fichier || !this.dossier) return;
    this.service.deposerScanSigne(this.dossier.id, fichier).subscribe(d => {
      this.dossier = d;
      this.messages.add({ severity: 'success', summary: 'Document signé déposé', detail: 'Les demandes passent à « À récupérer par secrétariat ».' });
    });
  }

  telecharger(quel: 'dt' | 'signe'): void {
    if (!this.dossier) return;
    const scan = quel === 'dt' ? this.dossier.scanDt : this.dossier.scanSigne;
    const flux = quel === 'dt' ? this.service.telechargerScanDt(this.dossier.id) : this.service.telechargerScanSigne(this.dossier.id);
    flux.subscribe(blob => {
      const lien = document.createElement('a');
      lien.href = URL.createObjectURL(blob);
      lien.download = scan?.nomFichier ?? 'document-signe.pdf';
      lien.click();
      URL.revokeObjectURL(lien.href);
    });
  }

  defaire(): void {
    if (!this.dossier) return;
    const id = this.dossier.id;
    this.confirmation.confirm({
      message: `Défaire le document DS-${id} ? Ses demandes redeviennent libres et pourront être regroupées autrement.`,
      header: 'Défaire le document', icon: 'pi pi-exclamation-triangle', acceptLabel: 'Défaire', rejectLabel: 'Annuler',
      accept: () => this.service.dissoudre(id).subscribe(() => this.router.navigate(['/portail/demandes-caution'])),
    });
  }

  preparerCourrier(banqueId: number): void {
    if (!this.dossier) return;
    this.service.apercuCourrier(this.dossier.id, banqueId).subscribe(a => {
      this.apercu = a;
      const memo = this.lireMemo(banqueId);
      this.destinataires = memo.destinataires;
      this.copies = memo.copies;
      this.courrierOuvert = true;
    });
  }

  envoyerCourrier(): void {
    if (!this.dossier || !this.apercu) return;
    const banqueId = this.apercu.banqueId;
    this.envoiEnCours = true;
    this.service.envoyerCourrier(this.dossier.id, banqueId, this.destinataires, this.copies).subscribe({
      next: envoi => {
        this.envoiEnCours = false;
        this.courrierOuvert = false;
        this.ecrireMemo(banqueId);
        if (this.dossier) this.dossier = { ...this.dossier, envois: [envoi, ...this.dossier.envois] };
        this.messages.add({ severity: 'success', summary: 'Courrier envoyé', detail: `Envoyé à ${envoi.destinataires}.` });
      },
      error: () => { this.envoiEnCours = false; },
    });
  }

  private fichierChoisi(event: Event): File | null {
    const champ = event.target as HTMLInputElement;
    const fichier = champ.files?.[0] ?? null;
    champ.value = '';
    return fichier;
  }

  private lireMemo(banqueId: number): { destinataires: string; copies: string } {
    try {
      const brut = localStorage.getItem(`gbanque.courrier-banque.${banqueId}`);
      if (brut) return { destinataires: '', copies: '', ...JSON.parse(brut) };
    } catch { /* stockage indisponible : saisie manuelle */ }
    return { destinataires: '', copies: '' };
  }

  private ecrireMemo(banqueId: number): void {
    try { localStorage.setItem(`gbanque.courrier-banque.${banqueId}`, JSON.stringify({ destinataires: this.destinataires, copies: this.copies })); } catch { /* sans incidence */ }
  }
}
