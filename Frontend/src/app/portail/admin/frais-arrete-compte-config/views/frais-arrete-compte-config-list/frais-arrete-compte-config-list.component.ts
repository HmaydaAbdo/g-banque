import { Component, OnInit, inject } from '@angular/core';
import { FormBuilder, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { CommonModule } from '@angular/common';
import { TableModule } from 'primeng/table';
import { ButtonModule } from 'primeng/button';
import { RippleModule } from 'primeng/ripple';
import { DialogModule } from 'primeng/dialog';
import { InputNumberModule } from 'primeng/inputnumber';
import { DropdownModule } from 'primeng/dropdown';
import { ToastModule } from 'primeng/toast';
import { ConfirmDialogModule } from 'primeng/confirmdialog';
import { TooltipModule } from 'primeng/tooltip';
import { BreadcrumbModule } from 'primeng/breadcrumb';
import { ConfirmationService, MenuItem, MessageService } from 'primeng/api';

import { FraisArreteCompteConfigService } from '../../service/frais-arrete-compte-config.service';
import { FraisArreteCompteConfigResponse } from '../../dtos/FraisArreteCompteConfigResponse';
import { FraisArreteCompteConfigRequest } from '../../dtos/FraisArreteCompteConfigRequest';
import { BanqueService } from '../../../../comptes-bancaire/services/BanqueService';
import { BanqueResponse } from '../../../../comptes-bancaire/dtos/BanqueResponse';

/**
 * Écran d'administration du montant du frais d'arrêté de compte, par banque — réservé SYSTEM_ADMIN.
 *
 * Consomme `/frais-bancaires/arrete-compte-config` (voir `docs/rbac/README.md`). Une seule ligne par banque
 * (unicité côté backend) : la liste est courte, donc non paginée.
 */
@Component({
  selector: 'app-frais-arrete-compte-config-list',
  standalone: true,
  imports: [
    CommonModule, ReactiveFormsModule,
    TableModule, ButtonModule, RippleModule, DialogModule,
    InputNumberModule, DropdownModule,
    ToastModule, ConfirmDialogModule, TooltipModule, BreadcrumbModule
  ],
  providers: [MessageService, ConfirmationService],
  templateUrl: './frais-arrete-compte-config-list.component.html'
})
export class FraisArreteCompteConfigListComponent implements OnInit {

  private svc                 = inject(FraisArreteCompteConfigService);
  private banqueService       = inject(BanqueService);
  private messageService      = inject(MessageService);
  private confirmationService = inject(ConfirmationService);
  private fb                  = inject(FormBuilder);

  items: MenuItem[] = [
    { icon: 'pi pi-home',  route: '/portail/accueil', label: 'Accueil' },
    { icon: 'pi pi-shield', label: 'Administration' },
    { icon: 'pi pi-receipt', route: '/portail/admin/frais-arrete-compte-config', label: 'Frais d\'arrêté de compte' }
  ];

  configs: FraisArreteCompteConfigResponse[] = [];
  banques: BanqueResponse[] = [];

  loading = false;
  dialogVisible = false;
  editingId: number | null = null;

  form!: FormGroup;

  ngOnInit(): void {
    this.form = this.fb.group({
      banqueId: [null, Validators.required],
      montant:  [null, [Validators.required, Validators.min(0.01)]]
    });
    this.banqueService.getAllBanques({}, 0, 1000).subscribe(res => this.banques = res.content);
    this.load();
  }

  load(): void {
    this.loading = true;
    this.svc.findAll().subscribe({
      next: configs => { this.configs = configs; this.loading = false; },
      error: () => { this.loading = false; }
    });
  }

  /** Banques sans configuration — seules proposées à la création ; en modification la banque est figée. */
  get availableBanqueOptions() {
    const configurees = new Set(this.configs.map(c => c.banqueId));
    return this.banques
      .filter(b => this.editingId !== null || !configurees.has(b.id))
      .map(b => ({ label: b.nom, value: b.id }));
  }

  openCreate(): void {
    this.editingId = null;
    this.form.reset({ banqueId: null, montant: null });
    this.dialogVisible = true;
  }

  openEdit(config: FraisArreteCompteConfigResponse): void {
    this.editingId = config.id;
    this.form.patchValue({ banqueId: config.banqueId, montant: config.montant });
    this.dialogVisible = true;
  }

  save(): void {
    if (this.form.invalid) return;

    const dto: FraisArreteCompteConfigRequest = {
      banqueId: this.form.value.banqueId,
      montant:  this.form.value.montant
    };
    const obs = this.editingId
      ? this.svc.update(this.editingId, dto)
      : this.svc.create(dto);

    obs.subscribe({
      next: () => {
        this.messageService.add({ severity: 'success', summary: 'Enregistré', detail: 'Configuration sauvegardée.' });
        this.dialogVisible = false;
        this.load();
      }
    });
  }

  confirmDelete(config: FraisArreteCompteConfigResponse, event: Event): void {
    this.confirmationService.confirm({
      target: event.target as EventTarget,
      message: `Supprimer la configuration pour <b>${config.banqueNom}</b> ? Plus aucun frais d'arrêté de compte ne sera généré pour cette banque.`,
      header: 'Confirmation',
      icon: 'pi pi-exclamation-triangle',
      acceptLabel: 'Supprimer',
      rejectLabel: 'Annuler',
      acceptButtonStyleClass: 'p-button-danger',
      accept: () => this.svc.delete(config.id).subscribe({
        next: () => {
          this.messageService.add({ severity: 'success', summary: 'Supprimé', detail: 'Configuration supprimée.' });
          this.load();
        }
      })
    });
  }
}
