package staport.finance.gBanque.operationErrone.services;

import staport.finance.gBanque.reports.export.TableauExportService;
import staport.finance.gBanque.reports.export.TableauExport;
import staport.finance.gBanque.reports.export.FormatExport;
import staport.finance.gBanque.reports.export.ColonneExport;
import staport.finance.gBanque.reports.charte.Charte.Ton;
import staport.finance.gBanque.transactions.service.GardeLienTransactionService;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import staport.finance.gBanque.Bank.entities.Banque;
import staport.finance.gBanque.Bank.services.IBanqueService;
import staport.finance.gBanque.audit.AuditOperation;
import staport.finance.gBanque.audit.AuditableAction;
import staport.finance.gBanque.exception.customExceptions.ResourceNotFoundException;
import staport.finance.gBanque.exception.customExceptions.ValidationException;
import staport.finance.gBanque.operationErrone.dtos.*;
import staport.finance.gBanque.operationErrone.entities.OperationErrone;
import staport.finance.gBanque.operationErrone.mappers.OperationErroneMapper;
import staport.finance.gBanque.operationErrone.repositories.OperationErroneRepository;
import staport.finance.gBanque.operationErrone.specs.OperationErroneSpec;
import staport.finance.gBanque.prefinancement.enums.Status;
import staport.finance.gBanque.transactions.enums.TransactionSource;
import staport.finance.gBanque.reports.utils.MontantFormatter;

import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Implémentation du service Opérations Erronées.
 *
 * <p>Encapsulation des domaines (architecture.md) : la résolution de la {@link Banque} passe
 * exclusivement par {@link IBanqueService} — jamais par injection directe de
 * {@code BanqueRepository}.
 *
 * <p>Suppression bloquée si déjà PAYE (règle transversale, {@code conventions/architecture.md},
 * "Règle 5") — {@code deleteOperationErrone} lève {@link ValidationException} dans ce cas.
 */
@Service
public class OperationErroneServiceImpl implements IOperationErroneService {

    private static final Logger log = LoggerFactory.getLogger(OperationErroneServiceImpl.class);
    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final GardeLienTransactionService gardeLienTransaction;
    private final OperationErroneRepository operationErroneRepository;
    private final IBanqueService banqueService;
    private final OperationErroneMapper operationErroneMapper;
    private final TableauExportService tableauExportService;

    public OperationErroneServiceImpl(OperationErroneRepository operationErroneRepository,
                                       IBanqueService banqueService,
                                       OperationErroneMapper operationErroneMapper,
                                       TableauExportService tableauExportService,
            GardeLienTransactionService gardeLienTransaction) {
        this.gardeLienTransaction = gardeLienTransaction;
        this.operationErroneRepository = operationErroneRepository;
        this.banqueService = banqueService;
        this.operationErroneMapper = operationErroneMapper;
        this.tableauExportService = tableauExportService;
    }

    @Override
    @Transactional
    @AuditableAction(operation = AuditOperation.CREATE, entity = OperationErrone.class)
    public OperationErroneResponseDto createOperationErrone(OperationErroneRequestDto requestDto) {
        log.info("Création d'une opération erronée - Banque ID: {}, Libellé: '{}', Montant: {}, Motif: {}",
                requestDto.banqueId(), requestDto.libelle(), requestDto.montant(), requestDto.motif());

        Banque banque = banqueService.findOrThrow(requestDto.banqueId());

        OperationErrone operationErrone = operationErroneMapper.toEntity(requestDto, banque);
        OperationErrone saved = operationErroneRepository.save(operationErrone);

        log.info("Opération erronée créée avec succès - ID: {}, Statut: {}, Motif: {}",
                saved.getId(), saved.getStatus(), saved.getMotif());
        return operationErroneMapper.toResponseDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public OperationErroneResponseDto getById(Long id) {
        log.info("Récupération de l'opération erronée avec l'ID: {}", id);

        OperationErrone operationErrone = operationErroneRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Opération erronée non trouvée avec l'ID: " + id));

        return operationErroneMapper.toResponseDto(operationErrone);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<OperationErroneResponseDto> searchOperationErrone(OperationErroneSearchDto searchDto, Pageable pageable) {
        log.info("Recherche d'opérations erronées - Critères: {}, Page: {}, Taille: {}",
                searchDto, pageable.getPageNumber(), pageable.getPageSize());

        Page<OperationErroneResponseDto> result = operationErroneRepository.findAll(
                        OperationErroneSpec.buildSpecification(searchDto), pageable)
                .map(operationErroneMapper::toResponseDto);

        log.info("Recherche terminée - {} opération(s) erronée(s) trouvée(s) sur {} au total",
                result.getNumberOfElements(), result.getTotalElements());
        return result;
    }

    @Override
    @Transactional
    @AuditableAction(operation = AuditOperation.UPDATE, entity = OperationErrone.class)
    public OperationErroneResponseDto updateOperationErrone(Long id, OperationErroneRequestDto requestDto) {
        log.info("Mise à jour de l'opération erronée ID: {} - Nouveau libellé: '{}', Motif: {}",
                id, requestDto.libelle(), requestDto.motif());

        OperationErrone operationErrone = operationErroneRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Opération erronée non trouvée avec l'ID: " + id));

        Banque banque = banqueService.findOrThrow(requestDto.banqueId());

        operationErrone.setLibelle(requestDto.libelle());
        operationErrone.setMontant(requestDto.montant());
        operationErrone.setBanque(banque);
        operationErrone.setDateEmission(requestDto.dateEmission());
        operationErrone.setMotif(requestDto.motif());

        OperationErrone updated = operationErroneRepository.save(operationErrone);
        log.info("Opération erronée ID: {} mise à jour avec succès", id);
        return operationErroneMapper.toResponseDto(updated);
    }

    @Override
    @Transactional
    @AuditableAction(operation = AuditOperation.DELETE, entity = OperationErrone.class)
    public void deleteOperationErrone(Long id) {
        log.info("Suppression de l'opération erronée avec l'ID: {}", id);

        OperationErrone operationErrone = operationErroneRepository.findById(id)
                .orElseThrow(() -> {
                    log.warn("Opération erronée non trouvée avec l'ID: {}", id);
                    return new ResourceNotFoundException("Opération erronée non trouvée avec l'ID: " + id);
                });

        if (operationErrone.getStatus() != Status.PREVU) {
            log.warn("Tentative de suppression d'une opération erronée déjà réglée — id: {}", id);
            throw new ValidationException("L'opération erronée id: " + id + " est déjà réglée et ne peut plus être supprimée.");
        }

        // GBAN-42 : jamais de suppression d'une opération déjà liée à une transaction de rapprochement.
        gardeLienTransaction.exigerSansTransaction(Set.of(TransactionSource.OPERATION_ERRONE), id);
        operationErroneRepository.deleteById(id);
        log.info("Opération erronée ID: {} supprimée avec succès", id);
    }

    // ── Export PDF / Excel ────────────────────────────────────────────────────

    /** Colonnes exportables, dans l'ordre de la liste ; clés alignées sur le catalogue du frontend. */
    static final List<ColonneExport<OperationErrone>> COLONNES_EXPORT = List.of(
            ColonneExport.texte("libelle", "Libellé", 14f, OperationErrone::getLibelle),
            ColonneExport.texte("banque", "Banque", 10f, x -> x.getBanque() != null ? x.getBanque().getNom() : null),
            ColonneExport.texte("motif", "Motif", 10f, x -> x.getMotif() != null ? libelleMotif(x.getMotif()) : null),
            ColonneExport.montant("montant", "Montant (MAD)", 10f, OperationErrone::getMontant),
            ColonneExport.date("dateEmission", "Date d'émission", 8f, OperationErrone::getDateEmission),
            ColonneExport.date("dateOperation", "Date d'opération", 8f, OperationErrone::getDateOperation),
            ColonneExport.date("dateValeur", "Date de valeur", 8f, OperationErrone::getDateValeur),
            ColonneExport.texte("observation", "Observation", 12f, OperationErrone::getObservation),
            ColonneExport.statut("statut", "Statut", 7f, x -> x.getStatus() == null ? null : x.getStatus() == Status.PAYE ? "Payée" : "Prévue",
                    x -> x.getStatus() == Status.PAYE ? Ton.VERT : Ton.ROUGE));

    /**
     * Exporte, en PDF ou en Excel, toutes les lignes correspondant aux critères de la liste (sans
     * pagination), avec les colonnes demandées ({@code null} : toutes).
     */
    @Override
    @Transactional(readOnly = true)
    public byte[] exporter(OperationErroneSearchDto searchDto, FormatExport format, List<String> colonnes) {
        log.info("Export {} des opérations erronées — critères: {}, colonnes: {}", format, searchDto, colonnes);
        List<OperationErrone> lignes = operationErroneRepository.findAll(OperationErroneSpec.buildSpecification(searchDto),
                Sort.by(Sort.Direction.DESC, "dateEmission").and(Sort.by("id")));
        TableauExport<OperationErrone> export = new TableauExport<>("État des Opérations erronées", "Opérations erronées", "opération(s) erronée(s)",
                buildFilterSummary(searchDto), lignes);
        return tableauExportService.exporter(format, export, TableauExportService.selectionner(COLONNES_EXPORT, colonnes));
    }

    /** Libellé lisible d'un motif — même règle de formatage que le frontend (`formatMotifLabel`). */
    private static String libelleMotif(TransactionSource motif) {
        if (motif == null) return "—";
        String[] mots = motif.name().replace('_', ' ').toLowerCase(Locale.FRANCE).split(" ");
        StringBuilder sb = new StringBuilder();
        for (String mot : mots) {
            if (mot.isEmpty()) continue;
            if (sb.length() > 0) sb.append(' ');
            sb.append(Character.toUpperCase(mot.charAt(0))).append(mot.substring(1));
        }
        return sb.toString();
    }

    private List<String> buildFilterSummary(OperationErroneSearchDto dto) {
        List<String> lines = new ArrayList<>();
        if (dto == null) return lines;

        if (dto.banqueId() != null) {
            try {
                lines.add("Banque : " + banqueService.findOrThrow(dto.banqueId()).getNom());
            } catch (ResourceNotFoundException e) {
                log.debug("Banque id={} introuvable pour le résumé de filtre export — ignorée", dto.banqueId());
            }
        }
        if (dto.libelle() != null && !dto.libelle().isBlank())
            lines.add("Libellé : " + dto.libelle());
        if (dto.montant() != null)
            lines.add("Montant : " + MontantFormatter.format(dto.montant()) + " MAD");
        if (dto.status() != null)
            lines.add("Statut : " + (dto.status() == Status.PAYE ? "Payée" : "Prévue"));
        if (dto.motif() != null)
            lines.add("Motif : " + libelleMotif(dto.motif()));
        if (dto.dateEmissionDebut() != null)
            lines.add("Date émission min : " + dto.dateEmissionDebut().format(DATE_FMT));
        if (dto.dateEmissionFin() != null)
            lines.add("Date émission max : " + dto.dateEmissionFin().format(DATE_FMT));
        if (dto.dateOperationDebut() != null)
            lines.add("Date opération min : " + dto.dateOperationDebut().format(DATE_FMT));
        if (dto.dateOperationFin() != null)
            lines.add("Date opération max : " + dto.dateOperationFin().format(DATE_FMT));
        if (dto.dateValeurDebut() != null)
            lines.add("Date valeur min : " + dto.dateValeurDebut().format(DATE_FMT));
        if (dto.dateValeurFin() != null)
            lines.add("Date valeur max : " + dto.dateValeurFin().format(DATE_FMT));

        return lines;
    }
}
