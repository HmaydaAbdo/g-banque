import { DecimalPipe, Location, NgClass } from '@angular/common';
import { Component, inject, OnDestroy, OnInit } from '@angular/core';
import { AbstractControl, FormBuilder, ReactiveFormsModule, ValidationErrors, Validators } from '@angular/forms';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { ConfirmationService, MenuItem, MessageService, PrimeTemplate } from 'primeng/api';
import { BreadcrumbModule } from 'primeng/breadcrumb';
import { ButtonModule } from 'primeng/button';
import { CalendarModule } from 'primeng/calendar';
import { ConfirmDialogModule } from 'primeng/confirmdialog';
import { DropdownModule } from 'primeng/dropdown';
import { InputNumberModule } from 'primeng/inputnumber';
import { InputTextModule } from 'primeng/inputtext';
import { RippleModule } from 'primeng/ripple';
import { ToastModule } from 'primeng/toast';

import { parseLocalDate, toLocalDateString } from '../../../global/types/date.utils';
import { CreditSpotResponseDto } from '../../dtos/credit-spot.dtos';
import { DeblocageCreditSpotRequestDto, DeblocageCreditSpotResponseDto } from '../../dtos/deblocage-credit-spot.dtos';
import { CreditSpotService } from '../../service/credit-spot.service';
import { DeblocageCreditSpotService } from '../../service/deblocage-credit-spot.service';

/** L'échéance suit l'émission (même règle que le serveur). */
export function echeanceApresEmission(group: AbstractControl): ValidationErrors | null {
  const emission: Date | null = group.get('dateEmission')?.value;
  const echeance: Date | null = group.get('dateEcheance')?.value;
  return emission && echeance && echeance <= emission ? { echeanceAvantEmission: true } : null;
}

/** Un crédit proposé dans la liste de choix : la banque, le plafond et la période suffisent à le reconnaître. */
export interface CreditOption {
  id: number;
  label: string;
  credit: CreditSpotResponseDto;
}

const TAILLE_PAGE = 20;
const SEUIL_DEFILEMENT_PX = 48;

@Component({
  selector: 'app-deblocage-form',
  standalone: true,
  imports: [
    ReactiveFormsModule, DropdownModule, InputNumberModule, InputTextModule, ButtonModule, RippleModule, ToastModule,
    ConfirmDialogModule, CalendarModule, BreadcrumbModule, RouterLink, PrimeTemplate, NgClass, DecimalPipe,
  ],
  templateUrl: './deblocage-form.component.html',
  providers: [MessageService, ConfirmationService],
})
export class DeblocageFormComponent implements OnInit, OnDestroy {
  private readonly fb = inject(FormBuilder);
  private readonly route = inject(ActivatedRoute);
  private readonly location = inject(Location);
  private readonly service = inject(DeblocageCreditSpotService);
  private readonly creditService = inject(CreditSpotService);
  private readonly messageService = inject(MessageService);
  private readonly confirmationService = inject(ConfirmationService);

  form = this.fb.group({
    creditSpotId: [null as number | null, Validators.required],
    libelle: ['', [Validators.required, Validators.maxLength(255)]],
    observation: ['', [Validators.required, Validators.maxLength(255)]],
    montant: [null as number | null, [Validators.required, Validators.min(0.01)]],
    dateEmission: [null as Date | null, Validators.required],
    dateEcheance: [null as Date | null, Validators.required],
  }, { validators: echeanceApresEmission });

  isEditMode = false;
  deblocageId: number | null = null;
  loading = false;

  /** Crédits actifs proposés, chargés page par page au défilement de la liste. */
  creditOptions: CreditOption[] = [];
  creditsLoading = false;
  private pageSuivante = 0;
  private creditsRestants = true;
  private panneau: HTMLElement | null = null;

  items: MenuItem[] = [
    { icon: 'pi pi-home', route: '/portail/accueil', label: 'Accueil' },
    { icon: 'pi pi-money-bill', route: '/portail/credits-spot', label: 'Crédit spot' },
    { icon: 'pi pi-list', route: '/portail/credits-spot/deblocages', label: 'Déblocages' },
  ];

  get f() {
    return this.form.controls;
  }

  /** Crédit choisi : il borne la date d'émission (sa période) et fixe le plafond rappelé sous le montant. */
  get creditChoisi(): CreditSpotResponseDto | null {
    return this.creditOptions.find(o => o.id === this.f.creditSpotId.value)?.credit ?? null;
  }

  // PrimeNG 17 type minDate/maxDate en `Date` mais accepte l'absence de valeur (aucune borne).
  get emissionMin(): Date {
    const c = this.creditChoisi;
    return (c ? parseLocalDate(c.dateDebut) : null) as Date;
  }

  get emissionMax(): Date {
    const c = this.creditChoisi;
    return (c ? parseLocalDate(c.dateFin) : null) as Date;
  }

  /** Le lendemain de l'émission : l'échéance ne peut pas la précéder ni l'égaler. */
  get echeanceMin(): Date {
    const emission: Date | null = this.f.dateEmission.value;
    return (emission ? new Date(emission.getFullYear(), emission.getMonth(), emission.getDate() + 1) : null) as Date;
  }

  ngOnInit(): void {
    this.chargerCredits();
    const id = this.route.snapshot.paramMap.get('id');
    if (id) {
      this.isEditMode = true;
      this.deblocageId = Number(id);
      this.charger(this.deblocageId);
    }
  }

  ngOnDestroy(): void {
    this.panneau?.removeEventListener('scroll', this.surDefilement);
  }

  private charger(id: number): void {
    this.loading = true;
    this.service.getById(id).subscribe({
      next: (d: DeblocageCreditSpotResponseDto) => {
        // Le crédit du déblocage figure toujours dans la liste, même s'il n'est pas dans la première page.
        this.ajouterOptions([{
          id: d.creditSpotId, banqueId: d.banqueId, banqueNom: d.banqueNom, plafond: d.creditPlafond, tauxAnnuel: 0,
          dateDebut: d.creditDateDebut, dateFin: d.creditDateFin, statut: 'ACTIF',
        }], true);
        this.form.patchValue({
          creditSpotId: d.creditSpotId,
          libelle: d.libelle,
          observation: d.observation,
          montant: d.montant,
          dateEmission: parseLocalDate(d.dateEmission),
          dateEcheance: parseLocalDate(d.dateEcheance),
        });
        this.loading = false;
      },
      error: () => {
        this.loading = false;
        this.location.back();
      },
    });
  }

  /** Charge la page suivante des crédits actifs (appelée à l'ouverture puis au défilement de la liste). */
  chargerCredits(): void {
    if (this.creditsLoading || !this.creditsRestants) return;
    this.creditsLoading = true;
    this.creditService.rechercher({ statut: 'ACTIF' }, this.pageSuivante, TAILLE_PAGE, 'id,desc').subscribe({
      next: res => {
        this.ajouterOptions(res.content, false);
        this.pageSuivante++;
        this.creditsRestants = this.pageSuivante < res.page.totalPages;
        this.creditsLoading = false;
      },
      error: () => { this.creditsLoading = false; },
    });
  }

  private ajouterOptions(credits: CreditSpotResponseDto[], enTete: boolean): void {
    const nouvelles = credits
      .filter(c => !this.creditOptions.some(o => o.id === c.id))
      .map(c => ({ id: c.id, label: this.libelleCredit(c), credit: c }));
    this.creditOptions = enTete ? [...nouvelles, ...this.creditOptions] : [...this.creditOptions, ...nouvelles];
  }

  libelleCredit(c: CreditSpotResponseDto): string {
    const montant = new Intl.NumberFormat('fr-FR', { minimumFractionDigits: 2, maximumFractionDigits: 2 }).format(c.plafond);
    return `${c.banqueNom} — ${montant} DH — ${this.dateCourte(c.dateDebut)} → ${this.dateCourte(c.dateFin)}`;
  }

  private dateCourte(iso: string): string {
    const [annee, mois, jour] = iso.split('-');
    return `${jour}/${mois}/${annee}`;
  }

  /** À l'ouverture de la liste, on écoute son défilement pour charger la suite quand on approche du bas. */
  surOuvertureListe(): void {
    setTimeout(() => {
      this.panneau?.removeEventListener('scroll', this.surDefilement);
      this.panneau = document.querySelector<HTMLElement>('.p-dropdown-panel .p-dropdown-items-wrapper');
      this.panneau?.addEventListener('scroll', this.surDefilement);
    });
  }

  private readonly surDefilement = (): void => {
    const p = this.panneau;
    if (p && p.scrollTop + p.clientHeight >= p.scrollHeight - SEUIL_DEFILEMENT_PX) {
      this.chargerCredits();
    }
  };

  /** Le crédit change : la date d'émission déjà saisie est écartée si elle sort de la période du nouveau crédit. */
  surChangementCredit(): void {
    const emission: Date | null = this.f.dateEmission.value;
    const credit = this.creditChoisi;
    if (emission && credit && (emission < parseLocalDate(credit.dateDebut)! || emission > parseLocalDate(credit.dateFin)!)) {
      this.f.dateEmission.reset();
    }
  }

  onSubmit(): void {
    this.form.markAllAsTouched();
    if (this.form.invalid) {
      this.messageService.add({ severity: 'error', summary: 'Validation', detail: 'Veuillez corriger les erreurs.', life: 3000 });
      return;
    }
    this.confirmationService.confirm({
      message: this.isEditMode ? 'Enregistrer les modifications de ce déblocage ?' : 'Créer ce déblocage de crédit spot ?',
      header: 'Confirmation',
      icon: 'pi pi-exclamation-triangle',
      accept: () => this.enregistrer(),
    });
  }

  private enregistrer(): void {
    const v = this.form.getRawValue();
    const demande: DeblocageCreditSpotRequestDto = {
      creditSpotId: v.creditSpotId!,
      libelle: v.libelle!.trim(),
      observation: v.observation!.trim(),
      montant: v.montant!,
      dateEmission: toLocalDateString(v.dateEmission)!,
      dateEcheance: toLocalDateString(v.dateEcheance)!,
    };
    this.loading = true;
    const appel = this.isEditMode && this.deblocageId
      ? this.service.modifier(this.deblocageId, demande)
      : this.service.creer(demande);
    appel.subscribe({
      next: () => {
        this.messageService.add({ severity: 'success', summary: 'Succès', detail: this.isEditMode ? 'Déblocage modifié.' : 'Déblocage créé.', life: 3000 });
        this.loading = false;
        this.location.back();
      },
      error: () => { this.loading = false; },
    });
  }

  onCancel(): void {
    this.location.back();
  }
}
