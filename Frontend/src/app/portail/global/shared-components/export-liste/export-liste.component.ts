import { ChangeDetectorRef, Component, DestroyRef, Input, OnChanges, ViewChild, inject } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormArray, FormControl, ReactiveFormsModule } from '@angular/forms';
import { HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';
import { ButtonModule } from 'primeng/button';
import { CheckboxModule } from 'primeng/checkbox';
import { OverlayPanel, OverlayPanelModule } from 'primeng/overlaypanel';
import { SelectButtonModule } from 'primeng/selectbutton';
import { TooltipModule } from 'primeng/tooltip';

/** Une colonne proposée à l'export : clé envoyée au backend (paramètre `colonnes`) et libellé affiché. */
export interface ColonneExportable {
  cle: string;
  libelle: string;
}

export type FormatExport = 'pdf' | 'excel';

/** Fonction d'export fournie par la page : elle appelle son service avec ses filtres actifs. */
export type ExporterListe = (format: FormatExport, colonnes: string[]) => Observable<Blob>;

/** Ajoute les colonnes choisies aux paramètres d'une requête d'export (`colonnes` répété). */
export function avecColonnes(params: HttpParams, colonnes: string[]): HttpParams {
  return colonnes.reduce((p, cle) => p.append('colonnes', cle), params);
}

/**
 * Bouton « Exporter » d'une page de liste : un panneau ancré au bouton pour choisir le format (PDF ou
 * Excel) et les colonnes (toutes cochées à chaque ouverture), puis le téléchargement du fichier.
 * L'export porte sur toutes les lignes correspondant aux filtres actifs : c'est la fonction
 * `exporter` de la page qui les transmet au backend.
 */
@Component({
  selector: 'app-export-liste',
  standalone: true,
  imports: [ReactiveFormsModule, ButtonModule, CheckboxModule, OverlayPanelModule, SelectButtonModule, TooltipModule],
  template: `
    <button pButton type="button" label="Exporter" icon="pi pi-download"
            class="p-button-outlined p-button-secondary p-button-sm"
            aria-haspopup="dialog"
            [pTooltip]="infoBulle" tooltipPosition="bottom"
            [loading]="exportEnCours"
            (click)="ouvrir($event)"></button>

    <p-overlayPanel #panneau styleClass="export-liste-panneau" ariaCloseLabel="Fermer">
      <div class="flex flex-column gap-3">
        <div class="flex flex-column gap-2">
          <span id="export-format" class="export-liste-titre">Format</span>
          <p-selectButton [options]="formats" [formControl]="format" optionLabel="label" optionValue="value"
                          ariaLabelledBy="export-format" [allowEmpty]="false" styleClass="export-liste-formats">
            <ng-template let-item pTemplate>
              <i [class]="item.icon" aria-hidden="true"></i><span class="ml-2">{{ item.label }}</span>
            </ng-template>
          </p-selectButton>
        </div>

        <div class="flex flex-column gap-2">
          <div class="flex justify-content-between align-items-center">
            <span class="export-liste-titre">Colonnes ({{ nombreCochees }}/{{ colonnes.length }})</span>
            <button pButton type="button" class="p-button-text p-button-sm export-liste-lien"
                    [label]="toutesCochees ? 'Aucune' : 'Toutes'"
                    (click)="toutCocher(!toutesCochees)"></button>
          </div>
          <div class="export-liste-colonnes">
            @for (col of colonnes; track col.cle; let i = $index) {
              <div class="flex align-items-center gap-2">
                <p-checkbox [binary]="true" [formControl]="cases.at(i)" [inputId]="idCase(col)"></p-checkbox>
                <label [for]="idCase(col)" class="cursor-pointer">{{ col.libelle }}</label>
              </div>
            }
          </div>
          @if (nombreCochees === 0) {
            <small class="export-liste-erreur" role="alert">Cochez au moins une colonne.</small>
          }
        </div>

        <button pButton type="button" class="w-full p-button-sm"
                [label]="format.value === 'pdf' ? 'Exporter en PDF' : 'Exporter en Excel'"
                [icon]="format.value === 'pdf' ? 'pi pi-file-pdf' : 'pi pi-file-excel'"
                [disabled]="nombreCochees === 0"
                (click)="lancer()"></button>
      </div>
    </p-overlayPanel>
  `,
  styles: [`
    :host { display: inline-flex; }
    .export-liste-titre { font-size: var(--text-xs); font-weight: var(--weight-semibold); text-transform: uppercase;
      letter-spacing: var(--tracking-wide); color: var(--color-text-secondary); }
    .export-liste-colonnes { display: flex; flex-direction: column; gap: var(--space-2); max-height: 16rem;
      overflow-y: auto; font-size: var(--text-sm); color: var(--color-text-primary); }
    .export-liste-lien { padding: 0; }
    .export-liste-erreur { color: var(--color-danger); }
    :host ::ng-deep .export-liste-formats { display: flex; }
    :host ::ng-deep .export-liste-formats .p-button { flex: 1; }
  `],
})
export class ExportListeComponent implements OnChanges {
  private readonly destroyRef = inject(DestroyRef);
  private readonly cdr = inject(ChangeDetectorRef);

  /** Catalogue ordonné des colonnes exportables, aligné sur celui du backend. */
  @Input({ required: true }) colonnes: ReadonlyArray<ColonneExportable> = [];
  /** Appel d'export de la page (service + filtres actifs). */
  @Input({ required: true }) exporter!: ExporterListe;
  /** Début du nom du fichier téléchargé, complété par la date du jour et l'extension. */
  @Input({ required: true }) nomFichier = '';
  /** Info-bulle facultative du bouton, quand la page propose un autre export à côté (ex. export global). */
  @Input() infoBulle?: string;

  @ViewChild('panneau') panneau!: OverlayPanel;

  readonly formats = [
    { label: 'PDF', value: 'pdf' as FormatExport, icon: 'pi pi-file-pdf' },
    { label: 'Excel', value: 'excel' as FormatExport, icon: 'pi pi-file-excel' },
  ];
  readonly format = new FormControl<FormatExport>('pdf', { nonNullable: true });
  cases = new FormArray<FormControl<boolean>>([]);
  exportEnCours = false;

  ngOnChanges(): void {
    this.reinitialiser();
  }

  get nombreCochees(): number {
    return this.cases.controls.filter(c => c.value).length;
  }

  get toutesCochees(): boolean {
    return this.nombreCochees === this.colonnes.length;
  }

  idCase(col: ColonneExportable): string {
    return `export-${this.nomFichier}-${col.cle}`;
  }

  /** Ouvre le panneau avec toutes les colonnes cochées (la sélection n'est pas mémorisée). */
  ouvrir(event: Event): void {
    if (!this.panneau.overlayVisible) {
      this.reinitialiser();
    }
    this.panneau.toggle(event);
  }

  toutCocher(valeur: boolean): void {
    this.cases.controls.forEach(c => c.setValue(valeur));
  }

  lancer(): void {
    const choisies = this.colonnes.filter((_, i) => this.cases.at(i).value).map(c => c.cle);
    if (choisies.length === 0) return;

    const format = this.format.value;
    this.panneau.hide();
    this.exportEnCours = true;
    this.exporter(format, choisies)
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: blob => {
          this.telecharger(blob, `${this.nomFichier}_${new Date().toISOString().slice(0, 10)}.${format === 'pdf' ? 'pdf' : 'xlsx'}`);
          this.exportEnCours = false;
          this.cdr.markForCheck();
        },
        // L'erreur est affichée par l'intercepteur global : on arrête seulement le chargement.
        error: () => {
          this.exportEnCours = false;
          this.cdr.markForCheck();
        },
      });
  }

  private reinitialiser(): void {
    this.format.setValue('pdf');
    this.cases = new FormArray(this.colonnes.map(() => new FormControl(true, { nonNullable: true })));
  }

  private telecharger(blob: Blob, nom: string): void {
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = nom;
    a.click();
    URL.revokeObjectURL(url);
  }
}
