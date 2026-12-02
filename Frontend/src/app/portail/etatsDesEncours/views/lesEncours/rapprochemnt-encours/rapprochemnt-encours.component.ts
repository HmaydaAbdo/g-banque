import { Component, inject, OnInit, ViewChild, OnDestroy } from '@angular/core';
import { SourceBadgeComponent } from '../../../../global/shared-components/source-badge/source-badge.component';
import { TransactionResponseDto } from '../../../../transactions/dtos/TransactionResponseDto';
import { CommonModule, DatePipe } from '@angular/common';
import { Table, TableLazyLoadEvent, TableModule } from 'primeng/table';
import { ButtonModule } from 'primeng/button';
import { ToastModule } from 'primeng/toast';
import { InputTextModule } from 'primeng/inputtext';
import {ReactiveFormsModule, FormBuilder, FormGroup, Validators} from '@angular/forms';
import { Subscription, debounceTime, distinctUntilChanged } from 'rxjs';
import {ConfirmationService, MessageService} from 'primeng/api';
import { ActivatedRoute } from '@angular/router';
import { TransactionSearchDto } from '../../../../transactions/dtos/TransactionSearchDto';
import { TransactionService } from "../../../../transactions/service/TransactionService";
import {ConfirmDialogModule} from "primeng/confirmdialog";
import {MultiSelectModule} from "primeng/multiselect";
import {TransactionSource, TransactionSourceLabels} from "../../../../transactions/dtos/TransactionSource";
import {AgreratedTransactionResponseDto} from "../../../../transactions/dtos/AgreratedTransactionResponseDto";
import {DialogModule} from "primeng/dialog";
import {CalendarModule} from "primeng/calendar";
import {ValidationService} from "../../../services/validation/validation.service";
import {BankStateService} from "../../../../comptes-bancaire/services/bank-state.service";
import {parseLocalDate, toLocalDateString} from "../../../../global/types/date.utils";
import {TransactionUpdateRequestDto} from "../../../../transactions/dtos/TransactionUpdateRequestDto";
import { SkeletonModule } from 'primeng/skeleton';
import { RippleModule } from 'primeng/ripple';
import {RapprochementService} from "../../../../rapprochement/service/rapprochement-service.service";
import { InputTextareaModule } from 'primeng/inputtextarea';
import { DividerModule } from 'primeng/divider';
import { TvaInputComponent } from '../shared/tva-input/tva-input.component';
import { InputNumberModule } from 'primeng/inputnumber';
import { dateEmissionModifiable, montantEtDateEmissionModifiables, montantTransaction, tvaProportionnelle } from '../../../../transactions/utils/edition-transaction';
import { SaisieTva, saisieTvaParDefaut, messageErreurTva } from '../shared/tva-input/saisie-tva.model';
import { ExportListeComponent, ExporterListe } from '../../../../global/shared-components/export-liste/export-liste.component';
import { HISTORIQUE_COLONNES_EXPORT } from '../../../../transactions/dtos/historique-colonnes-export';


@Component({
  selector: 'app-rapprochemnt-encours',
  standalone: true,
  imports: [
    ExportListeComponent,
    CommonModule,
    TableModule,
    ButtonModule,
    ToastModule,
    InputTextModule,
    ReactiveFormsModule,
    DatePipe,
    ConfirmDialogModule,
    MultiSelectModule,
    DialogModule,
    CalendarModule,
    SourceBadgeComponent,
    SkeletonModule,
    RippleModule,
    InputTextareaModule,
    DividerModule,
    InputNumberModule,
    TvaInputComponent,
  ],
  templateUrl: './rapprochemnt-encours.component.html',
  styleUrls: ['./rapprochemnt-encours.component.scss'],
  providers: [MessageService,ConfirmationService]
})
export class RapprochemntEncoursComponent implements OnInit, OnDestroy {
  @ViewChild('dt') dt!: Table;

  agregatedData: AgreratedTransactionResponseDto | null = null;

  /** Barre de filtres repliée par défaut — même comportement que l'écran Récapitulatifs. */
  showFilters = false;
  transactions: TransactionResponseDto[] = [];
  totalRecords: number = 0;
  loading: boolean = false;
  banqueIdFromRoute!: number;
  currentMonthYear: string | null = null;

  selectedRapprochementId: number | null = null;
  rapprochementStatut: 'EN_COURS' | 'CLOTURE_PROVISOIRE' | null = null;


  searchForm!: FormGroup;

  transactionSourceOptions: any[] = [];

  displayEditDialog: boolean = false;
  editDateForm!: FormGroup;
  /** Libellé du champ TVA — « TVA Déductible » en décaissement, « TVA Collectée » en encaissement. */
  editTvaLabel = 'TVA Déductible';
  editEstAgios = false;
  /** Montant TTC et TVA de l'opération à l'ouverture du dialogue : base du recalcul proportionnel de la TVA. */
  private editMontantInitial = 0;
  private editTvaInitiale = 0;
  /** Montant et date d'émission sont verrouillés quand le rapprochement est clôturé définitivement. */
  editMontantModifiable = true;
  /** La date d'émission est en plus verrouillée pour certaines sources (CMT, Leasing). */
  editDateEmissionModifiable = true;
  /** Montant TTC de l'opération éditée (debit ou credit) — borne haute du champ TVA. */
  editMontantMaxTva: number | null = null;
  readonly messageErreurTva = messageErreurTva;

  private subscriptions: Subscription[] = [];

  private readonly transactionService = inject(TransactionService);
  private readonly rapprochementService = inject(RapprochementService);
  private readonly fb = inject(FormBuilder);
  private readonly validationService = inject(ValidationService);
  private readonly messageService = inject(MessageService);
  private readonly route = inject(ActivatedRoute);
  private readonly datePipe = inject(DatePipe);
  private readonly bankStateService = inject(BankStateService);

  ngOnInit(): void {
    this.populateTransactionSourceOptions();

    this.subscriptions.push(
      this.route.parent!.paramMap.subscribe(params => {
        const id = params.get('banqueId');
        if (id) {
          this.banqueIdFromRoute = +id;
          // S'abonner aux infos banque (déjà chargées par le parent LesEncoursComponent)
          this.loadActifs();
        }
      })
    );

    this.initSearchForm();
    this.initEditDialogForm();
  }

  ngOnDestroy(): void {
    this.subscriptions.forEach(sub => sub.unsubscribe());
  }

  loadActifs(): void {
    const rapprochementId = this.bankStateService.getRapprochementId();
    if (!rapprochementId) return;
    this.selectedRapprochementId = rapprochementId;

    this.rapprochementService.getActifs(this.banqueIdFromRoute).subscribe({
      next: (actifs) => {
        if (this.selectedRapprochementId === actifs.enCoursId) {
          this.rapprochementStatut = 'EN_COURS';
        } else if (this.selectedRapprochementId === actifs.provisoireId) {
          this.rapprochementStatut = 'CLOTURE_PROVISOIRE';
        }
        this.onSearch();
      },
      error: () => {
        this.onSearch();
      }
    });
  }

  // Populates the options for the multi-select from the TransactionSource enum.
  populateTransactionSourceOptions(): void {
    this.transactionSourceOptions = Object.values(TransactionSource)
      .map(source => ({
        label: TransactionSourceLabels[source] ?? source,
        value: source
      }))
      .sort((a, b) => a.label.localeCompare(b.label, 'fr'));
  }

  initSearchForm(): void {
    this.searchForm = this.fb.group({
      libelle: [''],
      transactionSources: [[]],
      observation:[''],
      montant: [null],
      dateOperationDebut: [null],
      dateOperationFin: [null]

    });



    const formValueChangesSub = this.searchForm.valueChanges
      .pipe(debounceTime(300), distinctUntilChanged())
      .subscribe(() => this.onSearch());

    this.subscriptions.push(formValueChangesSub);
  }
  /**
   * Mêmes champs que le dialogue de validation générique du récap, plus le montant (GBAN-66) ; même politique TVA
   * (architecture.md, Règle 2). Montant et date d'émission sont verrouillés selon le rapprochement et la source ; pas de banque.
   */
  initEditDialogForm(): void {
    this.editDateForm = this.fb.group({
      id: [null],
      montant: [null, [Validators.required, Validators.min(0.01)]],
      dateEmission: [null],
      dateValeur: [null, Validators.required],
      dateOperation: [null, Validators.required],
      libelle: ['', Validators.required],
      observation: ['', Validators.required],
      tva: [saisieTvaParDefaut()],
      tauxTvaCalcul: [null, [Validators.min(0), Validators.max(100)]],
    });

    // Le montant change : la TVA garde le taux effectif de l'opération, tant que l'utilisateur ne l'a pas saisie lui-même.
    this.editDateForm.get('montant')!.valueChanges.subscribe((montant: number | null) => {
      if (!this.editDateForm.get('montant')!.dirty || montant == null) return;
      this.editMontantMaxTva = montant;
      if (this.editTvaInitiale > 0 && !this.editDateForm.get('tva')!.dirty) {
        this.editDateForm.get('tva')!.setValue({
          tauxTva: null,
          montantTva: tvaProportionnelle(this.editMontantInitial, this.editTvaInitiale, montant),
        });
      }
    });
  }



  loadTransactions(event: TableLazyLoadEvent): void {
    if (!this.banqueIdFromRoute || !this.selectedRapprochementId) {
      return;
    }

    this.loading = true;

    const page = event.first! / event.rows!;
    const size = event.rows!;
    const sortOrder = event.sortOrder === 1 ? 'asc' : 'desc';
    const sort = event.sortField ? `${event.sortField},${sortOrder}` : 'createdAt,desc';

    const searchDto: TransactionSearchDto = {
      ...(this.searchForm.value as TransactionSearchDto),
      rapprochementId: this.selectedRapprochementId
    };

    this.transactionService.getTransactionsByBanque(this.banqueIdFromRoute, searchDto, page, size, sort)
      .subscribe({
        next: (response: AgreratedTransactionResponseDto) => {
          this.agregatedData = response;
          this.transactions = response.page.content;
          this.totalRecords = response.page.page.totalElements;
          this.loading = false;
          this.currentMonthYear = this.datePipe.transform(new Date(), 'MM/YYYY');
        },
        error: (error) => {
          this.loading = false;
        }
      });
  }

  /** Ouvre / referme la barre de filtres. */
  toggleFilters(): void {
    this.showFilters = !this.showFilters;
  }

  /** Résumé des critères actifs, affiché en pastilles quand la barre est repliée. */
  get activeFilterChips(): string[] {
    if (!this.searchForm) {
      return [];
    }
    const value = this.searchForm.value;
    const chips: string[] = [];

    if (value.transactionSources && value.transactionSources.length > 0) {
      chips.push(value.transactionSources.length === 1
        ? 'Source : ' + (TransactionSourceLabels[value.transactionSources[0] as TransactionSource]
                         ?? value.transactionSources[0])
        : 'Sources : ' + value.transactionSources.length);
    }
    if (value.libelle) {
      chips.push('Libellé : ' + value.libelle);
    }
    if (value.observation) {
      chips.push('Observation : ' + value.observation);
    }
    if (value.montant !== null && value.montant !== undefined && value.montant !== '') {
      chips.push('Montant : ' + value.montant);
    }
    const bornes = (value.dateOperationDebut ? 1 : 0) + (value.dateOperationFin ? 1 : 0);
    if (bornes > 0) {
      chips.push('Date d\'opération : ' + bornes + (bornes > 1 ? ' bornes' : ' borne'));
    }
    return chips;
  }

  /** Nombre de critères actifs — badge du bouton « Filtres ». */
  get activeFilterCount(): number {
    return this.activeFilterChips.length;
  }

  /** Remet tous les critères à leur valeur neutre ; le rechargement suit via valueChanges. */
  clearSearch(): void {
    this.searchForm.reset({
      libelle: '',
      transactionSources: [],
      observation: '',
      montant: null,
      dateOperationDebut: null,
      dateOperationFin: null
    });
  }

  onSearch(): void {
    if (this.dt) {
      this.dt.first = 0;
      this.loadTransactions(this.dt.createLazyLoadMetadata());
    }
  }


  rollbackTransaction(transactionId: number): void {
    this.validationService.rollBackTransaction(transactionId).subscribe({
      next: () => {
        this.messageService.add({severity: 'success',summary: 'Transaction supprimé avec success'});
        this.loadTransactions(this.dt.createLazyLoadMetadata());
        this.bankStateService.refreshBankInfo(this.banqueIdFromRoute);
        this.bankStateService.notifyValidation();
      }
    });
  }

  openEditDialog(transaction: TransactionResponseDto): void {
    const estDecaissement = Number(transaction.debit) > 0;
    this.editTvaLabel = estDecaissement ? 'TVA Déductible' : 'TVA Collectée';
    this.editEstAgios = transaction.transactionSource === TransactionSource.AGIOS;
    this.editMontantInitial = montantTransaction(transaction);
    this.editMontantMaxTva = this.editMontantInitial;
    this.editMontantModifiable = montantEtDateEmissionModifiables(transaction);
    this.editDateEmissionModifiable = dateEmissionModifiable(transaction);

    // La TVA stockée n'est qu'un montant déjà résolu (pas le taux d'origine) : préremplie comme
    // 0 % si nulle/nulle, sinon comme une saisie libre de ce montant — la seule représentation
    // fidèle de l'état actuel sans inventer un taux qui n'a pas été conservé.
    const tvaActuelle = estDecaissement ? Number(transaction.tvaDeductible) : Number(transaction.tvaCollectee);
    this.editTvaInitiale = tvaActuelle;
    const tvaInitiale: SaisieTva = tvaActuelle > 0
      ? { tauxTva: null, montantTva: tvaActuelle }
      : { tauxTva: 0, montantTva: null };

    this.editDateForm.reset();
    this.editDateForm.patchValue({
      id: transaction.id,
      montant: this.editMontantInitial,
      dateEmission: parseLocalDate(transaction.dateEmission),
      dateValeur: parseLocalDate(transaction.dateValeur),
      dateOperation: parseLocalDate(transaction.dateOperations),
      libelle: transaction.libelle,
      observation: transaction.observation,
      tva: tvaInitiale,
    });
    this.editDateForm.get('montant')![this.editMontantModifiable ? 'enable' : 'disable']();
    this.editDateForm.get('dateEmission')![this.editDateEmissionModifiable ? 'enable' : 'disable']();
    this.displayEditDialog = true;
  }

  isEditInvalid(controlName: string): boolean {
    const control = this.editDateForm.get(controlName);
    return !!(control && control.invalid && (control.dirty || control.touched));
  }

  updateTransaction(): void {
    if (!this.editDateForm.valid) return;

    const formValue = this.editDateForm.getRawValue();
    const saisieTva: SaisieTva = formValue.tva;
    const updateDto: TransactionUpdateRequestDto = {
      dateValeur: toLocalDateString(formValue.dateValeur)!,
      dateOperation: toLocalDateString(formValue.dateOperation)!,
      libelle: formValue.libelle,
      observation: formValue.observation,
      tauxTva: saisieTva.tauxTva,
      montantTva: saisieTva.montantTva,
      tauxTvaCalcul: this.editEstAgios && saisieTva.montantTva != null ? formValue.tauxTvaCalcul : null,
    };
    // Montant et date d'émission ne partent que s'ils sont modifiables ET changés (absent = inchangé côté serveur).
    if (this.editMontantModifiable && formValue.montant != null && Number(formValue.montant) !== this.editMontantInitial) {
      updateDto.montant = Number(formValue.montant);
    }
    if (this.editDateEmissionModifiable && formValue.dateEmission) {
      updateDto.dateEmission = toLocalDateString(formValue.dateEmission);
    }

    const transactionId = formValue.id;
    this.transactionService.updateTransactionById(transactionId, updateDto)
      .subscribe({
        next: (updatedTransaction) => {
          const index = this.transactions.findIndex(t => t.id === updatedTransaction.id);
          if (index !== -1) {
            this.transactions[index] = updatedTransaction;
          }
          this.messageService.add({
            severity: 'success',
            summary: 'Succès',
            detail: 'Transaction mise à jour avec succès.'
          });
          // Périodes d'agios clôturées touchées par la nouvelle date de valeur : non recalculées, à vérifier.
          updatedTransaction.avertissements?.forEach(detail =>
            this.messageService.add({ severity: 'warn', summary: 'Agios à vérifier', detail, sticky: true }));
          this.closeEditDialog();
          // Un nouveau montant change les soldes et totaux du rapprochement : ils sont rechargés avec la page courante.
          if (updateDto.montant != null && this.dt) {
            this.loadTransactions(this.dt.createLazyLoadMetadata());
            this.bankStateService.refreshBankInfo(this.banqueIdFromRoute);
            this.bankStateService.notifyValidation();
          }
        }
      });
  }
  closeEditDialog(): void {
    this.displayEditDialog = false;
    this.editDateForm.reset()
  }

  /** Colonnes proposées dans le panneau « Exporter » (toutes cochées à chaque ouverture). */
  readonly colonnesExport = HISTORIQUE_COLONNES_EXPORT;
  /** Nom du fichier exporté, complété par la date du jour. */
  readonly nomFichierExport = 'rapprochement_transactions';

  /**
   * Export PDF ou Excel exactement des lignes filtrées du rapprochement affiché, avec les colonnes choisies
   * (le bouton n'est affiché qu'une fois la banque et le rapprochement connus).
   */
  readonly exporter: ExporterListe = (format, colonnes) =>
    this.transactionService.exporterTransactionsBanque(this.banqueIdFromRoute!, {
      ...(this.searchForm.value as TransactionSearchDto),
      rapprochementId: this.selectedRapprochementId!
    }, format, colonnes);

}
