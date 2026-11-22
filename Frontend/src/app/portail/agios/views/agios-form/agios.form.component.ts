import { Component, inject, OnInit } from '@angular/core';
import { Location, NgClass } from '@angular/common';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { ActivatedRoute, ParamMap } from '@angular/router';
import { InputTextModule } from 'primeng/inputtext';
import { DropdownModule } from 'primeng/dropdown';
import { InputNumberModule } from 'primeng/inputnumber';
import { ButtonModule } from 'primeng/button';
import { RippleModule } from 'primeng/ripple';
import { ToastModule } from 'primeng/toast';
import { ConfirmationService, MenuItem, MessageService } from 'primeng/api';
import { ConfirmDialogModule } from 'primeng/confirmdialog';
import { CalendarModule } from 'primeng/calendar';
import { BreadcrumbModule } from 'primeng/breadcrumb';
import { TooltipModule } from 'primeng/tooltip';
import { InputTextareaModule } from 'primeng/inputtextarea';

import { AgiosService } from '../../service/agios.service';
import { BanqueService } from '../../../comptes-bancaire/services/BanqueService';
import { BanqueResponse } from '../../../comptes-bancaire/dtos/BanqueResponse';
import { AgiosResponseDto } from '../../dtos/AgiosResponseDto';
import { AgiosRequestDto } from '../../dtos/AgiosRequestDto';
import { Status } from '../../../prefinancements/enums/Status';
import { PageResponse } from '../../../global/types/PageResponse';
import { toLocalDateString, parseLocalDate } from '../../../global/types/date.utils';

@Component({
  selector: 'app-agios-form',
  standalone: true,
  imports: [
    NgClass,
    ReactiveFormsModule,
    InputTextModule,
    DropdownModule,
    InputNumberModule,
    ButtonModule,
    RippleModule,
    ToastModule,
    ConfirmDialogModule,
    CalendarModule,
    BreadcrumbModule,
    TooltipModule,
    InputTextareaModule,
  ],
  templateUrl: './agios.form.component.html',
  providers: [MessageService, ConfirmationService],
})
export class AgiosFormComponent implements OnInit {

  private readonly fb                  = inject(FormBuilder);
  private readonly route               = inject(ActivatedRoute);
  private readonly location            = inject(Location);
  private readonly agiosService        = inject(AgiosService);
  private readonly banqueService       = inject(BanqueService);
  private readonly messageService      = inject(MessageService);
  private readonly confirmationService = inject(ConfirmationService);

  agiosForm = this.fb.group({
    banqueId:     [null as number | null, Validators.required],
    /** Création : agios principal (payé) auquel s'ajoute le complément. */
    principalId:  [null as number | null],
    montantFacture: [null as number | null, [Validators.required, Validators.min(0.01)]],
    dateEmission: [null as Date | null,   Validators.required],
    observation:  [null as string | null, Validators.required],
    libelle:      [null as string | null, Validators.required],
  });

  isEditMode = false;
  agiosId: number | null = null;
  loading = false;

  banquesOptions: BanqueResponse[] = [];
  /** Agios principaux payés proposés à la création d'un complément. */
  principauxOptions: AgiosResponseDto[] = [];
  items: MenuItem[] | undefined;

  ngOnInit(): void {
    this.setupBreadcrumbs();

    this.route.paramMap.subscribe((params: ParamMap) => {
      const id = params.get('id');
      if (id) {
        this.isEditMode = true;
        this.agiosId    = Number(id);
        this.loadAgios(this.agiosId);
      } else {
        this.initialiserComplement();
      }
    });
  }

  /**
   * Création : la seule création manuelle possible est celle d'un complément. La banque sert de filtre pour retrouver
   * l'agios principal (payé) ; le complément reprend ensuite sa banque, son type et sa période.
   */
  private initialiserComplement(): void {
    this.f['banqueId'].clearValidators();
    this.f['banqueId'].updateValueAndValidity();
    this.f['principalId'].setValidators(Validators.required);
    this.f['principalId'].updateValueAndValidity();

    const principalIdParam = this.route.snapshot.queryParamMap.get('principalId');
    if (principalIdParam) {
      this.agiosService.getById(+principalIdParam).subscribe(principal => {
        if (!this.estPrincipalEligible(principal)) return;
        this.banquesOptions = [{ id: principal.banqueId, nom: principal.banqueNom } as BanqueResponse];
        this.agiosForm.patchValue({ banqueId: principal.banqueId });
        this.principauxOptions = [principal];
        this.choisirPrincipal(principal.id);
      });
    } else {
      this.chargerPrincipaux();
    }
  }

  /** Un complément s'ajoute à un agios calculé déjà facturé qui n'est pas lui-même un complément. */
  estPrincipalEligible(agios: AgiosResponseDto): boolean {
    return agios.status === Status.PAYE && !agios.agiosPrincipalId && !!agios.typeAgios && agios.montantCalcule != null;
  }

  chargerPrincipaux(libelle?: string): void {
    const banqueId = this.f['banqueId'].value ?? undefined;
    this.agiosService.searchAgios({ banqueId, libelle: libelle || undefined, status: Status.PAYE }, 0, 50, 'dateEmission,desc').subscribe(res => {
      const choisi = this.principauxOptions.find(a => a.id === this.f['principalId'].value);
      const trouves = res.content.filter(a => this.estPrincipalEligible(a));
      this.principauxOptions = choisi && !trouves.some(a => a.id === choisi.id) ? [choisi, ...trouves] : trouves;
    });
  }

  onBanqueChange(): void {
    this.f['principalId'].reset();
    this.chargerPrincipaux();
  }

  choisirPrincipal(principalId: number | null): void {
    const principal = this.principauxOptions.find(a => a.id === principalId);
    this.agiosForm.patchValue({
      principalId,
      libelle: principal ? `Complément – ${principal.libelle}`.slice(0, 150) : null,
      dateEmission: this.f['dateEmission'].value ?? new Date(),
    });
  }

  libellePrincipal(agios: AgiosResponseDto): string {
    const periode = agios.annee ? ` — ${agios.periodicite === 'MENSUEL' ? 'M' : 'T'}${agios.periodeNumero ?? ''} ${agios.annee}` : '';
    return `n° ${agios.id} — ${agios.libelle} (${agios.banqueNom})${periode}`;
  }

  loadBanques(event: any): void {
    this.loading = true;
    const page = Math.floor((event.first ?? 0) / (event.rows ?? 10));
    const size = event.rows ?? 10;
    this.banqueService.getAllBanques({}, page, size, 'nom,asc').subscribe({
      next: (res: PageResponse<BanqueResponse>) => {
        this.banquesOptions = res.content;
        this.loading = false;
      },
      error: () => { this.loading = false; }
    });
  }

  setupBreadcrumbs(): void {
    this.items = [
      { icon: 'pi pi-home', route: '/portail/accueil', label: 'Accueil' },
      { icon: 'pi pi-list', route: '/portail/agios', label: 'Agios' },
    ];
  }

  loadAgios(id: number): void {
    this.loading = true;
    this.agiosService.getById(id).subscribe({
      next: (agios: AgiosResponseDto) => {
        this.agiosForm.patchValue({
          banqueId:     agios.banqueId,
          observation:  agios.observation,
          libelle:      agios.libelle,
          montantFacture: agios.montantFacture,
          dateEmission: parseLocalDate(agios.dateEmission),
        });
        if (agios.banqueId && !this.banquesOptions.find(b => b.id === agios.banqueId)) {
          this.banqueService.getBanqueById(agios.banqueId).subscribe(banque => {
            this.banquesOptions = [...this.banquesOptions, banque];
          });
        }
        this.loading = false;
      },
      error: () => {
        this.loading = false;
        this.location.back();
      }
    });
  }

  get f() {
    return this.agiosForm.controls;
  }

  onSubmit(): void {
    this.agiosForm.markAllAsTouched();

    if (this.agiosForm.invalid) {
      this.messageService.add({
        severity: 'error',
        summary: 'Validation',
        detail: 'Veuillez corriger les erreurs.',
        life: 3000
      });
      return;
    }

    this.confirmationService.confirm({
      message: this.isEditMode
        ? 'Êtes-vous sûr de vouloir modifier cet agios ?'
        : 'Êtes-vous sûr de vouloir ajouter ce complément ?',
      header: 'Confirmation',
      icon: 'pi pi-exclamation-triangle',
      accept: () => this.executeSave(),
    });
  }

  executeSave(): void {
    this.loading = true;
    const formValue = this.agiosForm.value;
    if (this.isEditMode && this.agiosId) {
      const request: AgiosRequestDto = {
        banqueId:     formValue.banqueId!,
        libelle:      formValue.libelle ?? undefined,
        observation:  formValue.observation ?? undefined,
        montantFacture: formValue.montantFacture!,
        dateEmission: toLocalDateString(formValue.dateEmission)!,
      };
      this.agiosService.updateAgios(this.agiosId, request).subscribe({
        next: () => {
          this.messageService.add({ severity: 'success', summary: 'Succès', detail: 'Agios mis à jour.', life: 3000 });
          this.loading = false;
          this.location.back();
        },
        error: () => { this.loading = false; }
      });
    } else {
      this.agiosService.creerComplement(formValue.principalId!, {
        libelle:      formValue.libelle!,
        observation:  formValue.observation!,
        montantFacture: formValue.montantFacture!,
        dateEmission: toLocalDateString(formValue.dateEmission)!,
      }).subscribe({
        next: () => {
          this.messageService.add({ severity: 'success', summary: 'Succès', detail: 'Complément ajouté : il apparaît « à payer » dans la liste et au rapprochement.', life: 3000 });
          this.loading = false;
          this.location.back();
        },
        error: () => { this.loading = false; }
      });
    }
  }

  onCancel(): void {
    this.location.back();
  }
}
