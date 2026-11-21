import { Component, OnInit, inject } from '@angular/core';
import { FormBuilder, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { CommonModule } from '@angular/common';
import { TableModule } from 'primeng/table';
import { ButtonModule } from 'primeng/button';
import { RippleModule } from 'primeng/ripple';
import { DialogModule } from 'primeng/dialog';
import { InputNumberModule } from 'primeng/inputnumber';
import { DropdownModule } from 'primeng/dropdown';
import { FormsModule } from '@angular/forms';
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
    CommonModule, ReactiveFormsModule, FormsModule,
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

  /** Rattrapage manuel : trimestres terminés des trois dernières années, le plus récent en premier. */
  trimestresOptions = this.construireTrimestres();
  trimestreRattrapage: string | null = this.trimestresOptions[0]?.value ?? null;
  generationEnCours = false;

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

  private construireTrimestres(): { label: string; value: string }[] {
    const aujourdhui = new Date();
    const options: { label: string; value: string }[] = [];
    for (let annee = aujourdhui.getFullYear(); annee >= aujourdhui.getFullYear() - 2; annee--) {
      for (let t = 4; t >= 1; t--) {
        const fin = new Date(annee, t * 3, 0);
        fin.setHours(0, 0, 0, 0);
        const jour = new Date(aujourdhui.getFullYear(), aujourdhui.getMonth(), aujourdhui.getDate());
        if (fin <= jour) options.push({ label: `T${t} ${annee}`, value: `${annee}-${t}` });
      }
    }
    return options;
  }

  confirmRattrapage(event: Event): void {
    if (!this.trimestreRattrapage) return;
    const [annee, trimestre] = this.trimestreRattrapage.split('-').map(Number);
    this.confirmationService.confirm({
      target: event.target as EventTarget,
      message: `Générer les frais d'arrêté de compte de <b>T${trimestre} ${annee}</b> ? Les frais déjà présents ne sont pas recréés.`,
      header: 'Confirmation',
      icon: 'pi pi-question-circle',
      acceptLabel: 'Générer',
      rejectLabel: 'Annuler',
      accept: () => {
        this.generationEnCours = true;
        this.svc.generer(annee, trimestre).subscribe({
          next: res => {
            this.generationEnCours = false;
            this.messageService.add({
              severity: res.generes > 0 ? 'success' : 'info',
              summary: `T${trimestre} ${annee}`,
              detail: `${res.generes} frais créé(s), ${res.dejaPresents} déjà présent(s).`
            });
          },
          error: () => { this.generationEnCours = false; }
        });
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
