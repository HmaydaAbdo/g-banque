package staport.finance.gBanque.transactions.service;

import staport.finance.gBanque.reports.charte.Charte.Ton;

import staport.finance.gBanque.reports.export.ColonneExport;
import staport.finance.gBanque.reports.export.FormatExport;
import staport.finance.gBanque.reports.export.TableauExport;
import staport.finance.gBanque.reports.export.TableauExportService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Lazy;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import staport.finance.gBanque.Agios.service.AgiosOrchestrateurService;
import staport.finance.gBanque.audit.AuditOperation;
import staport.finance.gBanque.audit.AuditableAction;
import staport.finance.gBanque.exception.customExceptions.ResourceNotFoundException;
import staport.finance.gBanque.exception.customExceptions.ValidationException;
import staport.finance.gBanque.rapprochement.entities.Rapprochement;
import staport.finance.gBanque.rapprochement.enums.StatutRapprochement;
import staport.finance.gBanque.rapprochement.services.SoldeCascadeService;
import staport.finance.gBanque.validation.services.handlers.TransactionSyncHandler;
import staport.finance.gBanque.validation.utils.TvaResolver;
import staport.finance.gBanque.transactions.dtos.AgreratedTransactionResponseDto;
import staport.finance.gBanque.transactions.dtos.TransactionAggregatesDto;
import staport.finance.gBanque.transactions.dtos.TransactionResponseDto;
import staport.finance.gBanque.transactions.dtos.TransactionSearchDto;
import staport.finance.gBanque.transactions.dtos.TransactionUpdateRequestDto;
import staport.finance.gBanque.transactions.entities.Transaction;
import staport.finance.gBanque.transactions.enums.TransactionSource;
import staport.finance.gBanque.transactions.mapper.TransactionMapper;
import staport.finance.gBanque.transactions.repositories.TransactionRepository;
import staport.finance.gBanque.reports.utils.MontantFormatter;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.function.UnaryOperator;
import java.util.stream.Collectors;

import static staport.finance.gBanque.transactions.spec.TransactionSpecifications.*;

/**
 * Implémentation de la façade publique du domaine Transaction.
 *
 * <p>Dispatch de synchronisation ({@code updateTransactionById}) vers les
 * {@code IXxxValidationService} des modules source (architecture.md — Règle 2).
 */
@Service
public class TransactionServiceImpl implements ITransactionService {

    private static final Logger log = LoggerFactory.getLogger(TransactionServiceImpl.class);
    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private final TransactionRepository transactionRepository;
    private final TransactionMapper transactionMapper;
    private final TableauExportService tableauExportService;
    /** {@code @Lazy} : l'orchestrateur d'agios ferme sinon un cycle de beans via les calculateurs et les lignes fonctionnelles. */
    private final AgiosOrchestrateurService agiosOrchestrateurService;
    private final SoldeCascadeService soldeCascadeService;

    /** Un handler par {@link TransactionSource} — voir Javadoc de {@link TransactionSyncHandler}. */
    private final Map<TransactionSource, TransactionSyncHandler> syncHandlerRegistry;

    public TransactionServiceImpl(TransactionRepository transactionRepository,
                              TransactionMapper transactionMapper,
                              TableauExportService tableauExportService,
                              @Lazy AgiosOrchestrateurService agiosOrchestrateurService,
                              SoldeCascadeService soldeCascadeService,
                              List<TransactionSyncHandler> syncHandlers) {
        this.transactionRepository = transactionRepository;
        this.transactionMapper = transactionMapper;
        this.tableauExportService = tableauExportService;
        this.agiosOrchestrateurService = agiosOrchestrateurService;
        this.soldeCascadeService = soldeCascadeService;
        this.syncHandlerRegistry = syncHandlers.stream()
                .collect(Collectors.toMap(TransactionSyncHandler::source, h -> h, (a, b) -> {
                    throw new IllegalStateException(
                            "Deux TransactionSyncHandler enregistrés pour la même source: " + a.source());
                }));
    }

    @Override
    @Transactional(readOnly = true)
    public Page<TransactionResponseDto> getTransactionHistory(TransactionSearchDto searchDto, Pageable pageable) {
        log.info("Récupération de l'historique des transactions. Filtres: {}", searchDto);

        Specification<Transaction> combinedSpec = buildHistorySpec(searchDto);
        Page<Transaction> transactions = transactionRepository.findAll(combinedSpec, defaultSort(pageable));

        log.info("Historique récupéré: {} transactions trouvées (Page {}/{})",
                transactions.getTotalElements(), transactions.getNumber(), transactions.getTotalPages());

        return transactions.map(transactionMapper::toDto);
    }

    /** Colonnes exportables de l'historique, dans l'ordre de la liste ; clés alignées sur {@code HISTORIQUE_COLONNES_EXPORT} du frontend. */
    static final List<ColonneExport<TransactionResponseDto>> COLONNES_HISTORIQUE = List.of(
            ColonneExport.centre("id", "ID", 5f, t -> t.id() != null ? String.valueOf(t.id()) : null),
            ColonneExport.texte("banque", "Banque", 9f, TransactionResponseDto::banqueDePrelevementNom),
            ColonneExport.date("dateEmission", "Date d'émission", 7f, TransactionResponseDto::dateEmission),
            ColonneExport.date("dateOperation", "Date d'opération", 7f, TransactionResponseDto::dateOperations),
            ColonneExport.date("dateValeur", "Date de valeur", 7f, TransactionResponseDto::dateValeur),
            ColonneExport.montant("debit", "Débit (MAD)", 9f, TransactionResponseDto::debit, l -> Ton.ROUGE),
            ColonneExport.montant("credit", "Crédit (MAD)", 9f, TransactionResponseDto::credit, l -> Ton.VERT),
            ColonneExport.montant("tvaDeductible", "TVA déductible (MAD)", 8f, TransactionResponseDto::tvaDeductible),
            ColonneExport.montant("tvaCollectee", "TVA collectée (MAD)", 8f, TransactionResponseDto::tvaCollectee),
            ColonneExport.centre("source", "Source", 9f, t -> t.transactionSource() != null ? t.transactionSource().name() : null),
            ColonneExport.centre("statut", "Statut", 9f, t -> libelleStatut(t.statutRapprochement())),
            ColonneExport.texte("libelle", "Libellé", 14f, TransactionResponseDto::libelle),
            ColonneExport.texte("observation", "Observation", 12f, TransactionResponseDto::observation),
            ColonneExport.centre("referent", "Référent", 6f, t -> t.referent() != null ? String.valueOf(t.referent()) : null));

    @Override
    @Transactional(readOnly = true)
    public byte[] exportTransactionHistory(TransactionSearchDto searchDto, FormatExport format, List<String> colonnes) {
        log.info("Export {} de l'historique des transactions. Filtres: {}, colonnes: {}", format, searchDto, colonnes);

        Specification<Transaction> combinedSpec = buildHistorySpec(searchDto);
        List<TransactionResponseDto> transactions = transactionRepository
                .findAll(combinedSpec, Sort.by(Sort.Direction.DESC, "dateEmission").and(Sort.by("id"))).stream()
                .map(transactionMapper::toDto)
                .toList();

        TableauExport<TransactionResponseDto> export = new TableauExport<>("Historique des Transactions", "Historique",
                "transaction(s)", buildFilterSummary(searchDto, transactions), transactions);
        return tableauExportService.exporter(format, export, TableauExportService.selectionner(COLONNES_HISTORIQUE, colonnes));
    }

    private static String libelleStatut(StatutRapprochement statut) {
        if (statut == null) return null;
        return switch (statut) {
            case EN_COURS -> "Rapprochement en cours";
            case CLOTURE_PROVISOIRE -> "Clôture provisoire";
            case CLOTURE_DEFINITIVE -> "Clôturé définitivement";
        };
    }

    /**
     * Construit la spécification de recherche partagée par {@link #getTransactionHistory} et
     * {@link #exportTransactionHistory} — mêmes critères, jamais dupliqués.
     */
    private Specification<Transaction> buildHistorySpec(TransactionSearchDto searchDto) {
        List<Specification<Transaction>> specs = new ArrayList<>();

        if (searchDto.libelle() != null && !searchDto.libelle().isEmpty()) {
            specs.add(libelleContains(searchDto.libelle()));
        }

        if (searchDto.banqueId() != null) {
            specs.add(hasBanqueId(searchDto.banqueId()));
        }

        if (searchDto.transactionSources() != null && !searchDto.transactionSources().isEmpty()) {
            specs.add(hasTransactionSources(searchDto.transactionSources()));
        }

        if (searchDto.statutRapprochement() != null) {
            specs.add(hasRapprochementStatut(searchDto.statutRapprochement()));
        }

        if (searchDto.montant() != null) {
            specs.add(hasMontant(searchDto.montant()));
        }

        if (searchDto.dateEmissionDebut() != null || searchDto.dateEmissionFin() != null) {
            specs.add(hasDateEmissionBetween(searchDto.dateEmissionDebut(), searchDto.dateEmissionFin()));
        }

        if (searchDto.dateOperationDebut() != null || searchDto.dateOperationFin() != null) {
            specs.add(hasDateOperationBetween(searchDto.dateOperationDebut(), searchDto.dateOperationFin()));
        }

        if (searchDto.dateValeurDebut() != null || searchDto.dateValeurFin() != null) {
            specs.add(hasDateValeurBetween(searchDto.dateValeurDebut(), searchDto.dateValeurFin()));
        }

        return withFilters(specs);
    }

    @Override
    @Transactional(readOnly = true)
    public AgreratedTransactionResponseDto getTransactionsByBanque(Long banqueId, TransactionSearchDto searchDto, Pageable pageable) {
        log.info("Calcul des agrégations et récupération des transactions pour la banque ID: {}", banqueId);

        Specification<Transaction> combinedSpec = buildBankTransactionsSpec(banqueId, searchDto);

        // 1. Agrégats via JPQL (SUM en base, pas de List<Transaction> en mémoire)
        TransactionAggregatesDto agg;

        if (searchDto.rapprochementId() != null) {
            // Cas nominal : agrégats pour un rapprochement précis via JPQL optimisé
            agg = computeAggregatesForRapprochement(searchDto.rapprochementId());
        } else {
            // Fallback : comportement d'origine (agrégats en mémoire sur EN_COURS)
            List<Transaction> allFilteredTransactions = transactionRepository.findAll(combinedSpec);
            BigDecimal totalDebit = allFilteredTransactions.stream()
                    .map(t -> t.getDebit() != null ? t.getDebit() : BigDecimal.ZERO)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            BigDecimal totalCredit = allFilteredTransactions.stream()
                    .map(t -> t.getCredit() != null ? t.getCredit() : BigDecimal.ZERO)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            BigDecimal totalTvaDeductible = allFilteredTransactions.stream()
                    .map(Transaction::getTvaDeductible).filter(Objects::nonNull)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            BigDecimal totalTvaCollectee = allFilteredTransactions.stream()
                    .map(Transaction::getTvaCollectee).filter(Objects::nonNull)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            agg = new TransactionAggregatesDto(totalDebit, totalCredit, totalTvaDeductible, totalTvaCollectee);
        }

        BigDecimal tvaDue = agg.totalTvaCollectee().subtract(agg.totalTvaDeductible());

        // 2. Pagination
        Page<Transaction> paginatedTransactions = transactionRepository.findAll(combinedSpec, defaultSort(pageable));
        Page<TransactionResponseDto> paginatedDtos = paginatedTransactions.map(transactionMapper::toDto);

        log.info("Agrégation terminée pour la banque {}. Débit total: {}, Crédit total: {}, TVA due: {}",
                banqueId, agg.totalDebit(), agg.totalCredit(), tvaDue);

        return new AgreratedTransactionResponseDto(
                agg.totalDebit(), agg.totalCredit(), agg.totalTvaDeductible(), agg.totalTvaCollectee(),
                tvaDue, paginatedDtos
        );
    }

    @Override
    @Transactional(readOnly = true)
    public byte[] exporterTransactionsBanque(Long banqueId, TransactionSearchDto searchDto, FormatExport format, List<String> colonnes) {
        log.info("Export {} des transactions de la banque ID: {}. Filtres: {}, colonnes: {}", format, banqueId, searchDto, colonnes);
        List<TransactionResponseDto> transactions = transactionRepository
                .findAll(buildBankTransactionsSpec(banqueId, searchDto), Sort.by(Sort.Direction.DESC, "dateEmission").and(Sort.by("id"))).stream()
                .map(transactionMapper::toDto)
                .toList();
        TableauExport<TransactionResponseDto> export = new TableauExport<>("Rapprochement en cours — transactions", "Transactions",
                "transaction(s)", buildBankFilterSummary(searchDto), transactions);
        return tableauExportService.exporter(format, export, TableauExportService.selectionner(COLONNES_HISTORIQUE, colonnes));
    }

    /**
     * Construit la spécification de recherche partagée par {@link #getTransactionsByBanque} et
     * {@link #exporterTransactionsBanque} — mêmes critères, jamais dupliqués.
     */
    private Specification<Transaction> buildBankTransactionsSpec(Long banqueId, TransactionSearchDto searchDto) {
        List<Specification<Transaction>> specs = new ArrayList<>();
        specs.add(hasBanqueId(banqueId));

        // Filtrer par rapprochement spécifique si fourni, sinon EN_COURS (compatibilité)
        if (searchDto.rapprochementId() != null) {
            specs.add(hasRapprochementId(searchDto.rapprochementId()));
        } else {
            specs.add(hasRapprochementStatut(StatutRapprochement.EN_COURS));
        }

        if (searchDto.libelle() != null && !searchDto.libelle().isEmpty()) {
            specs.add(libelleContains(searchDto.libelle()));
        }

        if (searchDto.observation() != null && !searchDto.observation().isEmpty()) {
            specs.add(observationContains(searchDto.observation()));
        }

        if (searchDto.montant() != null) {
            specs.add(hasMontant(searchDto.montant()));
        }

        if (searchDto.dateEmissionDebut() != null || searchDto.dateEmissionFin() != null) {
            specs.add(hasDateEmissionBetween(searchDto.dateEmissionDebut(), searchDto.dateEmissionFin()));
        }

        if (searchDto.dateOperationDebut() != null || searchDto.dateOperationFin() != null) {
            specs.add(hasDateOperationBetween(searchDto.dateOperationDebut(), searchDto.dateOperationFin()));
        }

        if (searchDto.dateValeurDebut() != null || searchDto.dateValeurFin() != null) {
            specs.add(hasDateValeurBetween(searchDto.dateValeurDebut(), searchDto.dateValeurFin()));
        }

        if (searchDto.transactionSources() != null && !searchDto.transactionSources().isEmpty()) {
            specs.add(hasTransactionSources(searchDto.transactionSources()));
        }

        return withFilters(specs);
    }

    private List<String> buildBankFilterSummary(TransactionSearchDto dto) {
        List<String> lines = new ArrayList<>();
        if (dto == null) return lines;

        if (dto.libelle() != null && !dto.libelle().isBlank()) {
            lines.add("Libellé : " + dto.libelle());
        }
        if (dto.observation() != null && !dto.observation().isBlank()) {
            lines.add("Observation : " + dto.observation());
        }
        if (dto.montant() != null) {
            lines.add("Montant : " + MontantFormatter.format(dto.montant()));
        }
        if (dto.dateEmissionDebut() != null) {
            lines.add("Date émission min : " + dto.dateEmissionDebut().format(DATE_FMT));
        }
        if (dto.dateEmissionFin() != null) {
            lines.add("Date émission max : " + dto.dateEmissionFin().format(DATE_FMT));
        }
        if (dto.dateOperationDebut() != null) {
            lines.add("Date opération min : " + dto.dateOperationDebut().format(DATE_FMT));
        }
        if (dto.dateOperationFin() != null) {
            lines.add("Date opération max : " + dto.dateOperationFin().format(DATE_FMT));
        }
        if (dto.dateValeurDebut() != null) {
            lines.add("Date valeur min : " + dto.dateValeurDebut().format(DATE_FMT));
        }
        if (dto.dateValeurFin() != null) {
            lines.add("Date valeur max : " + dto.dateValeurFin().format(DATE_FMT));
        }
        if (dto.transactionSources() != null && !dto.transactionSources().isEmpty()) {
            lines.add("Source : " + dto.transactionSources());
        }
        return lines;
    }

    @Override
    @Transactional(readOnly = true)
    public TransactionResponseDto getTransactionById(Long id) {
        log.info("Recherche de la transaction ID: {}", id);
        return transactionRepository.findById(id)
                .map(transactionMapper::toDto)
                .orElseThrow(() -> new ResourceNotFoundException("La transaction avec l'ID " + id + " n'a pas été trouvée"));
    }

    @Override
    @Transactional
    public void modifierTextes(Collection<TransactionSource> sources, Long referent,
                               UnaryOperator<String> libelle, UnaryOperator<String> observation) {
        for (Transaction transaction : transactionRepository.findByTransactionSourceInAndReferent(sources, referent)) {
            transaction.setLibelle(libelle.apply(transaction.getLibelle()));
            transaction.setObservation(observation.apply(transaction.getObservation()));
            Transaction saved = transactionRepository.save(transaction);

            TransactionSyncHandler handler = syncHandlerRegistry.get(saved.getTransactionSource());
            if (handler != null) {
                handler.sync(referent, saved.getDateValeur(), saved.getDateOperations(),
                        saved.getLibelle(), saved.getObservation());
            }
        }
    }

    @Override
    @Transactional
    @AuditableAction(operation = AuditOperation.UPDATE, entity = Transaction.class)
    public TransactionResponseDto updateTransactionById(Long id, TransactionUpdateRequestDto updateRequestDto){

        Transaction transaction = transactionRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Transaction with id " + id + " not found"));

        // Dates, libellé, observation et TVA restent modifiables même sur un rapprochement clôturé définitivement
        // (décision HMAYDA, 17/10/2026). Le montant et la date d'émission, eux, ne le sont que tant que le rapprochement
        // est EN_COURS ou CLOTURE_PROVISOIRE (décision du 24/11/2026) : c'est ce qui protège les soldes clos.
        // L'annulation reste bloquée en clôture définitive (ReverseTransactionService).
        LocalDate ancienneDateValeur = transaction.getDateValeur();

        boolean estDecaissement = transaction.getDebit() != null && transaction.getDebit().signum() > 0;
        BigDecimal montantActuel = estDecaissement ? transaction.getDebit() : transaction.getCredit();
        boolean montantModifie = updateRequestDto.montant() != null
                && updateRequestDto.montant().compareTo(montantActuel) != 0;
        boolean dateEmissionModifiee = updateRequestDto.dateEmission() != null
                && !updateRequestDto.dateEmission().equals(transaction.getDateEmission());

        Rapprochement rapprochement = transaction.getRapprochement();
        TransactionSyncHandler handler = transaction.getReferent() != null
                ? syncHandlerRegistry.get(transaction.getTransactionSource()) : null;
        verifierModificationAutorisee(rapprochement, handler, montantModifie, dateEmissionModifiee);

        BigDecimal nouveauMontant = montantActuel;
        if (montantModifie) {
            if (updateRequestDto.montant().stripTrailingZeros().scale() > 2) {
                throw new ValidationException("Le montant ne peut pas avoir plus de deux décimales.");
            }
            nouveauMontant = updateRequestDto.montant().setScale(2, RoundingMode.HALF_UP);
        }

        // Le sens (quel côté est non nul) ne change jamais après validation, donc le côté qui portait la TVA reste le
        // même ; TvaResolver refait la même conversion/les mêmes bornes qu'à la validation initiale, sur le montant
        // (éventuellement nouveau) de la transaction, jamais un montant de TVA fourni tel quel par le client.
        BigDecimal tvaResolue = TvaResolver.resoudre(nouveauMontant, updateRequestDto.tauxTva(), updateRequestDto.montantTva());

        BigDecimal ancienneTva = estDecaissement ? transaction.getTvaDeductible() : transaction.getTvaCollectee();
        boolean tvaModifiee = ancienneTva == null || ancienneTva.compareTo(tvaResolue) != 0;

        transaction.setDateValeur(updateRequestDto.dateValeur());
        transaction.setDateOperations(updateRequestDto.dateOperation());
        transaction.setLibelle(updateRequestDto.libelle());
        transaction.setObservation(updateRequestDto.observation());
        if (dateEmissionModifiee) {
            transaction.setDateEmission(updateRequestDto.dateEmission());
        }
        if (estDecaissement) {
            transaction.setDebit(nouveauMontant);
            transaction.setTvaDeductible(tvaResolue);
            transaction.setTvaCollectee(BigDecimal.ZERO);
        } else {
            transaction.setCredit(nouveauMontant);
            transaction.setTvaCollectee(tvaResolue);
            transaction.setTvaDeductible(BigDecimal.ZERO);
        }

        Transaction saved = transactionRepository.save(transaction);

        // Propagation vers l'entité source (architecture.md, Règle 2) — dispatch via le registre
        // de TransactionSyncHandler, jamais un switch central. Un handler manquant (LCN legacy,
        // CAUTION, Importation — sources sans entité à synchroniser) ne fait rien, comme l'ancien
        // if-chain qui ne couvrait déjà pas ces valeurs.
        if (handler != null) {
            log.info("Transaction {} ID: {} mise à jour — synchronisation de l'entité source ID: {}",
                    saved.getTransactionSource(), saved.getId(), saved.getReferent());
            handler.sync(saved.getReferent(), saved.getDateValeur(), saved.getDateOperations(),
                    saved.getLibelle(), saved.getObservation());
            if (montantModifie || dateEmissionModifiee) {
                handler.syncMontant(saved.getReferent(), nouveauMontant,
                        dateEmissionModifiee ? saved.getDateEmission() : null,
                        Boolean.TRUE.equals(updateRequestDto.confirmerDepassement()));
            }
            handler.syncTva(saved.getReferent(), updateRequestDto.tauxTva(),
                    updateRequestDto.tauxTvaCalcul(), tvaModifiee);
        }

        // Un montant modifié change le solde du rapprochement : sur une clôture provisoire, la cascade des soldes
        // d'ouverture est refaite, comme à la validation d'une opération.
        if (montantModifie && rapprochement != null && rapprochement.getStatut() == StatutRapprochement.CLOTURE_PROVISOIRE) {
            soldeCascadeService.recalculerCascade(saved.getBanqueDePrelevement().getId());
        }

        // La date de valeur et le montant alimentent le calcul des agios : les agios qui portaient l'ancienne ou portent la
        // nouvelle date sont recalculés tout de suite ; un agios déjà payé n'est pas recalculé et est signalé.
        List<String> avertissements = List.of();
        if (montantModifie || !Objects.equals(ancienneDateValeur, saved.getDateValeur())) {
            avertissements = agiosOrchestrateurService.recalculerPeriodesDesDates(
                    saved.getBanqueDePrelevement(), Arrays.asList(ancienneDateValeur, saved.getDateValeur()));
        }

        return transactionMapper.toDto(saved).avecAvertissements(avertissements);
    }

    /**
     * Garde-fous d'une modification de montant ou de date d'émission : refusée sur un rapprochement clôturé
     * définitivement, et sur la date d'émission des sources où elle reprend la date d'échéance contractuelle.
     */
    private void verifierModificationAutorisee(Rapprochement rapprochement, TransactionSyncHandler handler,
                                               boolean montantModifie, boolean dateEmissionModifiee) {
        if ((montantModifie || dateEmissionModifiee) && rapprochement != null
                && rapprochement.getStatut() == StatutRapprochement.CLOTURE_DEFINITIVE) {
            throw new ValidationException("Le montant et la date d'émission ne sont plus modifiables : le rapprochement de cette "
                    + "transaction est clôturé définitivement. Seuls les dates, le libellé, l'observation et la TVA peuvent l'être.");
        }
        if (dateEmissionModifiee && handler != null && !handler.dateEmissionEditable()) {
            throw new ValidationException("La date d'émission de cette opération est sa date d'échéance contractuelle : "
                    + "elle n'est pas modifiable depuis la transaction.");
        }
    }

    /**
     * Compute live balance of a banque.
     */
    @Override
    @Transactional(readOnly = true)
    public BigDecimal computeBalance(Long banqueId) {
        return transactionRepository
                .computeBalance(banqueId);
    }

    @Override
    @Transactional(readOnly = true)
    public BigDecimal computeBalanceAt(Long banqueId, java.time.LocalDate date) {
        return transactionRepository.computeBalanceAt(banqueId, java.time.YearMonth.from(date), date);
    }

    /**
     * Count pending (unconfirmed) transactions.
     */
    @Override
    @Transactional(readOnly = true)
    public long countPendingTransactions(Long banqueId) {
        return transactionRepository.countPendingByBanque(banqueId);
    }

    @Override
    @Transactional(readOnly = true)
    public Map<Long, BigDecimal> computeBalancesForBanks(List<Long> bankIds) {
        if (bankIds == null || bankIds.isEmpty()) {
            return Collections.emptyMap();
        }

        // Fetches List<Object[]> where [0] is BankId and [1] is Calculated Balance
        List<Object[]> results = transactionRepository.findBalancesByBankIds(bankIds);

        return results.stream()
                .collect(Collectors.toMap(
                        row -> (Long) row[0],
                        row -> (BigDecimal) row[1],
                        (existing, replacement) -> existing
                ));
    }

    // ── Façade pour le domaine Rapprochement ────────────────────────────────────────────────

    @Override
    @Transactional(readOnly = true)
    public Page<TransactionResponseDto> searchTransactionsForRapprochement(Long rapprochementId, TransactionSearchDto searchDto, Pageable pageable) {
        List<Specification<Transaction>> specs = new ArrayList<>();
        specs.add(hasRapprochementId(rapprochementId));

        if (searchDto.libelle() != null && !searchDto.libelle().isEmpty()) {
            specs.add(libelleContains(searchDto.libelle()));
        }
        if (searchDto.observation() != null && !searchDto.observation().isEmpty()) {
            specs.add(observationContains(searchDto.observation()));
        }
        if (searchDto.montant() != null) {
            specs.add(hasMontant(searchDto.montant()));
        }
        if (searchDto.dateEmissionDebut() != null || searchDto.dateEmissionFin() != null) {
            specs.add(hasDateEmissionBetween(searchDto.dateEmissionDebut(), searchDto.dateEmissionFin()));
        }
        if (searchDto.dateOperationDebut() != null || searchDto.dateOperationFin() != null) {
            specs.add(hasDateOperationBetween(searchDto.dateOperationDebut(), searchDto.dateOperationFin()));
        }
        if (searchDto.dateValeurDebut() != null || searchDto.dateValeurFin() != null) {
            specs.add(hasDateValeurBetween(searchDto.dateValeurDebut(), searchDto.dateValeurFin()));
        }
        if (searchDto.transactionSources() != null && !searchDto.transactionSources().isEmpty()) {
            specs.add(hasTransactionSources(searchDto.transactionSources()));
        }

        return transactionRepository
                .findAll(withFilters(specs), pageable)
                .map(transactionMapper::toDto);
    }

    @Override
    @Transactional(readOnly = true)
    public long countByRapprochementId(Long rapprochementId) {
        return transactionRepository.countByRapprochementId(rapprochementId);
    }

    @Override
    @Transactional(readOnly = true)
    public TransactionAggregatesDto computeAggregatesForRapprochement(Long rapprochementId) {
        List<Object[]> rows = transactionRepository.computeAggregatesForRapprochement(rapprochementId);
        return rows.isEmpty() ? TransactionAggregatesDto.EMPTY : TransactionAggregatesDto.fromRow(rows.get(0));
    }

    @Override
    @Transactional(readOnly = true)
    public Map<Long, TransactionAggregatesDto> computeAggregatesByRapprochementIds(List<Long> rapprochementIds) {
        if (rapprochementIds == null || rapprochementIds.isEmpty()) {
            return Collections.emptyMap();
        }
        return transactionRepository.computeAggregatesByRapprochementIds(rapprochementIds).stream()
                .collect(Collectors.toMap(
                        row -> (Long) row[0],
                        row -> new TransactionAggregatesDto(
                                (BigDecimal) row[1], (BigDecimal) row[2], (BigDecimal) row[3], (BigDecimal) row[4])
                ));
    }

    // ── Private helpers ──────────────────────────────────────────────────────────────────────

    private Pageable defaultSort(Pageable pageable) {
        return pageable.getSort().isSorted()
                ? pageable
                : PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), Sort.by(Sort.Direction.ASC, "id"));
    }

    // ── Export PDF ───────────────────────────────────────────────────────────────────────────

    /**
     * Résumé texte des filtres appliqués. Le nom de la banque est lu depuis la première ligne du
     * résultat (déjà dénormalisé sur {@link TransactionResponseDto}) plutôt que via une nouvelle
     * dépendance vers le domaine Banque — {@code BanqueServiceImpl} dépend déjà de
     * {@code ITransactionService}, une dépendance inverse créerait un cycle.
     */
    private List<String> buildFilterSummary(TransactionSearchDto dto, List<TransactionResponseDto> transactions) {
        List<String> lines = new ArrayList<>();
        if (dto == null) return lines;

        if (dto.libelle() != null && !dto.libelle().isBlank()) {
            lines.add("Libellé : " + dto.libelle());
        }
        if (dto.banqueId() != null) {
            String banqueNom = transactions.stream()
                    .map(TransactionResponseDto::banqueDePrelevementNom)
                    .filter(Objects::nonNull)
                    .findFirst()
                    .orElse("ID " + dto.banqueId());
            lines.add("Banque : " + banqueNom);
        }
        if (dto.transactionSources() != null && !dto.transactionSources().isEmpty()) {
            lines.add("Sources : " + dto.transactionSources().stream()
                    .map(Enum::name)
                    .collect(Collectors.joining(", ")));
        }
        if (dto.statutRapprochement() != null) {
            lines.add("Statut rapprochement : " + libelleStatut(dto.statutRapprochement()));
        }
        if (dto.montant() != null) {
            lines.add("Montant : " + MontantFormatter.format(dto.montant()));
        }
        if (dto.dateEmissionDebut() != null) {
            lines.add("Date émission min : " + dto.dateEmissionDebut().format(DATE_FMT));
        }
        if (dto.dateEmissionFin() != null) {
            lines.add("Date émission max : " + dto.dateEmissionFin().format(DATE_FMT));
        }
        if (dto.dateOperationDebut() != null) {
            lines.add("Date opération min : " + dto.dateOperationDebut().format(DATE_FMT));
        }
        if (dto.dateOperationFin() != null) {
            lines.add("Date opération max : " + dto.dateOperationFin().format(DATE_FMT));
        }
        if (dto.dateValeurDebut() != null) {
            lines.add("Date valeur min : " + dto.dateValeurDebut().format(DATE_FMT));
        }
        if (dto.dateValeurFin() != null) {
            lines.add("Date valeur max : " + dto.dateValeurFin().format(DATE_FMT));
        }
        return lines;
    }

}
