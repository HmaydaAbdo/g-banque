package staport.finance.gBanque.cmt.services;

import staport.finance.gBanque.reports.export.TableauExportService;
import staport.finance.gBanque.reports.export.TableauExport;
import staport.finance.gBanque.reports.export.FormatExport;
import staport.finance.gBanque.reports.export.ColonneExport;
import staport.finance.gBanque.reports.charte.Charte.Ton;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import staport.finance.gBanque.Bank.entities.Banque;
import staport.finance.gBanque.Bank.services.IBanqueService;
import staport.finance.gBanque.audit.AuditOperation;
import staport.finance.gBanque.audit.AuditableAction;
import staport.finance.gBanque.cmt.dtos.*;
import staport.finance.gBanque.cmt.echeances.enums.StatutEcheanceCMT;
import staport.finance.gBanque.cmt.echeances.services.interfaces.IEcheanceCMTService;
import staport.finance.gBanque.cmt.entities.CreditMoyenTerme;
import staport.finance.gBanque.cmt.mappers.CreditMoyenTermeMapper;
import staport.finance.gBanque.cmt.repositories.CreditMoyenTermeRepository;
import staport.finance.gBanque.cmt.specifications.CreditMoyenTermeSpecification;
import staport.finance.gBanque.exception.customExceptions.ResourceNotFoundException;
import staport.finance.gBanque.exception.customExceptions.ValidationException;
import staport.finance.gBanque.reports.utils.MontantFormatter;

import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * Service pour la gestion des crédits à moyen terme (CMT).
 */
@Service
@Transactional(readOnly = true)
public class CreditMoyenTermeService {

    private static final Logger log = LoggerFactory.getLogger(CreditMoyenTermeService.class);
    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final CreditMoyenTermeRepository creditMoyenTermeRepository;
    private final IBanqueService banqueService;
    private final CreditMoyenTermeMapper creditMoyenTermeMapper;
    private final IEcheanceCMTService echeanceCmtService;
    private final TableauExportService tableauExportService;

    public CreditMoyenTermeService(CreditMoyenTermeRepository creditMoyenTermeRepository,
                                   IBanqueService banqueService,
                                   CreditMoyenTermeMapper creditMoyenTermeMapper,
                                   IEcheanceCMTService echeanceCmtService,
                                   TableauExportService tableauExportService) {
        this.creditMoyenTermeRepository = creditMoyenTermeRepository;
        this.banqueService = banqueService;
        this.creditMoyenTermeMapper = creditMoyenTermeMapper;
        this.echeanceCmtService = echeanceCmtService;
        this.tableauExportService = tableauExportService;
    }

    @Transactional
    @AuditableAction(operation = AuditOperation.CREATE, entity = CreditMoyenTerme.class)
    public CreditMoyenTermeResponseDto create(CreditMoyenTermeRequestDto requestDto) {
        log.info("Création d'un crédit CMT — banqueId: {}", requestDto.banqueId());

        Banque banque = banqueService.findOrThrow(requestDto.banqueId());

        CreditMoyenTerme credit = creditMoyenTermeMapper.toEntity(requestDto, banque);
        CreditMoyenTerme savedCredit = creditMoyenTermeRepository.save(credit);

        echeanceCmtService.generateEcheances(savedCredit);
        log.info("Crédit CMT créé — ID: {}", savedCredit.getId());

        return creditMoyenTermeMapper.toResponseDto(savedCredit);
    }

    @Transactional(readOnly = true)
    public CreditMoyenTermeResponseDto findById(Long id) {
        return creditMoyenTermeMapper.toResponseDto(findOrThrow(id));
    }

    /**
     * Résout l'entité par son ID ou lève une exception.
     * Point d'entrée public du domaine {@code cmt} pour les autres modules
     * (ex. {@code ValidationController}, cf. Bounded Context — architecture.md).
     */
    @Transactional(readOnly = true)
    public CreditMoyenTerme findOrThrow(Long id) {
        return creditMoyenTermeRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Credit moyen terme introuvable avec l'ID : " + id));
    }

    @Transactional(readOnly = true)
    public Page<CreditMoyenTermeResponseDto> searchActiveCredits(CreditMoyenTermeSearchDto searchDto, Pageable pageable) {
        Specification<CreditMoyenTerme> statusSpec = CreditMoyenTermeSpecification.getActiveCredits();
        Specification<CreditMoyenTerme> searchSpec = CreditMoyenTermeSpecification.searchByCriteria(searchDto);

        return creditMoyenTermeRepository
                .findAll(Specification.where(statusSpec).and(searchSpec), defaultSort(pageable))
                .map(creditMoyenTermeMapper::toResponseDto);
    }

    @Transactional(readOnly = true)
    public Page<CreditMoyenTermeResponseDto> searchPendingClosureCredits(CreditMoyenTermeSearchDto searchDto, Pageable pageable) {
        Specification<CreditMoyenTerme> statusSpec = CreditMoyenTermeSpecification.getPendingClosureCredits();
        Specification<CreditMoyenTerme> searchSpec = CreditMoyenTermeSpecification.searchByCriteria(searchDto);

        return creditMoyenTermeRepository
                .findAll(Specification.where(statusSpec).and(searchSpec), defaultSort(pageable))
                .map(creditMoyenTermeMapper::toResponseDto);
    }

    @Transactional(readOnly = true)
    public Page<CreditMoyenTermeResponseDto> searchArchivedCredits(CreditMoyenTermeSearchDto searchDto, Pageable pageable) {
        Specification<CreditMoyenTerme> statusSpec = CreditMoyenTermeSpecification.getArchivedCredits();
        Specification<CreditMoyenTerme> searchSpec = CreditMoyenTermeSpecification.searchByCriteria(searchDto);

        return creditMoyenTermeRepository
                .findAll(Specification.where(statusSpec).and(searchSpec), defaultSort(pageable))
                .map(creditMoyenTermeMapper::toResponseDto);
    }

    @Transactional
    @AuditableAction(operation = AuditOperation.UPDATE, entity = CreditMoyenTerme.class)
    public CreditMoyenTermeResponseDto update(Long id, CreditMoyenTermeRequestDto requestDto) {
        log.info("Mise à jour du crédit CMT — ID: {}", id);

        CreditMoyenTerme existingCredit = findOrThrow(id);
        Banque banque = banqueService.findOrThrow(requestDto.banqueId());

        creditMoyenTermeMapper.updateEntity(requestDto, existingCredit, banque);
        CreditMoyenTerme updatedCredit = creditMoyenTermeRepository.save(existingCredit);

        echeanceCmtService.regenerateEcheances(updatedCredit);
        log.info("Crédit CMT mis à jour — ID: {}", updatedCredit.getId());

        return creditMoyenTermeMapper.toResponseDto(updatedCredit);
    }

    /**
     * Supprime un crédit à moyen terme ainsi que toutes ses échéances associées.
     * La suppression est bloquée si le crédit contient des échéances déjà payées.
     *
     * @param id L'ID du crédit à supprimer
     * @return Un DTO de confirmation de suppression
     * @throws ResourceNotFoundException Si le crédit n'existe pas
     * @throws ValidationException Si le crédit contient des échéances payées
     */
    @Transactional
    @AuditableAction(operation = AuditOperation.DELETE, entity = CreditMoyenTerme.class)
    public DeleteResponseDto delete(Long id) {
        log.warn("Suppression du crédit CMT — ID: {}", id);

        CreditMoyenTerme credit = findOrThrow(id);

        if (echeanceCmtService.hasPaidEcheances(id)) {
            throw new ValidationException(
                    "Impossible de supprimer le crédit avec l'ID " + id +
                            " car certaines de ses échéances ont déjà été payées. " +
                            "Veuillez l'archiver au lieu de le supprimer.");
        }

        int echeancesDeleted = echeanceCmtService.deleteEcheancesByCreditMoyenTerme(credit);
        creditMoyenTermeRepository.delete(credit);

        log.info("Crédit CMT supprimé — ID: {}, {} échéance(s) supprimée(s)", id, echeancesDeleted);

        return new DeleteResponseDto("Credit moyen terme deleted successfully");
    }

    @Transactional
    @AuditableAction(operation = AuditOperation.UPDATE, entity = CreditMoyenTerme.class)
    public CreditMoyenTermeResponseDto markAsArchived(Long id) {
        log.info("Archivage du crédit CMT — ID: {}", id);

        CreditMoyenTerme credit = findOrThrow(id);

        if (credit.isCompleted()) {
            throw new ValidationException("Le crédit avec l'ID " + id + " est déjà archivé.");
        }

        boolean hasUnpaidInstallments = credit.getEcheanceCMTS().stream()
                .anyMatch(echeance -> echeance.getStatutPaiement() != StatutEcheanceCMT.PAYE);

        if (hasUnpaidInstallments) {
            throw new ValidationException("Le crédit ne peut être archivé que si toutes les échéances ont été payées.");
        }

        credit.setCompleted(true);
        CreditMoyenTerme updatedCredit = creditMoyenTermeRepository.save(credit);

        log.info("Crédit CMT archivé — ID: {}", id);
        return creditMoyenTermeMapper.toResponseDto(updatedCredit);
    }

    private Pageable defaultSort(Pageable pageable) {
        return pageable.getSort().isSorted() ? pageable : PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), Sort.by(Sort.Direction.ASC, "id"));
    }

    // ========================== EXPORT PDF ==========================

    /** Colonnes exportables des 3 listes de crédits ; clés alignées sur {@code CMT_COLONNES_EXPORT} du frontend. */
    static final List<ColonneExport<CreditMoyenTerme>> COLONNES_EXPORT = List.of(
            ColonneExport.texte("designation", "Désignation", 18f, CreditMoyenTerme::getDesignation),
            ColonneExport.texte("banque", "Banque", 11f, c -> c.getBanque() != null ? c.getBanque().getNom() : null),
            ColonneExport.montant("nominal", "Nominal (MAD)", 11f, CreditMoyenTerme::getNominal),
            ColonneExport.centre("taux", "Taux (%)", 7f, c -> c.getTaux() != null ? MontantFormatter.format(c.getTaux()) : null),
            ColonneExport.centre("duree", "Durée (mois)", 7f, c -> c.getDuree() != null ? String.valueOf(c.getDuree()) : null),
            ColonneExport.montant("echeance", "Échéance (MAD)", 10f, CreditMoyenTerme::getEcheance),
            ColonneExport.date("dateDebut", "Date de début", 8f, CreditMoyenTerme::getDateDebut),
            ColonneExport.statut("statut", "Statut", 8f, c -> c.isCompleted() ? "Terminé" : "En cours",
                    c -> c.isCompleted() ? Ton.VERT : Ton.ROUGE));

    /** Export PDF ou Excel des crédits actifs filtrés (mêmes critères que {@code GET /credits-cmt/actifs}). */
    @Transactional(readOnly = true)
    public byte[] exporterActifs(CreditMoyenTermeSearchDto searchDto, FormatExport format, List<String> colonnes) {
        return exporter("Crédits moyen terme actifs", CreditMoyenTermeSpecification.getActiveCredits(), searchDto, format, colonnes);
    }

    /** Export PDF ou Excel des crédits en attente de main levée filtrés. */
    @Transactional(readOnly = true)
    public byte[] exporterEnAttenteDeMainLevee(CreditMoyenTermeSearchDto searchDto, FormatExport format, List<String> colonnes) {
        return exporter("Crédits moyen terme en attente de main levée", CreditMoyenTermeSpecification.getPendingClosureCredits(),
                searchDto, format, colonnes);
    }

    /** Export PDF ou Excel des crédits archivés filtrés. */
    @Transactional(readOnly = true)
    public byte[] exporterArchives(CreditMoyenTermeSearchDto searchDto, FormatExport format, List<String> colonnes) {
        return exporter("Crédits moyen terme archivés", CreditMoyenTermeSpecification.getArchivedCredits(), searchDto, format, colonnes);
    }

    /** Toutes les lignes de la vue (sans pagination), avec les colonnes demandées ({@code null} : toutes). */
    private byte[] exporter(String titre, Specification<CreditMoyenTerme> statutSpec, CreditMoyenTermeSearchDto searchDto,
                            FormatExport format, List<String> colonnes) {
        log.info("Export {} « {} » — critères: {}, colonnes: {}", format, titre, searchDto, colonnes);
        List<CreditMoyenTerme> credits = creditMoyenTermeRepository.findAll(
                Specification.where(statutSpec).and(CreditMoyenTermeSpecification.searchByCriteria(searchDto)),
                Sort.by(Sort.Direction.ASC, "id"));
        TableauExport<CreditMoyenTerme> export = new TableauExport<>(titre, "Crédits moyen terme", "crédit(s)",
                buildFilterSummary(searchDto), credits);
        return tableauExportService.exporter(format, export, TableauExportService.selectionner(COLONNES_EXPORT, colonnes));
    }

    private List<String> buildFilterSummary(CreditMoyenTermeSearchDto dto) {
        List<String> lines = new ArrayList<>();
        if (dto == null) return lines;

        if (dto.designation() != null && !dto.designation().isBlank()) {
            lines.add("Désignation : " + dto.designation());
        }
        if (dto.banqueId() != null) {
            try {
                lines.add("Banque : " + banqueService.findOrThrow(dto.banqueId()).getNom());
            } catch (ResourceNotFoundException e) {
                log.debug("Banque id={} introuvable pour le résumé de filtre export — ignorée", dto.banqueId());
            }
        }
        if (dto.dateDebutMin() != null) {
            lines.add("Date début min : " + dto.dateDebutMin().format(DATE_FMT));
        }
        if (dto.dateDebutMax() != null) {
            lines.add("Date début max : " + dto.dateDebutMax().format(DATE_FMT));
        }
        return lines;
    }

}
