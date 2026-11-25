import { Location, NgClass } from '@angular/common';
import { Component, inject, OnDestroy, OnInit } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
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
import { CreditOption, CreditSpotResponseDto } from '../../dtos/credit-spot.dtos';
import { RemboursementCreditSpotRequestDto, RemboursementCreditSpotResponseDto } from '../../dtos/remboursement-credit-spot.dtos';
import { CreditSpotService } from '../../service/credit-spot.service';
import { RemboursementCreditSpotService } from '../../service/remboursement-credit-spot.service';


const TAILLE_PAGE = 20;
const SEUIL_DEFILEMENT_PX = 48;

@Component({
  selector: 'app-remboursement-form',
  standalone: true,
  imports: [
    ReactiveFormsModule, DropdownModule, InputNumberModule, InputTextModule, ButtonModule, RippleModule, ToastModule,
    ConfirmDialogModule, CalendarModule, BreadcrumbModule, RouterLink, PrimeTemplate, NgClass,
  ],
  templateUrl: './remboursement-form.component.html',
  providers: [MessageService, ConfirmationService],
})
export class RemboursementFormComponent implements OnInit, OnDestroy {
  private readonly fb = inject(FormBuilder);
  private readonly route = inject(ActivatedRoute);
  private readonly location = inject(Location);
  private readonly service = inject(RemboursementCreditSpotService);
  private readonly creditService = inject(CreditSpotService);
  private readonly messageService = inject(MessageService);
  private readonly confirmationService = inject(ConfirmationService);

  form = this.fb.group({
    creditSpotId: [null as number | null, Validators.required],
    libelle: ['', [Validators.required, Validators.maxLength(255)]],
    observation: ['', [Validators.required, Validators.maxLength(255)]],
    montant: [null as number | null, [Validators.required, Validators.min(0.01)]],
    dateEmission: [null as Date | null, Validators.required],
  });

  isEditMode = false;
  remboursementId: number | null = null;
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
    { icon: 'pi pi-replay', route: '/portail/credits-spot/remboursements', label: 'Remboursements' },
  ];

  get f() {
    return this.form.controls;
  }


  ngOnInit(): void {
    this.chargerCredits();
    const id = this.route.snapshot.paramMap.get('id');
    if (id) {
      this.isEditMode = true;
      this.remboursementId = Number(id);
      this.charger(this.remboursementId);
    }
  }

  ngOnDestroy(): void {
    this.panneau?.removeEventListener('scroll', this.surDefilement);
  }

  private charger(id: number): void {
    this.loading = true;
    this.service.getById(id).subscribe({
      next: (d: RemboursementCreditSpotResponseDto) => {
        // Le crédit du remboursement figure toujours dans la liste, même s'il n'est pas dans la première page.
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

  onSubmit(): void {
    this.form.markAllAsTouched();
    if (this.form.invalid) {
      this.messageService.add({ severity: 'error', summary: 'Validation', detail: 'Veuillez corriger les erreurs.', life: 3000 });
      return;
    }
    this.confirmationService.confirm({
      message: this.isEditMode ? 'Enregistrer les modifications de ce remboursement ?' : 'Créer ce remboursement de crédit spot ?',
      header: 'Confirmation',
      icon: 'pi pi-exclamation-triangle',
      accept: () => this.enregistrer(),
    });
  }

  private enregistrer(): void {
    const v = this.form.getRawValue();
    const demande: RemboursementCreditSpotRequestDto = {
      creditSpotId: v.creditSpotId!,
      libelle: v.libelle!.trim(),
      observation: v.observation!.trim(),
      montant: v.montant!,
      dateEmission: toLocalDateString(v.dateEmission)!,
    };
    this.loading = true;
    const appel = this.isEditMode && this.remboursementId
      ? this.service.modifier(this.remboursementId, demande)
      : this.service.creer(demande);
    appel.subscribe({
      next: () => {
        this.messageService.add({ severity: 'success', summary: 'Succès', detail: this.isEditMode ? 'Remboursement modifié.' : 'Remboursement créé.', life: 3000 });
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
