import { NgClass } from '@angular/common';
import { Component, inject, OnInit } from '@angular/core';
import { Location } from '@angular/common';
import { AbstractControl, FormBuilder, ReactiveFormsModule, ValidationErrors, Validators } from '@angular/forms';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { ConfirmationService, MenuItem, MessageService, PrimeTemplate } from 'primeng/api';
import { BreadcrumbModule } from 'primeng/breadcrumb';
import { ButtonModule } from 'primeng/button';
import { CalendarModule } from 'primeng/calendar';
import { ConfirmDialogModule } from 'primeng/confirmdialog';
import { DropdownModule } from 'primeng/dropdown';
import { InputNumberModule } from 'primeng/inputnumber';
import { RippleModule } from 'primeng/ripple';
import { ToastModule } from 'primeng/toast';

import { BanqueResponse } from '../../../comptes-bancaire/dtos/BanqueResponse';
import { BanqueService } from '../../../comptes-bancaire/services/BanqueService';
import { parseLocalDate, toLocalDateString } from '../../../global/types/date.utils';
import { CreditSpotRequestDto, CreditSpotResponseDto } from '../../dtos/credit-spot.dtos';
import { CreditSpotService } from '../../service/credit-spot.service';

/** La date de fin ne précède pas la date de début (même règle que le serveur). */
export function periodeValide(group: AbstractControl): ValidationErrors | null {
  const debut: Date | null = group.get('dateDebut')?.value;
  const fin: Date | null = group.get('dateFin')?.value;
  return debut && fin && fin < debut ? { finAvantDebut: true } : null;
}

@Component({
  selector: 'app-credit-spot-form',
  standalone: true,
  imports: [
    ReactiveFormsModule, DropdownModule, InputNumberModule, ButtonModule, RippleModule, ToastModule,
    ConfirmDialogModule, CalendarModule, BreadcrumbModule, RouterLink, PrimeTemplate, NgClass,
  ],
  templateUrl: './credit-spot-form.component.html',
  providers: [MessageService, ConfirmationService],
})
export class CreditSpotFormComponent implements OnInit {
  private readonly fb = inject(FormBuilder);
  private readonly route = inject(ActivatedRoute);
  private readonly location = inject(Location);
  private readonly service = inject(CreditSpotService);
  private readonly banqueService = inject(BanqueService);
  private readonly messageService = inject(MessageService);
  private readonly confirmationService = inject(ConfirmationService);

  form = this.fb.group({
    banqueId: [null as number | null, Validators.required],
    plafond: [null as number | null, [Validators.required, Validators.min(0.01)]],
    tauxAnnuel: [null as number | null, [Validators.required, Validators.min(0), Validators.max(100)]],
    dateDebut: [null as Date | null, Validators.required],
    dateFin: [null as Date | null, Validators.required],
  }, { validators: periodeValide });

  isEditMode = false;
  creditId: number | null = null;
  loading = false;
  banquesOptions: BanqueResponse[] = [];

  items: MenuItem[] = [
    { icon: 'pi pi-home', route: '/portail/accueil', label: 'Accueil' },
    { icon: 'pi pi-money-bill', route: '/portail/credits-spot', label: 'Crédit spot' },
  ];

  get f() {
    return this.form.controls;
  }

  /** Date de début saisie : la date de fin s'ouvre sur ce mois et ne peut pas la précéder. */
  get debut(): Date {
    // PrimeNG 17 type minDate/defaultDate en `Date` mais accepte l'absence de valeur (aucune borne).
    return this.f.dateDebut.value as Date;
  }

  ngOnInit(): void {
    const id = this.route.snapshot.paramMap.get('id');
    if (id) {
      this.isEditMode = true;
      this.creditId = Number(id);
      this.charger(this.creditId);
    }
  }

  private charger(id: number): void {
    this.loading = true;
    this.service.getById(id).subscribe({
      next: (credit: CreditSpotResponseDto) => {
        this.banquesOptions = [{ id: credit.banqueId, nom: credit.banqueNom } as BanqueResponse];
        this.form.patchValue({
          banqueId: credit.banqueId,
          plafond: credit.plafond,
          tauxAnnuel: credit.tauxAnnuel,
          dateDebut: parseLocalDate(credit.dateDebut),
          dateFin: parseLocalDate(credit.dateFin),
        });
        this.loading = false;
      },
      error: () => {
        this.loading = false;
        this.location.back();
      },
    });
  }

  loadBanques(event: any): void {
    const size = event.rows ?? 10;
    const page = Math.floor((event.first ?? 0) / size);
    this.banqueService.getAllBanques({}, page, size, 'nom,asc').subscribe(res => {
      const choisie = this.banquesOptions.find(b => b.id === this.form.value.banqueId);
      this.banquesOptions = choisie && !res.content.some(b => b.id === choisie.id) ? [choisie, ...res.content] : res.content;
    });
  }

  onSubmit(): void {
    this.form.markAllAsTouched();
    if (this.form.invalid) {
      this.messageService.add({ severity: 'error', summary: 'Validation', detail: 'Veuillez corriger les erreurs.', life: 3000 });
      return;
    }
    this.confirmationService.confirm({
      message: this.isEditMode ? 'Enregistrer les modifications de ce crédit ?' : 'Créer ce crédit spot ?',
      header: 'Confirmation',
      icon: 'pi pi-exclamation-triangle',
      accept: () => this.enregistrer(),
    });
  }

  private enregistrer(): void {
    const v = this.form.getRawValue();
    const demande: CreditSpotRequestDto = {
      banqueId: v.banqueId!,
      plafond: v.plafond!,
      tauxAnnuel: v.tauxAnnuel!,
      dateDebut: toLocalDateString(v.dateDebut)!,
      dateFin: toLocalDateString(v.dateFin)!,
    };
    this.loading = true;
    const appel = this.isEditMode && this.creditId
      ? this.service.modifier(this.creditId, demande)
      : this.service.creer(demande);
    appel.subscribe({
      next: () => {
        this.messageService.add({ severity: 'success', summary: 'Succès', detail: this.isEditMode ? 'Crédit modifié.' : 'Crédit créé.', life: 3000 });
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
