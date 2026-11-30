import { Component, inject, OnInit } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { MessageService } from 'primeng/api';
import { ButtonModule } from 'primeng/button';
import { forkJoin, of } from 'rxjs';
import { BanqueResponse } from '../../../comptes-bancaire/dtos/BanqueResponse';
import { BanqueService } from '../../../comptes-bancaire/services/BanqueService';
import { ModeleStandardCautionDto } from '../../dtos/modele-standard-caution.dto';
import { ModeleStandardCautionService } from '../../services/modele-standard-caution.service';

/**
 * Ajout ou modification d'un modèle standard de caution.
 * Création : banque et fichier obligatoires. Modification : banque obligatoire, fichier facultatif (remplacement).
 * Une banque ne porte qu'un seul modèle : les banques déjà dotées d'un autre modèle ne sont pas proposées.
 */
@Component({
  selector: 'app-modele-standard-form',
  standalone: true,
  imports: [ReactiveFormsModule, RouterLink, ButtonModule],
  template: `
    <main class="page">
      <header>
        <a routerLink="/portail/cautions/parametres" [queryParams]="{ onglet: 'modeles' }" class="breadcrumb">Paramètres › Modèles standards</a>
        <h1>{{ modeleId ? 'Modifier le modèle standard' : 'Ajouter un modèle standard' }}</h1>
        <p>Associez à une banque le modèle de caution qu'elle fournit.</p>
      </header>
      <form [formGroup]="form" (ngSubmit)="enregistrer()" novalidate>
        <label>
          <span>Banque <b aria-hidden="true">*</b></span>
          <select formControlName="banqueId" required>
            <option [ngValue]="null">Choisir une banque</option>
            @for (banque of banquesDisponibles; track banque.id) {
              <option [ngValue]="banque.id">{{ banque.nom }}</option>
            }
          </select>
          @if (form.controls.banqueId.touched && form.controls.banqueId.invalid) {
            <small class="erreur">Choisissez une banque.</small>
          }
          @if (!modeleId && chargee && !banquesDisponibles.length) {
            <small>Toutes les banques ont déjà un modèle standard : modifiez le modèle existant.</small>
          }
        </label>
        <label>
          <span>Fichier du modèle @if (!modeleId) {<b aria-hidden="true">*</b>}</span>
          <input type="file" (change)="choisirFichier($event)" [required]="!modeleId" />
          @if (fichier) {
            <small>Fichier sélectionné : {{ fichier.name }}</small>
          } @else if (fichierActuel) {
            <small>Fichier actuel : {{ fichierActuel }} — choisissez un fichier pour le remplacer.</small>
          }
          @if (soumis && !modeleId && !fichier) {
            <small class="erreur">Le fichier du modèle est obligatoire.</small>
          }
        </label>
        <footer>
          <button pButton type="button" label="Annuler" severity="secondary" routerLink="/portail/cautions/parametres" [queryParams]="{ onglet: 'modeles' }"></button>
          <button pButton type="submit" [label]="modeleId ? 'Enregistrer les modifications' : 'Enregistrer le modèle'"
                  icon="pi pi-check" [loading]="loading" [disabled]="loading"></button>
        </footer>
      </form>
    </main>
  `,
  styles: [`
    :host{display:block;height:100%;overflow:auto}
    .page{max-width:720px;margin:auto;padding:var(--space-6,1.5rem);display:grid;gap:1.25rem;color:var(--text-color)}
    .breadcrumb{color:var(--primary-color);text-decoration:none;font-size:.85rem}
    h1{margin:.4rem 0;font-size:1.6rem}header p{color:var(--text-color-secondary);margin:0}
    form{display:grid;gap:1.25rem;padding:1.25rem;background:var(--surface-card);border:1px solid var(--surface-border);border-radius:var(--border-radius)}
    label{display:grid;gap:.4rem;font-weight:600}
    label small{font-weight:400;color:var(--text-color-secondary)}
    label small.erreur{color:var(--red-600)}
    select,input[type=file]{min-height:42px;padding:.5rem;border:1px solid var(--surface-border);border-radius:6px;background:var(--surface-card);color:var(--text-color)}
    footer{display:flex;justify-content:flex-end;gap:.75rem}
    @media(max-width:700px){.page{padding:1rem}footer{flex-direction:column-reverse}}
  `],
})
export class ModeleStandardFormComponent implements OnInit {
  private readonly fb = inject(FormBuilder);
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);
  private readonly banqueService = inject(BanqueService);
  private readonly modeleService = inject(ModeleStandardCautionService);
  private readonly messageService = inject(MessageService);

  readonly form = this.fb.group({ banqueId: [null as number | null, Validators.required] });
  modeleId: number | null = null;
  fichierActuel: string | null = null;
  fichier: File | null = null;
  banquesDisponibles: BanqueResponse[] = [];
  chargee = false;
  loading = false;
  soumis = false;

  ngOnInit(): void {
    const id = this.route.snapshot.paramMap.get('id');
    this.modeleId = id ? Number(id) : null;
    forkJoin({
      banques: this.banqueService.getAllBanques({}, 0, 1000, 'nom,asc'),
      modeles: this.modeleService.lister(),
      modele: this.modeleId ? this.modeleService.consulter(this.modeleId) : of(null as ModeleStandardCautionDto | null),
    }).subscribe({
      next: ({ banques, modeles, modele }) => {
        const prises = new Set(modeles.filter(m => m.id !== this.modeleId).map(m => m.banqueId));
        this.banquesDisponibles = banques.content.filter(banque => !prises.has(banque.id));
        if (modele) {
          this.form.patchValue({ banqueId: modele.banqueId });
          this.fichierActuel = modele.nomFichier;
        }
        this.chargee = true;
      },
      error: () => this.retourListe(),
    });
  }

  choisirFichier(event: Event): void {
    this.fichier = (event.target as HTMLInputElement).files?.[0] ?? null;
  }

  enregistrer(): void {
    this.soumis = true;
    this.form.markAllAsTouched();
    const banqueId = this.form.controls.banqueId.value;
    if (!banqueId || (!this.modeleId && !this.fichier) || this.loading) return;
    this.loading = true;
    const enregistrement$ = this.modeleId
      ? this.modeleService.modifier(this.modeleId, banqueId, this.fichier)
      : this.modeleService.enregistrer(banqueId, this.fichier!);
    enregistrement$.subscribe({
      next: () => {
        this.loading = false;
        this.messageService.add({ severity: 'success', summary: 'Enregistré', detail: 'Le modèle standard est enregistré.' });
        this.retourListe();
      },
      error: () => { this.loading = false; },
    });
  }

  private retourListe(): void {
    this.router.navigate(['/portail/cautions/parametres'], { queryParams: { onglet: 'modeles' } });
  }
}
