import { CommonModule } from '@angular/common';
import { Component, inject, OnInit } from '@angular/core';
import { AbstractControl, FormBuilder, ReactiveFormsModule, ValidationErrors, Validators } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { ButtonModule } from 'primeng/button';
import { InputTextModule } from 'primeng/inputtext';
import {
  DateSouhaiteeProposee,
  DemandeCautionCreateDto,
  ModeDepot,
  OPTIONS_MODE_DEPOT,
} from '../../dtos/demande-caution-create.dto';
import { DemandeCautionService } from '../../services/demande-caution.service';
import { DossierSignatureService } from '../../services/dossier-signature.service';
import { SelectMarcheComponent } from '../../../Marches/components/select-marche/select-marche.component';
import { MarcheResponseDTO } from '../../../Marches/dtos/marche-response.dto';

/** Même règle que le serveur : la date souhaitée de réception ne peut pas être passée. */
function datePasseeInterdite(control: AbstractControl): ValidationErrors | null {
  const aujourdhui = new Date().toLocaleDateString('en-CA');
  return control.value && control.value < aujourdhui ? { passee: true } : null;
}

/** Même règle que le serveur : la caution doit arriver avant l'ouverture (le jour même est refusé). */
function avantOuverture(control: AbstractControl): ValidationErrors | null {
  const ouverture = control.parent?.get('dateOuverture')?.value as string | null | undefined;
  return control.value && ouverture && control.value >= ouverture ? { apresOuverture: true } : null;
}

@Component({
  selector: 'app-demande-caution-form',
  standalone: true,
  imports: [CommonModule, ReactiveFormsModule, RouterLink, ButtonModule, InputTextModule, SelectMarcheComponent],
  templateUrl: './demande-caution-form.component.html',
  styleUrl: './demande-caution-form.component.scss',
})
export class DemandeCautionFormComponent implements OnInit {
  private readonly fb = inject(FormBuilder);
  private readonly service = inject(DemandeCautionService);
  private readonly dossiers = inject(DossierSignatureService);
  private readonly router = inject(Router);
  private readonly route = inject(ActivatedRoute);

  readonly typeCautionOptions = [
    { label: 'Caution provisoire', value: 'PROVISOIRE' },
    { label: 'Caution définitive', value: 'DEFINITIVE' },
    { label: 'Caution de restitution d’avance', value: 'AVANCE' },
    { label: 'Retenue de garantie', value: 'RETENUE_GARANTIE' },
  ];

  readonly form = this.fb.nonNullable.group({
    referenceContexte: ['', [Validators.required, Validators.maxLength(100)]],
    nomMarche: ['', [Validators.required, Validators.maxLength(255)]],
    montantMarche: [null as number | null, [Validators.required, Validators.min(0.01)]],
    typeCaution: ['PROVISOIRE' as DemandeCautionCreateDto['typeCaution'], Validators.required],
    montantCaution: [null as number | null, [Validators.required, Validators.min(0.01)]],
    maitreOuvrage: ['', [Validators.required, Validators.maxLength(255)]],
    dateSouhaitee: ['', [Validators.required, datePasseeInterdite, avantOuverture]],
    villeExecution: ['', [Validators.required, Validators.maxLength(100)]],
    dateOuverture: [null as string | null, Validators.required],
    marcheId: [null as number | null],
    modeleCaution: ['STANDARD' as 'STANDARD' | 'SPECIFIQUE', Validators.required],
    /** Aucune valeur par défaut : le mode de dépôt est un choix voulu pour chaque demande. */
    modeDepot: [null as ModeDepot | null, Validators.required],
  });

  readonly modesDepot = OPTIONS_MODE_DEPOT;

  loading = false;
  etape = 1;
  exempleModele: File | null = null;
  /** Identifiant de la demande modifiée ; null en création. */
  demandeId: number | null = null;
  /** Exemple déjà enregistré (modification d'une demande à modèle spécifique). */
  exempleExistant: string | null = null;

  get enEdition(): boolean { return this.demandeId !== null; }

  /** Règle métier : la caution provisoire accompagne un appel d'offres, les autres natures un marché acquis. */
  get contexte(): 'APPEL_OFFRES' | 'MARCHE_ACQUIS' {
    return this.form.controls.typeCaution.value === 'PROVISOIRE' ? 'APPEL_OFFRES' : 'MARCHE_ACQUIS';
  }

  /** Vocabulaire adapté : un appel d'offres n'est pas un marché (objet, budget), un marché acquis l'est. */
  get libelles(): { reference: string; nom: string; montant: string } {
    return this.contexte === 'APPEL_OFFRES'
      ? { reference: 'N° de l’appel d’offres', nom: 'Objet de l’appel d’offres', montant: 'Budget (MAD)' }
      : { reference: 'Numéro du marché', nom: 'Nom du marché', montant: 'Montant du marché (MAD)' };
  }

  choisirExemple(event: Event): void {
    this.exempleModele = (event.target as HTMLInputElement).files?.[0] ?? null;
  }

  continuer(): void {
    const c = this.form.controls;
    const controles = this.contexte === 'MARCHE_ACQUIS'
      ? [c.typeCaution, c.marcheId, c.villeExecution]
      : [c.typeCaution, c.referenceContexte, c.dateOuverture, c.nomMarche, c.montantMarche, c.villeExecution, c.maitreOuvrage];
    controles.forEach(controle => controle.markAsTouched());
    if (controles.every(controle => controle.valid)) this.etape = 2;
  }

  ngOnInit(): void {
    const id = this.route.snapshot.paramMap.get('id');
    if (id) {
      this.demandeId = Number(id);
      this.chargerDemande(this.demandeId);
    }
  }

  private chargerDemande(id: number): void {
    this.service.consulter(id).subscribe({
      next: demande => {
        this.form.patchValue({
          referenceContexte: demande.referenceContexte,
          nomMarche: demande.nomMarche,
          montantMarche: demande.montantMarche,
          typeCaution: demande.typeCaution,
          montantCaution: demande.montantCaution,
          maitreOuvrage: demande.maitreOuvrage,
          dateSouhaitee: demande.dateSouhaitee,
          villeExecution: demande.villeExecution,
          dateOuverture: demande.dateOuverture,
          marcheId: demande.marcheId,
          modeleCaution: demande.modeleCaution,
          modeDepot: demande.modeDepot,
        });
        this.exempleExistant = demande.exempleNomFichier;
        this.appliquerContexte();
      },
      error: () => this.router.navigate(['/portail/demandes-caution']),
    });
  }

  /** Changer de type change de contexte : on repart d'une saisie vierge du marché. */
  typeCautionChange(): void {
    this.form.controls.marcheId.setValue(null);
    this.appliquerContexte();
    if (this.contexte === 'APPEL_OFFRES') {
      this.form.patchValue({ referenceContexte: '', nomMarche: '', montantMarche: null, maitreOuvrage: '' });
    }
  }

  /** La date d'ouverture n'existe que pour un appel d'offres : obligatoire dans ce cas, absente sinon. */
  private appliquerContexte(): void {
    const ouverture = this.form.controls.dateOuverture;
    if (this.contexte === 'APPEL_OFFRES') {
      ouverture.addValidators(Validators.required);
    } else {
      ouverture.clearValidators();
      ouverture.setValue(null);
    }
    ouverture.updateValueAndValidity();
  }

  /** Dernière date proposée par le serveur (délai en vigueur, urgence) ; null tant qu'aucune ouverture n'est saisie. */
  proposition: DateSouhaiteeProposee | null = null;

  /**
   * La date souhaitée est proposée par le serveur (ouverture moins le délai en jours ouvrés des paramètres des cautions),
   * tant que l'utilisateur ne l'a pas saisie lui-même. Elle reste modifiable.
   */
  dateOuvertureChange(): void {
    const souhaitee = this.form.controls.dateSouhaitee;
    const ouverture = this.form.controls.dateOuverture.value;
    souhaitee.updateValueAndValidity();
    if (!ouverture) this.proposition = null;
    if (!ouverture || this.enEdition || souhaitee.dirty) return;
    this.service.proposerDateSouhaitee(ouverture).subscribe(proposition => {
      if (souhaitee.dirty || this.form.controls.dateOuverture.value !== ouverture) return;
      this.proposition = proposition;
      souhaitee.setValue(proposition.dateSouhaitee);
    });
  }

  marcheChange(marche: MarcheResponseDTO | null): void {
    this.form.controls.marcheId.setValue(marche?.id ?? null);
    this.form.controls.marcheId.markAsDirty();
    if (!marche) return;
    this.form.patchValue({
      referenceContexte: marche.numero,
      nomMarche: marche.nom,
      montantMarche: marche.montant,
      maitreOuvrage: marche.maitreDouvrage,
    });
  }

  deposer(): void {
    if (this.form.invalid || this.loading) {
      this.form.markAllAsTouched();
      return;
    }

    const value = this.form.getRawValue();
    if (value.modeleCaution === 'SPECIFIQUE' && !this.exempleModele && !this.exempleExistant) {
      this.form.controls.modeleCaution.markAsTouched();
      return;
    }
    const dto: DemandeCautionCreateDto = {
      ...value,
      montantMarche: Number(value.montantMarche),
      montantCaution: Number(value.montantCaution),
      marcheId: value.marcheId,
      modeleCaution: value.modeleCaution,
      modeDepot: value.modeDepot as ModeDepot,
    };

    this.loading = true;
    const exemple = value.modeleCaution === 'SPECIFIQUE' ? this.exempleModele : null;
    const enregistrement$ = this.demandeId !== null
      ? this.service.modifier(this.demandeId, dto, exemple)
      : this.service.creer(dto, exemple);
    enregistrement$.subscribe({
      next: demande => {
        this.loading = false;
        if (this.enEdition) {
          this.router.navigate(['/portail/demandes-caution']);
          return;
        }
        this.dossiers.ouvrirEtTelecharger([demande.id]).subscribe(dossier => this.router.navigate(['/portail/demandes-caution/dossier', dossier.id]));
      },
      error: () => {
        this.loading = false;
        this.form.markAllAsTouched();
      },
    });
  }
}
