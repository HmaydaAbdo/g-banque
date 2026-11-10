import { CommonModule } from '@angular/common';
import { Component, inject, OnInit } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { ButtonModule } from 'primeng/button';
import { BanqueResponse } from '../../../comptes-bancaire/dtos/BanqueResponse';
import { BanqueService } from '../../../comptes-bancaire/services/BanqueService';
import { ModeleStandardCautionDto } from '../../dtos/modele-standard-caution.dto';
import { ModeleStandardCautionService } from '../../services/modele-standard-caution.service';

@Component({
  selector: 'app-modeles-standards-caution',
  standalone: true,
  imports: [CommonModule, ReactiveFormsModule, ButtonModule],
  template: `
    <main class="page">
      <h1>Modèles standards de caution par banque</h1>
      <p>Les membres de Marchés peuvent enregistrer ou remplacer le modèle standard fourni par chaque banque.</p>
      @if (succes) { <p role="status">{{ succes }}</p> }
      <form [formGroup]="form" (ngSubmit)="deposer()">
        <label>Banque
          <select formControlName="banqueId" required>
            <option [ngValue]="null">Choisir une banque</option>
            @for (banque of banques; track banque.id) {
              <option [ngValue]="banque.id">{{ banque.nom }}</option>
            }
          </select>
        </label>
        <label>Fichier du modèle standard
          <input type="file" (change)="choisirFichier($event)" required />
        </label>
      <button pButton type="submit" label="Enregistrer le modèle" icon="pi pi-upload"
                [disabled]="form.invalid || !fichier || loading"></button>
      </form>
      <h2>Modèles enregistrés</h2>
      @if (modeles.length === 0) {
        <p>Aucun modèle standard n’est encore enregistré.</p>
      }
      @for (modele of modeles; track modele.id) {
        <article class="modele-row">
          <span><strong>{{ modele.banqueNom }}</strong> — {{ modele.nomFichier }}</span>
          <button pButton type="button" label="Télécharger" icon="pi pi-download"
                  (click)="telecharger(modele)"></button>
        </article>
      }
    </main>
  `,
  styles: [`
    .page { max-width: 900px; margin: 2rem auto; padding: 1rem; }
    form { display: grid; gap: 1rem; max-width: 540px; padding: 1.25rem; border: 1px solid var(--surface-border); border-radius: 12px; }
    label { display: grid; gap: .4rem; font-weight: 600; }
    select, input[type=file] { min-height: 42px; padding: .5rem; border: 1px solid var(--surface-border); border-radius: 6px; }
    .modele-row { display: flex; justify-content: space-between; align-items: center; gap: 1rem; padding: .85rem 0; border-bottom: 1px solid var(--surface-border); }
  `],
})
export class ModelesStandardsComponent implements OnInit {
  private readonly fb = inject(FormBuilder);
  private readonly banqueService = inject(BanqueService);
  private readonly modeleService = inject(ModeleStandardCautionService);
  readonly form = this.fb.group({ banqueId: [null as number | null, Validators.required] });

  banques: BanqueResponse[] = [];
  modeles: ModeleStandardCautionDto[] = [];
  fichier: File | null = null;
  loading = false;
  succes = '';

  ngOnInit(): void {
    this.banqueService.getAllBanques({}, 0, 100, 'nom,asc').subscribe(page => this.banques = page.content);
    this.charger();
  }

  choisirFichier(event: Event): void {
    this.fichier = (event.target as HTMLInputElement).files?.[0] ?? null;
  }

  deposer(): void {
    const banqueId = this.form.controls.banqueId.value;
    if (!banqueId || !this.fichier || this.loading) return;
    const existing = this.modeles.find(modele => modele.banqueId === banqueId);
    this.loading = true;
    const save = existing
      ? this.modeleService.remplacer(existing.id, this.fichier)
      : this.modeleService.enregistrer(banqueId, this.fichier);
    save.subscribe({
      next: () => {
        this.loading = false;
        this.fichier = null;
        this.form.reset({ banqueId: null });
        this.succes = 'Le modèle standard est enregistré dans G-Banque.';
        this.charger();
      },
      error: () => {
        this.loading = false;
      },
    });
  }

  telecharger(modele: ModeleStandardCautionDto): void {
    this.modeleService.telecharger(modele.id).subscribe(blob => {
      const url = URL.createObjectURL(blob);
      const link = document.createElement('a');
      link.href = url;
      link.download = modele.nomFichier;
      link.click();
      URL.revokeObjectURL(url);
    });
  }

  private charger(): void {
    this.modeleService.lister().subscribe(modeles => this.modeles = modeles);
  }
}
