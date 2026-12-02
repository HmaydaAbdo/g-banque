package staport.finance.gBanque.restitution.service;

import staport.finance.gBanque.reports.export.TableauExportService;
import staport.finance.gBanque.reports.export.TableauExport;
import staport.finance.gBanque.reports.export.FormatExport;
import staport.finance.gBanque.reports.export.ColonneExport;
import staport.finance.gBanque.reports.charte.Charte.Ton;
import staport.finance.gBanque.transactions.service.GardeLienTransactionService;
import java.util.Set;
import staport.finance.gBanque.transactions.enums.TransactionSource;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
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
import staport.finance.gBanque.prefinancement.enums.Status;
import staport.finance.gBanque.restitution.dtos.RestitutionRequestDto;
import staport.finance.gBanque.restitution.dtos.RestitutionResponseDto;
import staport.finance.gBanque.restitution.dtos.RestitutionSearchDto;
import staport.finance.gBanque.restitution.entities.Restitution;
import staport.finance.gBanque.restitution.mapper.RestitutionMapper;
import staport.finance.gBanque.restitution.repository.RestitutionRepository;
import staport.finance.gBanque.restitution.specs.RestitutionSpec;
import staport.finance.gBanque.reports.utils.MontantFormatter;

import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * Implémentation du service Restitution.
 *
 * <p>Encapsulation des domaines (architecture.md) : la résolution de la {@link Banque} passe
 * exclusivement par {@link IBanqueService} — jamais par injection directe de
 * {@code BanqueRepository}.
 *
 * <p>Suppression bloquée si déjà PAYE (précisé par HMAYDA le 14/07/2026 : une restitution réglée ne
 * peut plus être supprimée, même règle qu'Impayées/Impôts et Taxes) — {@code deleteRestitution} lève
 * {@link ValidationException} dans ce cas.
 */
@Service
public class RestitutionServiceImpl implements IRestitutionService {

    private static final Logger log = LogManager.getLogger(RestitutionServiceImpl.class);
    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final GardeLienTransactionService gardeLienTransaction;
    private final RestitutionRepository restitutionRepository;
    private final IBanqueService banqueService;
    private final RestitutionMapper restitutionMapper;
    private final TableauExportService tableauExportService;

    public RestitutionServiceImpl(RestitutionRepository restitutionRepository, IBanqueService banqueService,
                                   RestitutionMapper restitutionMapper, TableauExportService tableauExportService,
            GardeLienTransactionService gardeLienTransaction) {
        this.gardeLienTransaction = gardeLienTransaction;
        this.restitutionRepository = restitutionRepository;
        this.banqueService = banqueService;
        this.restitutionMapper = restitutionMapper;
        this.tableauExportService = tableauExportService;
    }

    @Override
    @Transactional
    @AuditableAction(operation = AuditOperation.CREATE, entity = Restitution.class)
    public RestitutionResponseDto createRestitution(RestitutionRequestDto requestDto) {
        log.info("Début de création d'une restitution avec les données suivantes: {}", requestDto);

        Banque banque = banqueService.findOrThrow(requestDto.banqueId());

        Restitution restitution = restitutionMapper.toEntity(requestDto, banque);
        restitutionRepository.save(restitution);

        log.info("Restitution créée avec succès avec l'id={}", restitution.getId());
        return restitutionMapper.toResponseDto(restitution);
    }

    @Override
    @Transactional(readOnly = true)
    public RestitutionResponseDto getById(Long id) {
        log.info("Récupération de la restitution avec l'id={}", id);

        Restitution restitution = restitutionRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Restitution introuvable avec l'id: " + id));

        log.info("Restitution récupérée avec succès: id={}", id);
        return restitutionMapper.toResponseDto(restitution);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<RestitutionResponseDto> searchRestitutions(RestitutionSearchDto searchDto, Pageable pageable) {
        log.info("Recherche de restitutions avec les critères: {}", searchDto);

        Page<RestitutionResponseDto> result = restitutionRepository.findAll(
                        RestitutionSpec.buildSpecification(searchDto),
                        pageable
                )
                .map(restitutionMapper::toResponseDto);

        log.info("Recherche terminée: {} restitutions trouvées", result.getTotalElements());
        return result;
    }

    @Override
    @Transactional
    @AuditableAction(operation = AuditOperation.UPDATE, entity = Restitution.class)
    public RestitutionResponseDto updateRestitution(Long id, RestitutionRequestDto requestDto) {
        log.info("Début de mise à jour de la restitution id={} avec les données: {}", id, requestDto);

        Restitution restitution = restitutionRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Restitution introuvable avec l'id: " + id));

        Banque banque = banqueService.findOrThrow(requestDto.banqueId());

        restitution.setLibelle(requestDto.libelle());
        restitution.setObservation(requestDto.observation());
        restitution.setMontant(requestDto.montant());
        restitution.setBanque(banque);
        restitution.setDateEmission(requestDto.dateEmission());

        restitutionRepository.save(restitution);
        log.info("Restitution mise à jour avec succès: id={}", restitution.getId());
        return restitutionMapper.toResponseDto(restitution);
    }

    @Override
    @Transactional
    @AuditableAction(operation = AuditOperation.DELETE, entity = Restitution.class)
    public void deleteRestitution(Long id) {
        log.info("Début de suppression de la restitution avec l'id={}", id);

        Restitution restitution = restitutionRepository.findById(id)
                .orElseThrow(() -> {
                    log.warn("Restitution introuvable avec l'id={}", id);
                    return new ResourceNotFoundException("Restitution introuvable avec l'id: " + id);
                });

        if (restitution.getStatus() != Status.PREVU) {
            log.warn("Tentative de suppression d'une restitution déjà réglée — id={}", id);
            throw new ValidationException("La restitution id: " + id + " est déjà réglée et ne peut plus être supprimée.");
        }

        // GBAN-42 : jamais de suppression d'une opération déjà liée à une transaction de rapprochement.
        gardeLienTransaction.exigerSansTransaction(Set.of(TransactionSource.RESTITUTION), id);
        restitutionRepository.deleteById(id);
        log.info("Restitution supprimée avec succès: id={}", id);
    }

    // ── Export PDF / Excel ────────────────────────────────────────────────────

    /** Colonnes exportables, dans l'ordre de la liste ; clés alignées sur le catalogue du frontend. */
    static final List<ColonneExport<Restitution>> COLONNES_EXPORT = List.of(
            ColonneExport.texte("libelle", "Libellé", 14f, Restitution::getLibelle),
            ColonneExport.texte("banque", "Banque", 10f, x -> x.getBanque() != null ? x.getBanque().getNom() : null),
            ColonneExport.montant("montant", "Montant (MAD)", 10f, Restitution::getMontant),
            ColonneExport.date("dateEmission", "Date d'émission", 8f, Restitution::getDateEmission),
            ColonneExport.date("dateOperation", "Date d'opération", 8f, Restitution::getDateOperation),
            ColonneExport.date("dateValeur", "Date de valeur", 8f, Restitution::getDateValeur),
            ColonneExport.texte("observation", "Observation", 12f, Restitution::getObservation),
            ColonneExport.statut("statut", "Statut", 7f, x -> x.getStatus() == null ? null : x.getStatus() == Status.PAYE ? "Payée" : "Prévue",
                    x -> x.getStatus() == Status.PAYE ? Ton.VERT : Ton.ROUGE));

    /**
     * Exporte, en PDF ou en Excel, toutes les lignes correspondant aux critères de la liste (sans
     * pagination), avec les colonnes demandées ({@code null} : toutes).
     */
    @Override
    @Transactional(readOnly = true)
    public byte[] exporter(RestitutionSearchDto searchDto, FormatExport format, List<String> colonnes) {
        log.info("Export {} des restitutions — critères: {}, colonnes: {}", format, searchDto, colonnes);
        List<Restitution> lignes = restitutionRepository.findAll(RestitutionSpec.buildSpecification(searchDto),
                Sort.by(Sort.Direction.DESC, "dateEmission").and(Sort.by("id")));
        TableauExport<Restitution> export = new TableauExport<>("État des Restitutions", "Restitutions", "restitution(s)",
                buildFilterSummary(searchDto), lignes);
        return tableauExportService.exporter(format, export, TableauExportService.selectionner(COLONNES_EXPORT, colonnes));
    }

    private List<String> buildFilterSummary(RestitutionSearchDto dto) {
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
