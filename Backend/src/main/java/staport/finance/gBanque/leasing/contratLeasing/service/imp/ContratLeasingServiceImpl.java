package staport.finance.gBanque.leasing.contratLeasing.service.imp;

import staport.finance.gBanque.reports.export.TableauExportService;
import staport.finance.gBanque.reports.export.TableauExport;
import staport.finance.gBanque.reports.export.FormatExport;
import staport.finance.gBanque.reports.export.ColonneExport;
import staport.finance.gBanque.reports.charte.Charte.Ton;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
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
import staport.finance.gBanque.exception.customExceptions.ResourceNotFoundException;
import staport.finance.gBanque.exception.customExceptions.ValidationException;
import staport.finance.gBanque.leasing.config.services.interfaces.ILeasingConfigService;
import staport.finance.gBanque.leasing.contratLeasing.dto.ContratLeasingPhaseRequestDTO;
import staport.finance.gBanque.leasing.contratLeasing.dto.ContratLeasingRequestDTO;
import staport.finance.gBanque.leasing.contratLeasing.dto.ContratLeasingResponseDTO;
import staport.finance.gBanque.leasing.contratLeasing.dto.ContratLeasingSearchDTO;
import staport.finance.gBanque.leasing.contratLeasing.entities.ContratLeasing;
import staport.finance.gBanque.leasing.contratLeasing.entities.ContratLeasingPhase;
import staport.finance.gBanque.leasing.contratLeasing.mapper.ContratLeasingMapper;
import staport.finance.gBanque.leasing.contratLeasing.repositories.ContratLeasingRepository;
import staport.finance.gBanque.leasing.contratLeasing.service.ContratLeasingService;
import staport.finance.gBanque.leasing.contratLeasing.specification.ContratLeasingSpecification;
import staport.finance.gBanque.leasing.echeancesLeasing.dto.MontantsContratLeasing;
import staport.finance.gBanque.leasing.echeancesLeasing.enums.StatutEcheanceLeasing;
import staport.finance.gBanque.leasing.echeancesLeasing.services.interfaces.IAvanceLeasingService;
import staport.finance.gBanque.leasing.echeancesLeasing.services.interfaces.IEcheanceLeasingService;
import staport.finance.gBanque.leasing.contratCadre.entities.ContratCadre;
import staport.finance.gBanque.leasing.contratCadre.services.IContratCadreService;
import staport.finance.gBanque.leasing.lesOrganismsLeasing.services.interfaces.OrganismeLeasingService;
import staport.finance.gBanque.reports.utils.MontantFormatter;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

@Service
public class ContratLeasingServiceImpl implements ContratLeasingService {

    private static final Logger log = LoggerFactory.getLogger(ContratLeasingServiceImpl.class);
    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final ContratLeasingRepository contratLeasingRepository;
    private final ContratLeasingMapper contratLeasingMapper;
    private final IBanqueService banqueService;
    private final IContratCadreService contratCadreService;
    private final IEcheanceLeasingService echeanceLeasingService;
    private final IAvanceLeasingService avanceLeasingService;
    private final ILeasingConfigService leasingConfigService;
    private final OrganismeLeasingService organismeLeasingService;
    private final TableauExportService tableauExportService;

    public ContratLeasingServiceImpl(IEcheanceLeasingService echeanceLeasingService,
                                     IAvanceLeasingService avanceLeasingService,
                                     ContratLeasingRepository contratLeasingRepository,
                                     ContratLeasingMapper contratLeasingMapper,
                                     IBanqueService banqueService,
                                     IContratCadreService contratCadreService,
                                     ILeasingConfigService leasingConfigService,
                                     OrganismeLeasingService organismeLeasingService,
                                     TableauExportService tableauExportService) {
        this.contratLeasingRepository = contratLeasingRepository;
        this.contratLeasingMapper = contratLeasingMapper;
        this.banqueService = banqueService;
        this.contratCadreService = contratCadreService;
        this.echeanceLeasingService = echeanceLeasingService;
        this.avanceLeasingService = avanceLeasingService;
        this.leasingConfigService = leasingConfigService;
        this.organismeLeasingService = organismeLeasingService;
        this.tableauExportService = tableauExportService;
    }

    // ── Méthode interne centralisée ──────────────────────────────────────────

    private ContratLeasing findContratOrThrow(Long id) {
        return contratLeasingRepository.findById(id)
                .orElseThrow(() -> {
                    log.warn("ContratLeasing non trouvé — ID : {}", id);
                    return new ResourceNotFoundException("ContratLeasing with ID " + id + " not found.");
                });
    }

    @Override
    @Transactional(readOnly = true)
    public ContratLeasing findOrThrow(Long id) {
        return findContratOrThrow(id);
    }

    // ── CRUD ─────────────────────────────────────────────────────────────────

    @Override
    @Transactional
    @AuditableAction(operation = AuditOperation.CREATE, entity = ContratLeasing.class)
    public ContratLeasingResponseDTO createContratLeasing(ContratLeasingRequestDTO requestDTO) {
        log.info("Création d'un contrat de leasing — type : {}, numéro : {}",
                requestDTO.typeContrat(), requestDTO.numeroContrat());

        validateTypeSpecificContratLeasingRequest(requestDTO);
        BigDecimal avance = resoudreAvance(requestDTO);

        Banque banque = banqueService.findOrThrow(requestDTO.banqueDePrelevementId());
        ContratCadre contratCadre = contratCadreService.resolveActif(requestDTO.organismeLeasingId());

        ContratLeasing contratLeasing = contratLeasingMapper.toEntity(requestDTO, banque);
        contratLeasing.setContratCadre(contratCadre);
        contratLeasing.setAvanceTTC(avance);
        setValeurResiduelleBasedOnType(contratLeasing, requestDTO.montantAchatTTC());

        ContratLeasing savedContrat = contratLeasingRepository.save(contratLeasing);
        log.info("Contrat de leasing créé — ID : {}", savedContrat.getId());

        echeanceLeasingService.generateEcheances(savedContrat);
        if (avance != null) {
            avanceLeasingService.rattacher(savedContrat.getId(), requestDTO.avanceMoyenPaiement());
        }

        return toDto(savedContrat);
    }

    @Override
    @Transactional(readOnly = true)
    public ContratLeasingResponseDTO getContratLeasingById(Long id) {
        ContratLeasing contrat = findContratOrThrow(id);
        log.debug("Contrat récupéré — numéro : {}", contrat.getNumeroContrat());
        ContratLeasingResponseDTO dto = toDto(contrat);
        return contrat.hasAvance() ? dto.withAvanceMoyenPaiement(avanceLeasingService.getAvance(id).moyenPaiement()) : dto;
    }

    @Override
    @Transactional
    @AuditableAction(operation = AuditOperation.UPDATE, entity = ContratLeasing.class)
    public ContratLeasingResponseDTO updateContratLeasing(Long id, ContratLeasingRequestDTO requestDTO) {
        log.info("Mise à jour du contrat de leasing — ID : {}", id);

        ContratLeasing existingContrat = findContratOrThrow(id);
        validateTypeSpecificContratLeasingRequest(requestDTO);

        // L'ancien moyen de paiement de l'avance est libéré (mention retirée) avant tout : le nouveau choix, qui peut
        // être le même, est ensuite contrôlé et rattaché à l'échéance n°1 régénérée.
        avanceLeasingService.liberer(existingContrat);
        BigDecimal avance = resoudreAvance(requestDTO);

        Banque banque = banqueService.findOrThrow(requestDTO.banqueDePrelevementId());
        ContratCadre contratCadre = contratCadreService.resolveActif(requestDTO.organismeLeasingId());

        contratLeasingMapper.updateEntityFromDto(requestDTO, existingContrat, banque);
        existingContrat.setContratCadre(contratCadre);
        existingContrat.setAvanceTTC(avance);
        setValeurResiduelleBasedOnType(existingContrat, existingContrat.getMontantAchatTTC());

        ContratLeasing updatedContrat = contratLeasingRepository.save(existingContrat);
        echeanceLeasingService.regenerateEcheances(updatedContrat);
        if (avance != null) {
            avanceLeasingService.rattacher(updatedContrat.getId(), requestDTO.avanceMoyenPaiement());
        }

        log.info("Contrat de leasing mis à jour — ID : {}", id);
        return toDto(updatedContrat);
    }

    @Override
    @Transactional
    @AuditableAction(operation = AuditOperation.DELETE, entity = ContratLeasing.class)
    public void deleteContratLeasing(Long id) {
        log.info("Suppression du contrat de leasing — ID : {}", id);

        ContratLeasing contrat = findContratOrThrow(id);

        boolean hasPaidEcheances = echeanceLeasingService.hasPaidEcheances(id);
        if (hasPaidEcheances) {
            log.warn("Suppression bloquée — contrat ID : {} contient des échéances payées", id);
            throw new ValidationException(
                    "Impossible de supprimer le contrat avec l'ID " + id +
                            " car il contient des échéances déjà payées. " +
                            "Veuillez le marquer comme inactif au lieu de le supprimer."
            );
        }

        avanceLeasingService.liberer(contrat);
        echeanceLeasingService.deleteEcheancesAndCommissionByContrat(contrat);
        contratLeasingRepository.deleteById(id);

        log.info("Contrat de leasing supprimé — ID : {}", id);
    }

    @Override
    @Transactional
    @AuditableAction(operation = AuditOperation.UPDATE, entity = ContratLeasing.class)
    public ContratLeasingResponseDTO markAsInactive(Long id) {
        log.info("Clôture du contrat de leasing — ID : {}", id);

        ContratLeasing contrat = findContratOrThrow(id);

        if (contrat.isCompleted()) {
            log.warn("Contrat ID : {} est déjà inactif", id);
            throw new ValidationException("Le contrat avec l'ID " + id + " est déjà inactif.");
        }

        boolean hasPendingInstallments = contrat.getEcheances().stream()
                .anyMatch(echeance -> echeance.getStatutPaiement() == StatutEcheanceLeasing.PREVU);

        if (hasPendingInstallments) {
            log.warn("Clôture bloquée — contrat ID : {} contient encore des échéances PREVU", id);
            throw new ValidationException("Le contrat ne peut être marqué comme inactif que si toutes les échéances ont été payées.");
        }

        contrat.setCompleted(true);
        ContratLeasing updatedContrat = contratLeasingRepository.save(contrat);

        log.info("Contrat ID : {} marqué comme inactif", id);
        return toDto(updatedContrat);
    }

    // ── Listes ───────────────────────────────────────────────────────────────

    @Override
    @Transactional(readOnly = true)
    public Page<ContratLeasingResponseDTO> getInactiveContrats(ContratLeasingSearchDTO searchDTO, Pageable pageable) {
        Specification<ContratLeasing> spec = Specification
                .where(ContratLeasingSpecification.getInactiveContrats())
                .and(ContratLeasingSpecification.searchByCriteria(searchDTO));
        return toDtoPage(contratLeasingRepository.findAll(spec, effectivePageable(pageable)));
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ContratLeasingResponseDTO> getPendingLienReleaseContrats(ContratLeasingSearchDTO searchDTO, Pageable pageable) {
        Specification<ContratLeasing> spec = Specification
                .where(ContratLeasingSpecification.getPendingLienReleaseContrats())
                .and(ContratLeasingSpecification.searchByCriteria(searchDTO));
        return toDtoPage(contratLeasingRepository.findAll(spec, effectivePageable(pageable)));
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ContratLeasingResponseDTO> getActiveContrats(ContratLeasingSearchDTO searchDTO, Pageable pageable) {
        Specification<ContratLeasing> spec = Specification
                .where(ContratLeasingSpecification.getActiveContrats())
                .and(ContratLeasingSpecification.searchByCriteria(searchDTO));
        return toDtoPage(contratLeasingRepository.findAll(spec, effectivePageable(pageable)));
    }

    // ── Validation métier ────────────────────────────────────────────────────

    private void validateTypeSpecificContratLeasingRequest(ContratLeasingRequestDTO requestDTO) {
        if (requestDTO.typeContrat() == null) {
            log.warn("Type de contrat manquant dans la requête");
            throw new ValidationException("Le type de contrat est obligatoire.");
        }
        switch (requestDTO.typeContrat()) {
            case LINEAIRE -> validateLineaireContrat(requestDTO);
            case PROGRESSIF -> validateProgressifContrat(requestDTO);
            case DEGRESSIF -> validateDegressifContrat(requestDTO);
            default -> {
                log.warn("Type de contrat inconnu : {}", requestDTO.typeContrat());
                throw new ValidationException("Type de contrat inconnu: " + requestDTO.typeContrat());
            }
        }
    }

    /**
     * L'avance est incluse dans le prix d'achat (donc strictement inférieure) et occupe l'échéance n°1 : elle compte
     * pour un mois de la période, qui doit en garder au moins un pour les mensualités.
     */
    /**
     * Contrôle le moyen de paiement choisi pour l'avance et renvoie son montant (l'avance), ou {@code null} sans avance.
     * Strictement inférieure au prix d'achat, elle occupe un mois de la période : il en faut au moins un autre pour les mensualités.
     */
    private BigDecimal resoudreAvance(ContratLeasingRequestDTO requestDTO) {
        if (requestDTO.avanceMoyenPaiement() == null) {
            return null;
        }
        BigDecimal avance = avanceLeasingService.resoudreMoyen(requestDTO.avanceMoyenPaiement()).montant();
        if (avance.compareTo(requestDTO.montantAchatTTC()) >= 0) {
            throw new ValidationException("L'avance (" + avance + ") doit être strictement inférieure au montant d'achat TTC.");
        }
        if (requestDTO.periodeEnMois() < 2) {
            throw new ValidationException(
                    "Un contrat avec avance doit durer au moins 2 mois : 1 mois pour l'avance et au moins 1 pour les mensualités.");
        }
        return avance;
    }

    /** Mois couverts par les phases de mensualités : la période, moins le mois de l'avance s'il y en a une. */
    private static int dureeMensualites(ContratLeasingRequestDTO requestDTO) {
        return requestDTO.periodeEnMois() - (requestDTO.avanceMoyenPaiement() != null ? 1 : 0);
    }

    private void validateLineaireContrat(ContratLeasingRequestDTO requestDTO) {
        if (requestDTO.phases() == null || requestDTO.phases().size() != 1) {
            throw new ValidationException("Un contrat de type LINEAIRE doit avoir exactement une seule phase.");
        }
        ContratLeasingPhaseRequestDTO singlePhase = requestDTO.phases().get(0);
        if (singlePhase.numeroPhase() == null || singlePhase.numeroPhase() != 1) {
            throw new ValidationException("Pour un contrat LINEAIRE, la phase unique doit avoir le numéro 1.");
        }
        if (!singlePhase.dureeMois().equals(dureeMensualites(requestDTO))) {
            throw new ValidationException(String.format(
                    "Pour un contrat LINEAIRE, la durée de la phase unique (%d mois) doit correspondre à la période du contrat hors avance (%d mois).",
                    singlePhase.dureeMois(), dureeMensualites(requestDTO)
            ));
        }
    }

    private void validateProgressifContrat(ContratLeasingRequestDTO requestDTO) {
        validatePhasedContrat(requestDTO);
        List<ContratLeasingPhaseRequestDTO> sortedPhases = requestDTO.phases().stream()
                .sorted(Comparator.comparingInt(ContratLeasingPhaseRequestDTO::numeroPhase))
                .toList();
        for (int i = 1; i < sortedPhases.size(); i++) {
            ContratLeasingPhaseRequestDTO current = sortedPhases.get(i);
            ContratLeasingPhaseRequestDTO previous = sortedPhases.get(i - 1);
            if (current.mensualiteTTC().compareTo(previous.mensualiteTTC()) < 0) {
                throw new ValidationException(String.format(
                        "Pour un contrat PROGRESSIF, la mensualité de la phase %d (%.2f) doit être supérieure ou égale à celle de la phase %d (%.2f).",
                        current.numeroPhase(), current.mensualiteTTC(),
                        previous.numeroPhase(), previous.mensualiteTTC()
                ));
            }
        }
    }

    private void validateDegressifContrat(ContratLeasingRequestDTO requestDTO) {
        validatePhasedContrat(requestDTO);
        List<ContratLeasingPhaseRequestDTO> sortedPhases = requestDTO.phases().stream()
                .sorted(Comparator.comparingInt(ContratLeasingPhaseRequestDTO::numeroPhase))
                .toList();
        for (int i = 1; i < sortedPhases.size(); i++) {
            ContratLeasingPhaseRequestDTO current = sortedPhases.get(i);
            ContratLeasingPhaseRequestDTO previous = sortedPhases.get(i - 1);
            if (current.mensualiteTTC().compareTo(previous.mensualiteTTC()) > 0) {
                throw new ValidationException(String.format(
                        "Pour un contrat DEGRESSIF, la mensualité de la phase %d (%.2f) doit être inférieure ou égale à celle de la phase %d (%.2f).",
                        current.numeroPhase(), current.mensualiteTTC(),
                        previous.numeroPhase(), previous.mensualiteTTC()
                ));
            }
        }
    }

    private void validatePhasedContrat(ContratLeasingRequestDTO requestDTO) {
        if (requestDTO.phases() == null || requestDTO.phases().isEmpty()) {
            throw new ValidationException("Un contrat de type " + requestDTO.typeContrat().name() + " doit définir des phases.");
        }

        AtomicInteger totalPhaseDuration = new AtomicInteger(0);
        Set<Integer> phaseNumbers = new HashSet<>();

        for (ContratLeasingPhaseRequestDTO phase : requestDTO.phases()) {
            if (!phaseNumbers.add(phase.numeroPhase())) {
                throw new ValidationException("Les numéros de phase doivent être uniques par contrat.");
            }
            totalPhaseDuration.addAndGet(phase.dureeMois());
        }

        if (!Integer.valueOf(totalPhaseDuration.get()).equals(dureeMensualites(requestDTO))) {
            throw new ValidationException(String.format(
                    "La somme des durées des phases (%d mois) ne correspond pas à la période du contrat hors avance (%d mois).",
                    totalPhaseDuration.get(), dureeMensualites(requestDTO)
            ));
        }

        List<Integer> sortedPhaseNumbers = requestDTO.phases().stream()
                .map(ContratLeasingPhaseRequestDTO::numeroPhase)
                .sorted()
                .toList();
        for (int i = 0; i < sortedPhaseNumbers.size(); i++) {
            if (sortedPhaseNumbers.get(i) != (i + 1)) {
                throw new ValidationException("Les numéros de phase doivent être séquentiels et commencer par 1 (e.g., 1, 2, 3...).");
            }
        }
    }

    // ── Calcul ───────────────────────────────────────────────────────────────

    private void setValeurResiduelleBasedOnType(ContratLeasing contratLeasing, BigDecimal montantAchatTTC) {
        BigDecimal valeurResiduelle = montantAchatTTC
                .multiply(leasingConfigService.getValeurResiduelle())
                .setScale(2, RoundingMode.HALF_UP);
        contratLeasing.setValeurResiduelle(valeurResiduelle);
    }

    // ── Mapping DTO ──────────────────────────────────────────────────────────

    /**
     * Le plafond affiché est toujours le plafond en cours de l'organisme (contrat cadre ACTIF non échu),
     * jamais celui du contrat cadre signé à la création — d'où le calcul ici plutôt que dans le mapper.
     */
    private ContratLeasingResponseDTO toDto(ContratLeasing contrat) {
        return toDtos(List.of(contrat)).get(0);
    }

    private Page<ContratLeasingResponseDTO> toDtoPage(Page<ContratLeasing> page) {
        return new PageImpl<>(toDtos(page.getContent()), page.getPageable(), page.getTotalElements());
    }

    /** Une seule requête de plafonds pour tous les contrats de la liste. */
    private List<ContratLeasingResponseDTO> toDtos(List<ContratLeasing> contrats) {
        Map<Long, BigDecimal> plafonds = plafondsEnCours(contrats);
        return contrats.stream()
                .map(c -> contratLeasingMapper.toDto(c).withPlafond(plafonds.get(organismeId(c))))
                .toList();
    }

    private Map<Long, BigDecimal> plafondsEnCours(List<ContratLeasing> contrats) {
        return contratCadreService.findPlafondsEnCours(
                contrats.stream().map(this::organismeId).collect(Collectors.toSet()));
    }

    private Long organismeId(ContratLeasing contrat) {
        return contrat.getContratCadre().getOrganisme().getId();
    }

    // ── Utilitaire ───────────────────────────────────────────────────────────

    private Pageable effectivePageable(Pageable pageable) {
        return pageable.getSort().isSorted()
                ? pageable
                : PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), Sort.by(Sort.Direction.ASC, "id"));
    }

    // ── Export (PDF / Excel) ─────────────────────────────────────────────────

    /** Contrat enrichi des valeurs calculées nécessaires à l'export. */
    private record ExportRow(ContratLeasing contrat, BigDecimal plafond, MontantsContratLeasing montants) {

        BigDecimal endettement() {
            return montants != null ? montants.endettement() : BigDecimal.ZERO;
        }

        BigDecimal dejaPaye() {
            return montants != null ? montants.dejaPaye() : BigDecimal.ZERO;
        }

        BigDecimal resteAPayer() {
            return endettement().subtract(dejaPaye());
        }
    }

    @Override
    @Transactional(readOnly = true)
    public byte[] exportActiveContratsPdf(ContratLeasingSearchDTO searchDTO, List<String> colonnes) {
        log.info("Export PDF des contrats de leasing actifs — critères: {}, colonnes: {}", searchDTO, colonnes);
        return exporter("Contrats de leasing actifs", ContratLeasingSpecification.getActiveContrats(), searchDTO, FormatExport.PDF, colonnes);
    }

    @Override
    @Transactional(readOnly = true)
    public byte[] exportPendingLienReleaseContratsPdf(ContratLeasingSearchDTO searchDTO, List<String> colonnes) {
        log.info("Export PDF des contrats de leasing en attente de main levée — critères: {}, colonnes: {}", searchDTO, colonnes);
        return exporter("Contrats de leasing en attente de main levée", ContratLeasingSpecification.getPendingLienReleaseContrats(), searchDTO, FormatExport.PDF, colonnes);
    }

    @Override
    @Transactional(readOnly = true)
    public byte[] exportInactiveContratsPdf(ContratLeasingSearchDTO searchDTO, List<String> colonnes) {
        log.info("Export PDF des contrats de leasing clôturés — critères: {}, colonnes: {}", searchDTO, colonnes);
        return exporter("Contrats de leasing archivés", ContratLeasingSpecification.getInactiveContrats(), searchDTO, FormatExport.PDF, colonnes);
    }

    @Override
    @Transactional(readOnly = true)
    public byte[] exportActiveContratsExcel(ContratLeasingSearchDTO searchDTO, List<String> colonnes) {
        log.info("Export Excel des contrats de leasing actifs — critères: {}, colonnes: {}", searchDTO, colonnes);
        return exporter("Contrats de leasing actifs", ContratLeasingSpecification.getActiveContrats(), searchDTO, FormatExport.EXCEL, colonnes);
    }

    @Override
    @Transactional(readOnly = true)
    public byte[] exportPendingLienReleaseContratsExcel(ContratLeasingSearchDTO searchDTO, List<String> colonnes) {
        log.info("Export Excel des contrats de leasing en attente de main levée — critères: {}, colonnes: {}", searchDTO, colonnes);
        return exporter("Contrats de leasing en attente de main levée", ContratLeasingSpecification.getPendingLienReleaseContrats(), searchDTO, FormatExport.EXCEL, colonnes);
    }

    @Override
    @Transactional(readOnly = true)
    public byte[] exportInactiveContratsExcel(ContratLeasingSearchDTO searchDTO, List<String> colonnes) {
        log.info("Export Excel des contrats de leasing clôturés — critères: {}, colonnes: {}", searchDTO, colonnes);
        return exporter("Contrats de leasing archivés", ContratLeasingSpecification.getInactiveContrats(), searchDTO, FormatExport.EXCEL, colonnes);
    }

    /** Colonnes exportables des 3 listes de contrats ; clés alignées sur le catalogue du frontend. */
    private final List<ColonneExport<ExportRow>> colonnesExport = List.of(
            ColonneExport.texte("numeroContrat", "N° contrat", 9f, r -> r.contrat().getNumeroContrat()),
            ColonneExport.texte("banque", "Banque", 8f, r -> r.contrat().getBanqueDePrelevement() != null ? r.contrat().getBanqueDePrelevement().getNom() : null),
            ColonneExport.texte("organisme", "Organisme leasing", 8f, r -> r.contrat().getContratCadre() != null && r.contrat().getContratCadre().getOrganisme() != null
                    ? r.contrat().getContratCadre().getOrganisme().getNom() : null),
            ColonneExport.texte("immobilisation", "Immobilisation", 10f, r -> r.contrat().getImmobilisation()),
            ColonneExport.centre("type", "Type", 6f, r -> r.contrat().getTypeContrat() != null ? r.contrat().getTypeContrat().name() : null),
            ColonneExport.montant("montantAchatTTC", "Montant achat TTC (MAD)", 8f, r -> r.contrat().getMontantAchatTTC()),
            ColonneExport.montantSansTotal("plafond", "Plafond organisme (MAD)", 8f, ExportRow::plafond),
            ColonneExport.texte("echeances", "Échéances", 9f, r -> echeancesDisplay(r.contrat())),
            ColonneExport.date("dateDebut", "Date de début", 6f, r -> r.contrat().getDateDebut()),
            ColonneExport.date("dateFin", "Date de fin", 6f, r -> r.contrat().getDateDebut() != null && r.contrat().getPeriodeEnMois() != null
                    ? r.contrat().getDateDebut().plusMonths(r.contrat().getPeriodeEnMois()) : null),
            ColonneExport.centre("duree", "Durée", 5f, r -> r.contrat().getPeriodeEnMois() != null ? r.contrat().getPeriodeEnMois() + " mois" : null),
            ColonneExport.statut("statut", "Statut", 6f, r -> r.contrat().isCompleted() ? "Clôturé" : "En cours",
                    r -> r.contrat().isCompleted() ? Ton.VERT : Ton.ROUGE),
            ColonneExport.montant("endettement", "Endettement (MAD)", 8f, ExportRow::endettement),
            ColonneExport.montant("resteAPayer", "Reste à payer (MAD)", 8f, ExportRow::resteAPayer),
            ColonneExport.montant("dejaPaye", "Déjà payé (MAD)", 8f, ExportRow::dejaPaye));

    /** Export PDF ou Excel d'une des 3 listes : toutes les lignes filtrées, avec les colonnes demandées ({@code null} : toutes). */
    private byte[] exporter(String titre, Specification<ContratLeasing> statutSpec, ContratLeasingSearchDTO searchDTO,
                            FormatExport format, List<String> colonnes) {
        TableauExport<ExportRow> export = new TableauExport<>(titre, "Contrats de leasing", "contrat(s)",
                buildFilterSummary(searchDTO), loadExportRows(statutSpec, searchDTO));
        return tableauExportService.exporter(format, export, TableauExportService.selectionner(colonnesExport, colonnes));
    }

    /** Charge les contrats filtrés et leurs valeurs calculées (plafond en cours, endettement, déjà payé) en 3 requêtes. */
    private List<ExportRow> loadExportRows(Specification<ContratLeasing> statusSpec, ContratLeasingSearchDTO searchDTO) {
        Specification<ContratLeasing> searchSpec = ContratLeasingSpecification.searchByCriteria(searchDTO);
        List<ContratLeasing> contrats = contratLeasingRepository
                .findAll(Specification.where(statusSpec).and(searchSpec), Sort.by(Sort.Direction.ASC, "id"));

        Map<Long, BigDecimal> plafonds = plafondsEnCours(contrats);
        Map<Long, MontantsContratLeasing> montants = echeanceLeasingService.getMontantsByContratIds(
                contrats.stream().map(ContratLeasing::getId).toList());

        return contrats.stream()
                .map(c -> new ExportRow(c, plafonds.get(organismeId(c)), montants.get(c.getId())))
                .toList();
    }

    /** Mensualité(s) du contrat — même affichage que la liste : montant unique ou fourchette min - max entre phases. */
    private static String echeancesDisplay(ContratLeasing c) {
        List<BigDecimal> mensualites = c.getPhases().stream().map(ContratLeasingPhase::getMensualiteTTC).toList();
        if (mensualites.isEmpty()) {
            return "N/A";
        }
        BigDecimal min = mensualites.stream().min(Comparator.naturalOrder()).orElseThrow();
        BigDecimal max = mensualites.stream().max(Comparator.naturalOrder()).orElseThrow();
        return min.compareTo(max) == 0
                ? MontantFormatter.format(min) + " MAD"
                : MontantFormatter.format(min) + " MAD - " + MontantFormatter.format(max) + " MAD";
    }

    private List<String> buildFilterSummary(ContratLeasingSearchDTO dto) {
        List<String> lines = new ArrayList<>();
        if (dto == null) return lines;

        if (dto.numeroContrat() != null && !dto.numeroContrat().isBlank()) {
            lines.add("Numéro Contrat : " + dto.numeroContrat());
        }
        if (dto.banqueDePrelevementId() != null) {
            try {
                lines.add("Banque : " + banqueService.findOrThrow(dto.banqueDePrelevementId()).getNom());
            } catch (ResourceNotFoundException e) {
                log.debug("Banque id={} introuvable pour le résumé de filtre export — ignorée", dto.banqueDePrelevementId());
            }
        }
        if (dto.organismeLeasingId() != null) {
            try {
                lines.add("Organisme : " + organismeLeasingService.findOrThrow(dto.organismeLeasingId()).getNom());
            } catch (ResourceNotFoundException e) {
                log.debug("Organisme id={} introuvable pour le résumé de filtre export — ignoré", dto.organismeLeasingId());
            }
        }
        if (dto.immobilisation() != null && !dto.immobilisation().isBlank()) {
            lines.add("Immobilisation : " + dto.immobilisation());
        }
        if (dto.typeContrat() != null) {
            lines.add("Type : " + dto.typeContrat().name());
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
