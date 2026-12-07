package staport.finance.gBanque.commision.service;

import staport.finance.gBanque.reports.export.TableauExportService;
import staport.finance.gBanque.reports.export.TableauExport;
import staport.finance.gBanque.reports.export.FormatExport;
import staport.finance.gBanque.reports.export.ColonneExport;
import staport.finance.gBanque.reports.charte.Charte.Ton;
import staport.finance.gBanque.transactions.service.GardeLienTransactionService;
import java.util.Set;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import staport.finance.gBanque.commision.dtos.CommissionFusionRequest;
import staport.finance.gBanque.commision.dtos.CommissionFusionResponse;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import staport.finance.gBanque.Bank.entities.Banque;
import staport.finance.gBanque.Bank.services.IBanqueService;
import staport.finance.gBanque.LigneFonctionnelle.NatureLigneFonctionnelle.services.INatureLigneFonctionnelleService;
import staport.finance.gBanque.audit.AuditOperation;
import staport.finance.gBanque.audit.AuditableAction;
import staport.finance.gBanque.cautions.entities.Caution;
import staport.finance.gBanque.commision.dtos.*;
import staport.finance.gBanque.commision.entities.Commission;
import staport.finance.gBanque.commision.entities.CommissionFusionSource;
import staport.finance.gBanque.commision.enums.TypeCommission;
import staport.finance.gBanque.commision.mapper.CommissionMapper;
import staport.finance.gBanque.commision.repository.CommisionRepository;
import staport.finance.gBanque.commision.repository.CommissionFusionSourceRepository;
import staport.finance.gBanque.commision.specs.CommissionSpecifications;
import staport.finance.gBanque.exception.customExceptions.ResourceNotFoundException;
import staport.finance.gBanque.exception.customExceptions.ValidationException;
import staport.finance.gBanque.impot_taxes.entities.ImpotEtTaxe;
import staport.finance.gBanque.impot_taxes.service.IImpotEtTaxeService;
import staport.finance.gBanque.leasing.echeancesLeasing.entities.EcheanceLeasing;
import staport.finance.gBanque.moyensDePaiements.lcn.entities.Lcn;
import staport.finance.gBanque.moyensDePaiements.miseADisposition.entities.MiseADisposition;
import staport.finance.gBanque.moyensDePaiements.synchronisation.enums.StatutMoyenPaiement;
import staport.finance.gBanque.moyensDePaiements.virements.entities.Virement;
import staport.finance.gBanque.moyensDePaiements.virements.enums.Type;
import staport.finance.gBanque.prefinancement.enums.Status;
import staport.finance.gBanque.transactions.enums.TransactionSource;
import staport.finance.gBanque.reports.utils.MontantFormatter;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Service
public class CommissionService implements ICommissionService {

    private static final Logger log = LogManager.getLogger(CommissionService.class);
    /** Taux TVA légal applicable aux commissions sur cautions bancaires (10%). */
    private static final String LIBELLE_COMMISSION_LEASING = "Commission Prelevement Leasing";
    private static final BigDecimal TAUX_TVA_COMMISSION_CAUTION = new BigDecimal("0.10");

    @PersistenceContext
    private EntityManager entityManager;

    private final GardeLienTransactionService gardeLienTransaction;
    private final CommisionRepository       commissionRepository;
    private final CommissionFusionSourceRepository fusionSourceRepository;
    private final IBanqueService            banqueService;
    private final CommissionMapper          commissionMapper;
    private final IImpotEtTaxeService       impotEtTaxeService;
    private final ICommissionConfigService  commissionConfigService;
    private final INatureLigneFonctionnelleService natureService;
    private final TableauExportService   tableauExportService;

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    public CommissionService(CommisionRepository commissionRepository,
                             CommissionFusionSourceRepository fusionSourceRepository,
                             IBanqueService banqueService,
                             CommissionMapper commissionMapper,
                             IImpotEtTaxeService impotEtTaxeService,
                             ICommissionConfigService commissionConfigService,
                             INatureLigneFonctionnelleService natureService,
                             TableauExportService tableauExportService,
            GardeLienTransactionService gardeLienTransaction) {
        this.gardeLienTransaction = gardeLienTransaction;
        this.commissionRepository   = commissionRepository;
        this.fusionSourceRepository = fusionSourceRepository;
        this.banqueService          = banqueService;
        this.commissionMapper       = commissionMapper;
        this.impotEtTaxeService     = impotEtTaxeService;
        this.commissionConfigService = commissionConfigService;
        this.natureService          = natureService;
        this.tableauExportService = tableauExportService;
    }

    @Override
    @Transactional(readOnly = true)
    public boolean existsByEcheanceLeasing(Long echeanceId) {
        return commissionRepository.existsByEcheanceLeasing_Id(echeanceId);
    }

    @Override
    @Transactional
    @AuditableAction(operation = AuditOperation.CREATE, entity = Commission.class)
    public CommissionResponseDto creerCommissionLeasing(Long echeanceId, Long banqueId, BigDecimal montant,
            LocalDate dateEmission) {

        Commission commission = new Commission();
        commission.setBanque(banqueService.findOrThrow(banqueId));
        commission.setMontant(montant);
        commission.setOperation(TransactionSource.LEASING);
        commission.setDateEmission(dateEmission);
        commission.setLibelle(LIBELLE_COMMISSION_LEASING);
        commission.setObservation(LIBELLE_COMMISSION_LEASING);
        commission.setStatus(Status.PREVU);
        // Référence par proxy — évite de charger l'échéance complète pour ce seul FK.
        commission.setEcheanceLeasing(entityManager.getReference(EcheanceLeasing.class, echeanceId));

        Commission sauvegardee = commissionRepository.save(commission);
        log.info("Commission leasing créée — id={}, echeanceId={}, montant={}", sauvegardee.getId(), echeanceId, montant);

        return commissionMapper.toResponseDto(sauvegardee);
    }

    // --- Create ---
    @Transactional
    @AuditableAction(operation = AuditOperation.CREATE, entity = Commission.class)
    public CommissionResponseDto createCommission(CommissionRequestDto requestDto) {
        log.info("Creating commission for banqueId={} libelle={}", requestDto.banqueId(), requestDto.libelle());

        Banque banque = banqueService.findOrThrow(requestDto.banqueId());

        Commission commission = commissionMapper.toEntity(requestDto, banque);
        if (TransactionSource.CAUTION.equals(requestDto.operation()) && commission.getCaution() == null) {
            commission.setFusionProvenanceIncomplete(true);
        }
        commissionRepository.save(commission);

        log.info("Commission created with id={}", commission.getId());
        return commissionMapper.toResponseDto(commission);
    }

    // --- Get by ID ---
    @Transactional(readOnly = true)
    public CommissionResponseDto getById(Long id) {
        log.info("Fetching commission with id={}", id);

        Commission commission = commissionRepository.findById(id)
                .orElseThrow(() -> {
                    log.error("Commission not found with id={}", id);
                    return new IllegalArgumentException("Commission not found");
                });

        return commissionMapper.toResponseDto(commission);
    }

    // --- Search with pagination + aggregate total ---
    @Transactional(readOnly = true)
    public EncoursCommissionDto searchCommissions(CommissionSearchDto searchDto, Pageable pageable) {
        log.info("Searching commissions with criteria: {}", searchDto);

        Specification<Commission> spec = CommissionSpecifications.buildSpecification(searchDto);

        Pageable stablePageable = pageable.getSort().isSorted()
                ? pageable
                : PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), Sort.by(Sort.Direction.ASC, "id"));

        Page<CommissionResponseDto> page = commissionRepository
                .findAll(spec, stablePageable)
                .map(commissionMapper::toResponseDto);

        BigDecimal total = sumMontant(spec);

        return new EncoursCommissionDto(total, page);
    }

    // --- Update ---
    @Transactional
    @AuditableAction(operation = AuditOperation.UPDATE, entity = Commission.class)
    public CommissionResponseDto updateCommission(Long id, CommissionRequestDto requestDto) {
        log.info("Updating commission id={} with libelle={}", id, requestDto.libelle());

        Commission commission = commissionRepository.findById(id)
                .orElseThrow(() -> {
                    log.error("Commission not found with id={}", id);
                    return new IllegalArgumentException("Commission not found");
                });

        Banque banque = banqueService.findOrThrow(requestDto.banqueId());

        commission.setLibelle(requestDto.libelle());
        commission.setMontant(requestDto.montant());
        commission.setBanque(banque);
        commission.setOperation(requestDto.operation());
        commission.setDateEmission(requestDto.dateEmission());
        if (TransactionSource.CAUTION.equals(requestDto.operation()) && commission.getCaution() == null) {
            commission.setFusionProvenanceIncomplete(true);
        } else if (!TransactionSource.CAUTION.equals(requestDto.operation())) {
            commission.setFusionProvenanceIncomplete(false);
        }

        commissionRepository.save(commission);
        log.info("Commission updated successfully id={}", commission.getId());

        // Cascade TVA : uniquement pour les commissions sur cautions
        if (TransactionSource.CAUTION.equals(commission.getOperation())) {
            BigDecimal nouveauMontantTva = requestDto.montant()
                    .multiply(TAUX_TVA_COMMISSION_CAUTION)
                    .setScale(2, RoundingMode.HALF_UP);
            impotEtTaxeService.updateMontantByCommissionId(id, nouveauMontantTva);
        }

        return commissionMapper.toResponseDto(commission);
    }

    // --- Delete ---
    @Transactional
    @AuditableAction(operation = AuditOperation.DELETE, entity = Commission.class)
    public void deleteCommission(Long id) {
        log.info("Deleting commission with id={}", id);

        Commission commission = commissionRepository.findById(id)
                .orElseThrow(() -> {
                    log.error("Commission not found with id={}", id);
                    return new ResourceNotFoundException("Commission introuvable avec l'id: " + id);
                });

        if (commission.getStatus() != Status.PREVU) {
            log.warn("Tentative de suppression d'une commission déjà réglée — id={}", id);
            throw new ValidationException("La commission id: " + id + " est déjà réglée et ne peut plus être supprimée.");
        }

        // Cascade TVA : uniquement pour les commissions sur cautions
        if (TransactionSource.CAUTION.equals(commission.getOperation())) {
            impotEtTaxeService.deleteByCommissionIdIfExists(id);
        }

        // GBAN-42 : jamais de suppression d'une opération déjà liée à une transaction de rapprochement.
        gardeLienTransaction.exigerSansTransaction(Set.of(TransactionSource.COMMISSION), id);
        commissionRepository.delete(commission);
        log.info("Commission deleted successfully id={}", id);
    }

    // ── Export PDF / Excel ────────────────────────────────────────────────────

    /** Colonnes exportables, dans l'ordre de la liste ; clés alignées sur le catalogue du frontend. */
    static final List<ColonneExport<Commission>> COLONNES_EXPORT = List.of(
            ColonneExport.texte("libelle", "Libellé", 14f, Commission::getLibelle),
            ColonneExport.texte("banque", "Banque", 10f, x -> x.getBanque() != null ? x.getBanque().getNom() : null),
            ColonneExport.texte("nature", "Nature", 10f,
                    x -> x.getCaution() != null && x.getCaution().getNature() != null ? x.getCaution().getNature().getLabel() : null),
            ColonneExport.montant("montant", "Montant commission (MAD)", 10f, Commission::getMontant, x -> Ton.ROUGE),
            ColonneExport.montant("montantCaution", "Montant caution (MAD)", 10f, x -> x.getCaution() != null ? x.getCaution().getMontant() : null),
            ColonneExport.date("dateEmission", "Date d'émission", 8f, Commission::getDateEmission),
            ColonneExport.date("dateOperation", "Date d'opération", 8f, Commission::getDateOperation),
            ColonneExport.date("dateValeur", "Date de valeur", 8f, Commission::getDateValeur),
            ColonneExport.texte("observation", "Observation", 12f, Commission::getObservation),
            ColonneExport.statut("statut", "Statut", 7f, x -> x.getStatus() == null ? null : x.getStatus() == Status.PAYE ? "Payée" : "Prévue",
                    x -> x.getStatus() == Status.PAYE ? Ton.VERT : Ton.ROUGE));

    /**
     * Exporte, en PDF ou en Excel, toutes les lignes correspondant aux critères de la liste (sans
     * pagination), avec les colonnes demandées ({@code null} : toutes).
     */
    @Override
    @Transactional(readOnly = true)
    public byte[] exporter(CommissionSearchDto searchDto, FormatExport format, List<String> colonnes) {
        log.info("Export {} des commissions — critères: {}, colonnes: {}", format, searchDto, colonnes);
        List<Commission> lignes = commissionRepository.findAll(CommissionSpecifications.buildSpecification(searchDto),
                Sort.by(Sort.Direction.DESC, "dateEmission").and(Sort.by("id")));
        TableauExport<Commission> export = new TableauExport<>("État des Commissions", "Commissions", "commission(s)",
                buildFilterSummary(searchDto), lignes);
        return tableauExportService.exporter(format, export, TableauExportService.selectionner(COLONNES_EXPORT, colonnes));
    }

    private List<String> buildFilterSummary(CommissionSearchDto dto) {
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
        if (dto.operation() != null)
            lines.add("Opération : " + dto.operation());
        if (dto.montant() != null)
            lines.add("Montant : " + MontantFormatter.format(dto.montant()) + " MAD");
        if (dto.status() != null)
            lines.add("Statut : " + (dto.status() == Status.PAYE ? "Payée" : "Prévue"));
        if (dto.natureId() != null) {
            try {
                lines.add("Nature : " + natureService.getNatureLigneFonctionnelleById(dto.natureId()).label());
            } catch (ResourceNotFoundException e) {
                log.debug("Nature id={} introuvable pour le résumé de filtre export — ignorée", dto.natureId());
            }
        }
        if (dto.dateEmissionDebut() != null)
            lines.add("Date d'émission min : " + dto.dateEmissionDebut().format(DATE_FMT));
        if (dto.dateEmissionFin() != null)
            lines.add("Date d'émission max : " + dto.dateEmissionFin().format(DATE_FMT));
        if (dto.dateOperationDebut() != null)
            lines.add("Date d'opération min : " + dto.dateOperationDebut().format(DATE_FMT));
        if (dto.dateOperationFin() != null)
            lines.add("Date d'opération max : " + dto.dateOperationFin().format(DATE_FMT));
        if (dto.dateValeurDebut() != null)
            lines.add("Date de valeur min : " + dto.dateValeurDebut().format(DATE_FMT));
        if (dto.dateValeurFin() != null)
            lines.add("Date de valeur max : " + dto.dateValeurFin().format(DATE_FMT));

        return lines;
    }

    /** Supprime les commissions rattachées aux échéances d'un contrat de leasing. */
    @Transactional
    public void deleteCommissionsByContratLeasing(Long contratId) {
        List<Commission> commissions = commissionRepository.findByEcheanceLeasing_ContratLeasing_Id(contratId);
        commissionRepository.deleteAll(commissions);
        log.info("{} commission(s) supprimée(s) pour le contrat de leasing ID : {}", commissions.size(), contratId);
    }

    // ── Fusion ────────────────────────────────────────────────────────────────
    /**
     * Fusionne plusieurs commissions sur cautions en une seule.
     *
     * <p>Contraintes validées :
     * <ul>
     *   <li>Minimum 2 IDs</li>
     *   <li>Toutes {@code operation = CAUTION}, {@code status = PREVU}</li>
     *   <li>Même banque et même {@code dateEmission} pour toutes</li>
     * </ul>
     *
     * <p>Opérations atomiques (tout ou rien) :
     * <ol>
     *   <li>Suppression des TVA liées aux commissions sources (si {@code genererTva = true})</li>
     *   <li>Suppression des commissions sources</li>
     *   <li>Création de la commission fusionnée</li>
     *   <li>Création de la TVA fusionnée (10 %) si {@code genererTva = true}</li>
     * </ol>
     */
    @Transactional
    @AuditableAction(operation = AuditOperation.CREATE, entity = Commission.class, idAccessor = "getCommissionId")
    public CommissionFusionResponse fusionner(CommissionFusionRequest request) {
        List<Long> ids = request.getIds();
        log.info("Fusion demandée — {} commission(s), libellé='{}'", ids.size(), request.getLibelle());

        // ── 1. Chargement ────────────────────────────────────────────────────
        List<Commission> sources = commissionRepository.findAllById(ids);

        if (sources.size() != ids.size()) {
            List<Long> trouvees  = sources.stream().map(Commission::getId).toList();
            List<Long> manquantes = ids.stream().filter(id -> !trouvees.contains(id)).toList();
            throw new IllegalArgumentException("Commission(s) introuvable(s) : " + manquantes);
        }

        // ── 2. Validations métier ────────────────────────────────────────────
        for (Commission c : sources) {
            if (!TransactionSource.CAUTION.equals(c.getOperation())) {
                throw new IllegalArgumentException(
                        "La commission id=" + c.getId() + " n'est pas de type CAUTION.");
            }
            if (!Status.PREVU.equals(c.getStatus())) {
                throw new IllegalArgumentException(
                        "La commission id=" + c.getId() + " est déjà réglée (PAYE) — fusion impossible.");
            }
        }

        // Lire la provenance avant la suppression : une fusion précédente est référencée avec
        // ON DELETE CASCADE et ses lignes de provenance disparaissent avec sa commission.
        Map<Long, List<SourceCaution>> provenanceParSource = new HashMap<>();
        for (Commission source : sources) {
            List<SourceCaution> provenances = fusionSourceRepository.findByCommissionFusion_Id(source.getId())
                    .stream().map(item -> new SourceCaution(item.getSourceCommissionId(), item.getCautionId()))
                    .toList();
            provenanceParSource.put(source.getId(), provenances);
        }

        // Même banque
        long nbBanques = sources.stream().map(c -> c.getBanque().getId()).distinct().count();
        if (nbBanques > 1) {
            throw new IllegalArgumentException(
                    "Toutes les commissions doivent appartenir à la même banque.");
        }

        // Fusion interdite pour BMCI (TVA séparée — la fusion briserait la cohérence comptable)
        String nomBanque = sources.get(0).getBanque().getNom();
        if (nomBanque != null && nomBanque.toUpperCase().contains("BMCI")) {
            throw new IllegalArgumentException(
                    "La fusion n'est pas autorisée pour les commissions BMCI (TVA séparée).");
        }

        Banque banque          = sources.get(0).getBanque();
        LocalDate dateEmission = sources.get(0).getDateEmission();

        // ── 3. Calcul du montant fusionné (TTC = somme HT × 1,10) ────────────
        BigDecimal montantHt = sources.stream()
                .map(Commission::getMontant)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal montantFusionne = montantHt
                .multiply(BigDecimal.ONE.add(TAUX_TVA_COMMISSION_CAUTION))
                .setScale(2, RoundingMode.HALF_UP);

        // ── 4. Suppression des TVA liées aux sources (toujours) ──────────────
        impotEtTaxeService.deleteByCommissionIdIn(ids);
        log.info("TVA sources supprimées pour les commissions {}", ids);

        // ── 5. Suppression des commissions sources ───────────────────────────
        commissionRepository.deleteAllById(ids);
        log.info("Commissions sources supprimées : {}", ids);

        // ── 6. Création de la commission fusionnée ────────────────────────────
        Commission fusionnee = new Commission();
        fusionnee.setLibelle(request.getLibelle());
        fusionnee.setObservation(request.getLibelle());
        fusionnee.setMontant(montantFusionne);
        fusionnee.setBanque(banque);
        fusionnee.setOperation(TransactionSource.CAUTION);
        fusionnee.setDateEmission(dateEmission);
        fusionnee.setStatus(Status.PREVU);
        Commission fusionTarget = fusionnee;
        List<CommissionFusionSource> provenance = new ArrayList<>();
        boolean provenanceIncomplete = false;
        for (Commission source : sources) {
            List<SourceCaution> sourcesPrecedentes = provenanceParSource.getOrDefault(source.getId(), List.of());
            if (!sourcesPrecedentes.isEmpty()) {
                sourcesPrecedentes.forEach(item -> provenance.add(new CommissionFusionSource(
                        fusionTarget, item.sourceCommissionId(), item.cautionId())));
            } else if (source.getCaution() != null) {
                provenance.add(new CommissionFusionSource(fusionTarget, source.getId(), source.getCaution().getId()));
            } else {
                provenanceIncomplete = true;
            }
            provenanceIncomplete |= source.isFusionProvenanceIncomplete();
        }
        fusionTarget.setFusionProvenanceIncomplete(provenanceIncomplete);
        fusionnee = commissionRepository.save(fusionnee);
        if (!provenance.isEmpty()) {
            fusionSourceRepository.saveAll(provenance);
        }
        log.info("Commission fusionnée créée — id={}, montant={}", fusionnee.getId(), montantFusionne);

        // Aucune TVA créée après fusion
        return new CommissionFusionResponse(commissionMapper.toResponseDto(fusionnee));
    }

    private record SourceCaution(Long sourceCommissionId, Long cautionId) {}

    // ── Aggregate helper ──────────────────────────────────────────────────────
    /**
     * Émet un seul {@code SELECT SUM(c.montant) FROM Commission c WHERE ...}
     * sans charger les entités en mémoire.
     */
    private BigDecimal sumMontant(Specification<Commission> spec) {
        CriteriaBuilder cb = entityManager.getCriteriaBuilder();
        CriteriaQuery<BigDecimal> cq = cb.createQuery(BigDecimal.class);
        Root<Commission> root = cq.from(Commission.class);
        cq.select(cb.sum(root.get("montant")));
        Predicate predicate = spec.toPredicate(root, cq, cb);
        if (predicate != null) {
            cq.where(predicate);
        }
        BigDecimal result = entityManager.createQuery(cq).getSingleResult();
        return result != null ? result : BigDecimal.ZERO;
    }

    @Transactional
    public void generateCommissionIfNeeded(Virement virement) {

        // Guard 1 : banque émettrice obligatoire
        if (virement.getBanqueEmettrice() == null
                || virement.getBanqueEmettrice().getNom() == null) {
            return;
        }

        // Guard 2 : virement interne (bénéficiaire STAPORT, dédoublé encaissement/décaissement
        // par VirementPaymentProcessor) — opération entre banques Staport, aucune commission
        // n'est générée, ni côté encaissement ni côté décaissement.
        // Exception BMCI (confirmée par HMAYDA le 10/07/2026) : côté décaissement uniquement
        // (banqueEmettrice = BMCI), une commission est générée normalement — résolue comme un
        // virement classique via CommissionConfig (aucun montant codé en dur ici). Le côté
        // encaissement (même virement interne, entrée "-EN") reste exclu pour éviter de facturer
        // deux fois la même opération.
        if (virement.getBeneficiaire() != null
                && virement.getBeneficiaire().trim().equalsIgnoreCase("STAPORT")) {

            boolean exceptionBmciDecaissement =
                    virement.getType() == Type.DECAISSEMENT
                            && virement.getBanqueEmettrice() != null
                            && virement.getBanqueEmettrice().getNom() != null
                            && virement.getBanqueEmettrice().getNom().trim().equalsIgnoreCase("BMCI");

            if (!exceptionBmciDecaissement) {
                log.debug("Virement {} interne (bénéficiaire STAPORT, {}) — commission non générée", virement.getNumero(), virement.getType());
                return;
            }

            log.debug("Virement {} interne BMCI (décaissement) — exception : commission générée normalement", virement.getNumero());
        }

        // Guard 3 : uniquement les virements ENCOURS
        if (virement.getStatut() != StatutMoyenPaiement.ENCOURS) {
            return;
        }

        String nomEmettrice = virement.getBanqueEmettrice().getNom().trim();

        // Guard 4 : au moins une règle configurée pour cette banque + Virement
        if (!commissionConfigService.hasCommission(nomEmettrice, TransactionSource.Virement)) {
            log.debug("Aucune règle commission pour banque='{}' type=Virement — ignoré", nomEmettrice);
            return;
        }

        // Résolution de la banque bénéficiaire :
        // FK Banque en priorité, sinon champ texte libre (nomBanqueBeneficiaireLibre)
        String nomBeneficiaire = resolveBeneficiaireName(virement);

        // Résolution du montant : SI_MATCH si bénéficiaire = BMCI (27,50),
        // SI_NON_MATCH sinon (33,00)
        BigDecimal montant = commissionConfigService
                .resolveCommission(nomEmettrice, nomBeneficiaire, TransactionSource.Virement)
                .orElse(null);

        if (montant == null) {
            log.warn("Aucun montant résolu pour banque='{}', bénéficiaire='{}', type=Virement — commission non générée",
                    nomEmettrice, nomBeneficiaire);
            return;
        }

        // Idempotence : une seule commission par virement (FK, pas le libellé — cf. Commission.virement)
        if (commissionRepository.existsByVirement_Id(virement.getId())) {
            log.debug("Commission déjà existante pour virement {} — ignoré", virement.getNumero());
            return;
        }

        Commission commission = new Commission();
        commission.setMontant(montant);
        commission.setBanque(virement.getBanqueEmettrice());
        commission.setOperation(TransactionSource.Virement);
        commission.setDateEmission(virement.getDateEmission());
        commission.setLibelle(buildLibelle());
        commission.setObservation(buildLibelle());
        commission.setStatus(Status.PREVU);
        commission.setVirement(virement);

        commissionRepository.save(commission);
        log.info("Commission créée — virement N°{}, émettrice='{}', bénéficiaire='{}', montant={}",
                virement.getNumero(), nomEmettrice, nomBeneficiaire, montant);
    }

    /**
     * Résout le nom de la banque bénéficiaire d'un virement.
     * Priorité : relation FK {@code banqueBeneficiare} → champ libre {@code nomBanqueBeneficiaireLibre}.
     * Retourne {@code null} si aucun n'est renseigné.
     */
    private String resolveBeneficiaireName(Virement virement) {
        if (virement.getBanqueBeneficiare() != null
                && virement.getBanqueBeneficiare().getNom() != null) {
            return virement.getBanqueBeneficiare().getNom().trim();
        }
        return virement.getNomBanqueBeneficiaireLibre() != null
                ? virement.getNomBanqueBeneficiaireLibre().trim()
                : null;
    }

    /**
     * Libellé générique, sans numéro de virement (celui-ci n'est plus utilisé qu'en interne,
     * via {@code Commission.virement}, pour l'idempotence — cf. {@code existsByVirement_Id}).
     */
    private String buildLibelle() {
        return "Commission virement";
    }

    /**
     * Génère une commission pour un LCN de décaissement, si une règle est configurée
     * pour sa banque. Les LCN d'encaissement (ESCOMPTE, créés manuellement) ne génèrent
     * jamais de commission via ce mécanisme.
     */
    @Transactional
    public void generateCommissionIfNeeded(Lcn lcn) {

        // Guard 1 : banque obligatoire
        if (lcn.getBanque() == null || lcn.getBanque().getNom() == null) {
            return;
        }

        // Guard 2 : uniquement les LCN de décaissement
        if (lcn.getType() != Type.DECAISSEMENT) {
            log.debug("Lcn {} de type {} — commission réservée aux décaissements, ignoré", lcn.getNumero(), lcn.getType());
            return;
        }

        // Guard 3 : uniquement les LCN ENCOURS
        if (lcn.getStatut() != StatutMoyenPaiement.ENCOURS) {
            return;
        }

        String nomBanque = lcn.getBanque().getNom().trim();

        // Guard 4 : au moins une règle configurée pour cette banque + LCN_DECAISSEMENT
        if (!commissionConfigService.hasCommission(nomBanque, TransactionSource.LCN_DECAISSEMENT)) {
            log.debug("Aucune règle commission pour banque='{}' type=LCN_DECAISSEMENT — ignoré", nomBanque);
            return;
        }

        BigDecimal montant = commissionConfigService
                .resolveCommission(nomBanque, null, TransactionSource.LCN_DECAISSEMENT)
                .orElse(null);

        if (montant == null) {
            log.warn("Aucun montant résolu pour banque='{}', type=LCN_DECAISSEMENT — commission non générée", nomBanque);
            return;
        }

        // Idempotence : une seule commission par numéro de LCN
        String libelle = "Commission LCN N° " + lcn.getNumero();
        if (commissionRepository.existsByOperationAndLibelle(TransactionSource.LCN_DECAISSEMENT, libelle)) {
            log.debug("Commission déjà existante pour LCN {} — ignoré", lcn.getNumero());
            return;
        }

        Commission commission = new Commission();
        commission.setMontant(montant);
        commission.setBanque(lcn.getBanque());
        commission.setOperation(TransactionSource.LCN_DECAISSEMENT);
        commission.setDateEmission(lcn.getDateEmission());
        commission.setLibelle(libelle);
        commission.setObservation(libelle);
        commission.setStatus(Status.PREVU);

        commissionRepository.save(commission);
        log.info("Commission créée — LCN N°{}, banque='{}', montant={}", lcn.getNumero(), nomBanque, montant);
    }

    /**
     * Génère une commission pour une mise à disposition de décaissement, si une règle
     * est configurée pour sa banque. Les mises à disposition d'encaissement (créées
     * manuellement) ne génèrent jamais de commission via ce mécanisme.
     */
    @Transactional
    public void generateCommissionIfNeeded(MiseADisposition mad) {

        // Guard 1 : banque obligatoire
        if (mad.getBanque() == null || mad.getBanque().getNom() == null) {
            return;
        }

        // Guard 2 : uniquement les mises à disposition de décaissement
        if (mad.getType() != Type.DECAISSEMENT) {
            log.debug("MiseADisposition {} de type {} — commission réservée aux décaissements, ignoré", mad.getNumero(), mad.getType());
            return;
        }

        // Guard 3 : uniquement les mises à disposition ENCOURS
        if (mad.getStatut() != StatutMoyenPaiement.ENCOURS) {
            return;
        }

        String nomBanque = mad.getBanque().getNom().trim();

        // Guard 4 : au moins une règle configurée pour cette banque + MiseADisposition
        if (!commissionConfigService.hasCommission(nomBanque, TransactionSource.MiseADisposition)) {
            log.debug("Aucune règle commission pour banque='{}' type=MiseADisposition — ignoré", nomBanque);
            return;
        }

        BigDecimal montant = commissionConfigService
                .resolveCommission(nomBanque, null, TransactionSource.MiseADisposition)
                .orElse(null);

        if (montant == null) {
            log.warn("Aucun montant résolu pour banque='{}', type=MiseADisposition — commission non générée", nomBanque);
            return;
        }

        // Idempotence : une seule commission par numéro de mise à disposition
        String libelle = "Commission Mise à disposition N° " + mad.getNumero();
        if (commissionRepository.existsByOperationAndLibelle(TransactionSource.MiseADisposition, libelle)) {
            log.debug("Commission déjà existante pour MiseADisposition {} — ignoré", mad.getNumero());
            return;
        }

        Commission commission = new Commission();
        commission.setMontant(montant);
        commission.setBanque(mad.getBanque());
        commission.setOperation(TransactionSource.MiseADisposition);
        commission.setDateEmission(mad.getDateEmission());
        commission.setLibelle(libelle);
        commission.setObservation(libelle);
        commission.setStatus(Status.PREVU);

        commissionRepository.save(commission);
        log.info("Commission créée — MiseADisposition N°{}, banque='{}', montant={}", mad.getNumero(), nomBanque, montant);
    }

    // ── Façade dédiée aux commissions générées automatiquement sur caution ─────

    @Override
    @Transactional
    public CommissionResponseDto creerCommissionCaution(Long cautionId, Long banqueId, BigDecimal montant,
            LocalDate dateEmission, String libelle, String observation, TypeCommission type) {

        Banque banque = banqueService.findOrThrow(banqueId);

        Commission commission = new Commission();
        commission.setBanque(banque);
        commission.setMontant(montant);
        commission.setOperation(TransactionSource.CAUTION);
        commission.setDateEmission(dateEmission);
        commission.setLibelle(libelle);
        commission.setObservation(observation);
        commission.setStatus(Status.PREVU);
        commission.setTypeCommission(type);
        // Référence par proxy — évite de charger l'entité Caution complète pour ce seul FK.
        commission.setCaution(entityManager.getReference(Caution.class, cautionId));

        Commission sauvegardee = commissionRepository.save(commission);
        log.info("Commission caution créée — id={}, cautionId={}, type={}, montant={}",
                sauvegardee.getId(), cautionId, type, montant);

        return commissionMapper.toResponseDto(sauvegardee);
    }

    @Override
    public List<CommissionResponseDto> findByCautionAndType(Long cautionId, TypeCommission type) {
        return commissionRepository.findByCaution_IdAndTypeCommission(cautionId, type)
                .stream()
                .map(commissionMapper::toResponseDto)
                .toList();
    }

    // ── Façade dédiée aux commissions générées automatiquement sur impôt/taxe ──

    @Override
    @Transactional
    public CommissionResponseDto creerCommissionSurImpotEtTaxe(Long impotEtTaxeId, Long banqueId, BigDecimal montant,
            LocalDate dateEmission, String libelle, String observation) {

        Banque banque = banqueService.findOrThrow(banqueId);

        Commission commission = new Commission();
        commission.setBanque(banque);
        commission.setMontant(montant);
        commission.setOperation(TransactionSource.IMPOT_TAXE);
        commission.setDateEmission(dateEmission);
        commission.setLibelle(libelle);
        commission.setObservation(observation);
        commission.setStatus(Status.PREVU);
        // Référence par proxy — évite de charger l'entité ImpotEtTaxe complète pour ce seul FK.
        commission.setImpotEtTaxe(entityManager.getReference(ImpotEtTaxe.class, impotEtTaxeId));

        Commission sauvegardee = commissionRepository.save(commission);
        log.info("Commission auto-générée sur impôt/taxe — id={}, impotEtTaxeId={}, montant={}",
                sauvegardee.getId(), impotEtTaxeId, montant);

        return commissionMapper.toResponseDto(sauvegardee);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean existsByCautionAndDateEmission(Long cautionId, LocalDate dateEmission) {
        return commissionRepository.existsByCaution_IdAndDateEmission(cautionId, dateEmission)
                || fusionSourceRepository.existsByCautionIdAndCommissionFusion_DateEmission(cautionId, dateEmission);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean existsCautionCommissionSansProvenance(Long banqueId, LocalDate debut, LocalDate fin) {
        return commissionRepository.existsByOperationAndBanque_IdAndDateEmissionBetweenAndCautionIsNullAndFusionProvenanceIncompleteTrue(
                TransactionSource.CAUTION, banqueId, debut, fin);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean existsByCautionAndDateEmissionBetween(Long cautionId, LocalDate debutPeriode, LocalDate finPeriode) {
        return commissionRepository.existsByCaution_IdAndDateEmissionBetween(cautionId, debutPeriode, finPeriode)
                || fusionSourceRepository.existsByCautionIdAndCommissionFusion_DateEmissionBetween(
                        cautionId, debutPeriode, finPeriode);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<CommissionResponseDto> findPrevuByCautionAndDateEmission(Long cautionId, LocalDate dateEmission) {
        return commissionRepository
                .findByCaution_IdAndDateEmissionAndStatus(cautionId, dateEmission, Status.PREVU)
                .map(commissionMapper::toResponseDto);
    }

}
