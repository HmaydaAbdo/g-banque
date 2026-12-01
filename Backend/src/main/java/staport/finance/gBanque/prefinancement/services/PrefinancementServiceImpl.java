package staport.finance.gBanque.prefinancement.services;

import java.util.Map;
import java.math.BigDecimal;
import staport.finance.gBanque.transactions.service.GardeLienTransactionService;
import java.util.Set;
import staport.finance.gBanque.transactions.enums.TransactionSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import staport.finance.gBanque.validation.services.ControleCumulRemboursementService;
import staport.finance.gBanque.validation.services.cumul.DepassementRemboursementService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import staport.finance.gBanque.LigneFonctionnelle.NatureLigneFonctionnelle.entities.NatureLigneFonctionnelle;
import staport.finance.gBanque.LigneFonctionnelle.NatureLigneFonctionnelle.services.INatureLigneFonctionnelleService;
import staport.finance.gBanque.LigneFonctionnelle.generalLignes.entities.LigneFonctionnelle;
import staport.finance.gBanque.LigneFonctionnelle.generalLignes.services.LigneFonctionnelleReader;
import staport.finance.gBanque.LigneFonctionnelle.specifiqueLignes.entities.LigneFonctionnelleSpecifique;
import staport.finance.gBanque.LigneFonctionnelle.specifiqueLignes.services.LigneFonctionnelleSpecifiqueReader;
import staport.finance.gBanque.Bank.services.IBanqueService;
import staport.finance.gBanque.audit.AuditOperation;
import staport.finance.gBanque.audit.AuditableAction;
import staport.finance.gBanque.exception.customExceptions.ResourceNotFoundException;
import staport.finance.gBanque.exception.customExceptions.ValidationException;
import staport.finance.gBanque.marches.entities.Marche;
import staport.finance.gBanque.marches.service.IMarcheService;
import staport.finance.gBanque.prefinancement.dtos.request.PrefinancementRequestDTO;
import staport.finance.gBanque.prefinancement.dtos.request.PrefinancementSearchDTO;
import staport.finance.gBanque.prefinancement.dtos.response.PrefinancementResponseDTO;
import staport.finance.gBanque.prefinancement.entities.Prefinancement;
import staport.finance.gBanque.prefinancement.enums.Status;
import staport.finance.gBanque.prefinancement.enums.Type;
import staport.finance.gBanque.prefinancement.mapper.PrefinancementMapper;
import staport.finance.gBanque.prefinancement.repository.PrefinancementRepository;
import staport.finance.gBanque.prefinancement.spec.PrefinancementSpecification;
import staport.finance.gBanque.reports.service.EtatParMarchePdfService;
import staport.finance.gBanque.reports.export.ColonneExport;
import staport.finance.gBanque.reports.export.ColonnesOperationMarche;
import staport.finance.gBanque.reports.export.FormatExport;
import staport.finance.gBanque.reports.export.TableauExport;
import staport.finance.gBanque.reports.export.TableauExportService;


import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Implémentation du service Préfinancement.
 *
 * <p>Encapsulation des domaines (architecture.md) : la résolution du {@link Marche} passe par
 * {@link IMarcheService}, la résolution de la nature de ligne fonctionnelle "PREFINANCEMENT" par
 * {@link INatureLigneFonctionnelleService} — jamais par injection directe d'un {@code Repository}
 * étranger. {@code LigneFonctionnelleReader}/{@code LigneFonctionnelleSpecifiqueReader} restent
 * inchangés (déjà des façades de lecture cross-domaine conformes).
 *
 * <p>Pas de risque de cycle de beans : {@code ILigneFonctionnelleService}/
 * {@code ILigneFonctionnelleSpecifiqueService} (injectés par {@code NatureLigneFonctionnelleService})
 * n'injectent que {@link PrefinancementReader} (bean distinct), jamais {@link IPrefinancementService}.
 *
 * <p>Anti-N+1 : {@code PrefinancementRepository.findAll} porte l'{@code @EntityGraph}
 * {@code "Prefinancement.avecAssociations"} (marché + banque du marché).
 *
 * <p>{@link IBanqueService} est injecté uniquement pour résoudre le nom de banque affiché dans le
 * résumé des filtres de {@link #exportPdf} — sans risque de cycle de bean : {@code BanqueServiceImpl}
 * ne dépend d'aucune classe du module Préfinancement (vérifié par recherche globale).
 *
 * <p>19/09/2026 : les encours de remboursement/déblocage par banque (écrans dédiés
 * {@code prefinancement-remboursements}/{@code prefinancement-deblocage}) ont été retirés — le
 * récapitulatif unifié couvre désormais la validation de cette source. {@code getRemboursementEncoursForBanque}/
 * {@code getDeblocageEncoursForBanque}/leurs exports PDF et le calcul de somme par
 * {@code EntityManager} qu'ils utilisaient seuls ont été retirés avec eux.
 */
@Service
public class PrefinancementServiceImpl implements IPrefinancementService {

    private static final Logger log = LoggerFactory.getLogger(PrefinancementServiceImpl.class);
    private static final String PREFINANCEMENT_NATURE_CODE = "PREFINANCEMENT";

    private final GardeLienTransactionService gardeLienTransaction;
    private final PrefinancementRepository prefinancementRepository;
    private final IMarcheService marcheService;
    private final IBanqueService banqueService;
    private final PrefinancementMapper prefinancementMapper;
    private final LigneFonctionnelleSpecifiqueReader ligneFonctionnelleSpecifiqueReader;
    private final INatureLigneFonctionnelleService natureLigneFonctionnelleService;
    private final LigneFonctionnelleReader ligneFonctionnelleReader;
    private final EtatParMarchePdfService etatParMarchePdfService;
    private final TableauExportService tableauExportService;
    private final ControleCumulRemboursementService controleCumulRemboursement;
    private final DepassementRemboursementService depassementRemboursementService;

    public PrefinancementServiceImpl(
            PrefinancementRepository prefinancementRepository,
            IMarcheService marcheService,
            IBanqueService banqueService,
            PrefinancementMapper prefinancementMapper,
            LigneFonctionnelleSpecifiqueReader ligneFonctionnelleSpecifiqueReader,
            INatureLigneFonctionnelleService natureLigneFonctionnelleService,
            LigneFonctionnelleReader ligneFonctionnelleReader,
            EtatParMarchePdfService etatParMarchePdfService,
            TableauExportService tableauExportService,
            ControleCumulRemboursementService controleCumulRemboursement,
            DepassementRemboursementService depassementRemboursementService,
            GardeLienTransactionService gardeLienTransaction) {
        this.gardeLienTransaction = gardeLienTransaction;
        this.controleCumulRemboursement = controleCumulRemboursement;
        this.depassementRemboursementService = depassementRemboursementService;
        this.prefinancementRepository = prefinancementRepository;
        this.marcheService = marcheService;
        this.banqueService = banqueService;
        this.prefinancementMapper = prefinancementMapper;
        this.ligneFonctionnelleSpecifiqueReader = ligneFonctionnelleSpecifiqueReader;
        this.natureLigneFonctionnelleService = natureLigneFonctionnelleService;
        this.ligneFonctionnelleReader = ligneFonctionnelleReader;
        this.etatParMarchePdfService = etatParMarchePdfService;
        this.tableauExportService = tableauExportService;
        log.info("PrefinancementServiceImpl initialisé avec succès");
    }

    @Override
    @Transactional
    @AuditableAction(operation = AuditOperation.CREATE, entity = Prefinancement.class)
    public PrefinancementResponseDTO createPrefinancement(PrefinancementRequestDTO requestDTO) throws Exception {
        log.info("Début de création d'un préfinancement pour le marché ID: {}", requestDTO.marcheId());

        Marche marche = marcheService.findOrThrow(requestDTO.marcheId());
        log.debug("Marché trouvé - Nom: {}, Numéro: {}", marche.getNom(), marche.getNumero());

        NatureLigneFonctionnelle prefiNature = getPrefinancementNature();
        LigneResult ligneResult = findActivePrefinancementLine(marche, prefiNature);

        Prefinancement prefinancement = prefinancementMapper.toEntity(requestDTO, marche);
        prefinancement.setLigneFonctionnelleSpecifique(ligneResult.specifique());
        prefinancement.setLigneFonctionnelle(ligneResult.generale());
        prefinancement.setObservation(marche.getNumero());
        prefinancement.setLibelle(marche.getNom() + " - " + prefinancement.getType());

        prefinancement = prefinancementRepository.save(prefinancement);
        log.info("Préfinancement créé avec succès - ID: {}", prefinancement.getId());

        return prefinancementMapper.toDto(prefinancement);
    }

    @Override
    @Transactional
    @AuditableAction(operation = AuditOperation.UPDATE, entity = Prefinancement.class)
    public PrefinancementResponseDTO updatePrefinancement(Long id, PrefinancementRequestDTO requestDTO) throws Exception {
        log.info("Début de mise à jour du préfinancement ID: {}", id);

        Prefinancement existingPrefinancement = prefinancementRepository.findById(id)
                .orElseThrow(() -> {
                    log.error("Préfinancement non trouvé avec l'ID: {}", id);
                    return new ResourceNotFoundException("Prefinancement not found with ID: " + id);
                });

        Marche marche = marcheService.findOrThrow(requestDTO.marcheId());
        log.debug("Marché trouvé pour mise à jour - Nom: {}, Numéro: {}", marche.getNom(), marche.getNumero());

        if (!existingPrefinancement.getMarche().getId().equals(marche.getId())) {
            log.warn("Changement de marché détecté (ancien: {}, nouveau: {}), re-validation nécessaire",
                    existingPrefinancement.getMarche().getNom(), marche.getNom());

            NatureLigneFonctionnelle prefiNature = getPrefinancementNature();
            LigneResult ligneResult = findActivePrefinancementLine(marche, prefiNature);
            existingPrefinancement.setLigneFonctionnelleSpecifique(ligneResult.specifique());
            existingPrefinancement.setLigneFonctionnelle(ligneResult.generale());
        }

        // GBAN-40 : une ligne payée compte dans les cumuls ; la modifier (montant, sens ou marché) ne doit pas faire
        // dépasser les remboursements sur les déblocages sans confirmation.
        boolean modifiePaye = existingPrefinancement.getStatus() == Status.PAYE
                && (existingPrefinancement.getMontant().compareTo(requestDTO.montant()) != 0
                    || existingPrefinancement.getType() != requestDTO.type()
                    || !existingPrefinancement.getMarche().getId().equals(marche.getId()));
        Marche ancienMarche = existingPrefinancement.getMarche();

        existingPrefinancement.setMarche(marche);
        existingPrefinancement.setDateEmission(requestDTO.dateEmission());
        existingPrefinancement.setMontant(requestDTO.montant());
        existingPrefinancement.setType(requestDTO.type());
        existingPrefinancement.setObservation(marche.getNumero());
        existingPrefinancement.setLibelle(marche.getNom() + " - " + existingPrefinancement.getType());

        if (modifiePaye) {
            boolean confirme = Boolean.TRUE.equals(requestDTO.confirmerDepassement());
            controlerCumul(marche, confirme);
            if (!ancienMarche.getId().equals(marche.getId())) {
                controlerCumul(ancienMarche, confirme);
            }
        }

        Prefinancement updatedPrefinancement = prefinancementRepository.save(existingPrefinancement);
        log.info("Préfinancement mis à jour avec succès - ID: {}", updatedPrefinancement.getId());

        return prefinancementMapper.toDto(updatedPrefinancement);
    }

    @Override
    @Transactional
    @AuditableAction(operation = AuditOperation.DELETE, entity = Prefinancement.class)
    public void deletePrefinancement(Long id) {
        log.info("Début de suppression du préfinancement ID: {}", id);

        Prefinancement prefinancement = prefinancementRepository.findById(id)
                .orElseThrow(() -> {
                    log.error("Impossible de supprimer - Préfinancement non trouvé avec l'ID: {}", id);
                    return new ResourceNotFoundException("Prefinancement not found with ID: " + id);
                });

        if (prefinancement.getStatus() != Status.PREVU) {
            log.warn("Tentative de suppression d'un préfinancement déjà réglé — id: {}", id);
            throw new ValidationException("Le préfinancement id: " + id + " est déjà réglé et ne peut plus être supprimé.");
        }

        // GBAN-42 : jamais de suppression d'une opération déjà liée à une transaction de rapprochement.
        gardeLienTransaction.exigerSansTransaction(Set.of(TransactionSource.PREFINANCEMENT), id);
        prefinancementRepository.deleteById(id);
        log.info("Préfinancement supprimé avec succès - ID: {}", id);
    }

    @Override
    @Transactional(readOnly = true)
    public PrefinancementResponseDTO findById(Long id) {
        Prefinancement prefinancement = prefinancementRepository.findById(id)
                .orElseThrow(() -> {
                    log.error("Préfinancement non trouvé avec l'ID: {}", id);
                    return new ResourceNotFoundException("Prefinancement not found with ID: " + id);
                });

        return prefinancementMapper.toDto(prefinancement);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<PrefinancementResponseDTO> findAll(PrefinancementSearchDTO searchDTO, Pageable pageable) {
        log.info("Recherche de préfinancement avec critères - Marché ID: {}, Banque ID: {}, Type: {}, Statut: {}",
                searchDTO.marcheId(), searchDTO.banqueId(), searchDTO.type(), searchDTO.status());

        Specification<Prefinancement> spec = PrefinancementSpecification.searchByCriteria(searchDTO);

        Page<Prefinancement> prefinancementPage = prefinancementRepository.findAll(spec,
                pageable.getSort().isSorted() ? pageable
                        : PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), Sort.by(Sort.Direction.ASC, "id")));

        log.info("Recherche terminée - {} enregistrement(s) trouvé(s) sur {} page(s)",
                prefinancementPage.getTotalElements(), prefinancementPage.getTotalPages());

        Map<Long, BigDecimal> depassements = depassementRemboursementService.partsParLigne(TransactionSource.PREFINANCEMENT,
                prefinancementPage.getContent().stream().filter(l -> l.getType() == Type.REMBOURSEMENT && l.getStatus() == Status.PAYE)
                        .map(Prefinancement::getMarche).toList());
        return prefinancementPage.map(l -> prefinancementMapper.toDto(l).avecDepassement(depassements.get(l.getId())));
    }

    // ── Export PDF / Excel ────────────────────────────────────────────────────

    /** Colonnes exportables, dans l'ordre de la liste ; clés alignées sur {@code PREFINANCEMENT_COLONNES_EXPORT} du frontend. */
    static final List<ColonneExport<Prefinancement>> COLONNES_EXPORT = List.of(
            ColonneExport.centre("id", "ID", 4f, x -> x.getId() != null ? String.valueOf(x.getId()) : null),
            ColonneExport.texte("marche", "Marché", 12f, x -> x.getMarche() != null ? x.getMarche().getNumero() : null),
            ColonneExport.texte("banque", "Banque", 11f, x -> x.getMarche() != null && x.getMarche().getBanque() != null ? x.getMarche().getBanque().getNom() : null),
            ColonneExport.montant("montant", "Montant (MAD)", 10f, Prefinancement::getMontant),
            ColonneExport.texte("observation", "Observation", 14f, Prefinancement::getObservation),
            ColonneExport.date("dateEmission", "Date d'émission", 8f, Prefinancement::getDateEmission),
            ColonneExport.date("dateOperation", "Date d'opération", 8f, Prefinancement::getDateOperation),
            ColonneExport.date("dateValeur", "Date de valeur", 8f, Prefinancement::getDateValeur),
            ColonnesOperationMarche.type(Prefinancement::getType),
            ColonnesOperationMarche.statut(Prefinancement::getStatus));

    @Override
    @Transactional(readOnly = true)
    public byte[] exporter(PrefinancementSearchDTO searchDTO, FormatExport format, List<String> colonnes) {
        log.info("Export {} des préfinancements — critères: {}, colonnes: {}", format, searchDTO, colonnes);
        List<Prefinancement> rows = prefinancementRepository.findAll(PrefinancementSpecification.searchByCriteria(searchDTO),
                Sort.by(Sort.Direction.DESC, "dateEmission").and(Sort.by("id")));
        TableauExport<Prefinancement> export = new TableauExport<>("État des Préfinancements", "Préfinancements", "préfinancement(s)",
                buildFilterSummary(searchDTO), rows);
        return tableauExportService.exporter(format, export, TableauExportService.selectionner(COLONNES_EXPORT, colonnes));
    }

    @Override
    @Transactional(readOnly = true)
    public byte[] exportGlobalPdf() {
        return etatParMarchePdfService.generer("État global des Préfinancements", List.of(), toLignes(prefinancementRepository.findAll()));
    }

    @Override
    @Transactional(readOnly = true)
    public List<EtatParMarchePdfService.Ligne> lignesEtatMarche(Long marcheId) {
        return toLignes(prefinancementRepository.findByMarche(marcheService.findOrThrow(marcheId)));
    }

    private List<EtatParMarchePdfService.Ligne> toLignes(List<Prefinancement> rows) {
        return rows.stream()
                .map(x -> new EtatParMarchePdfService.Ligne(x.getMarche(),
                        x.getMarche() == null || x.getMarche().getBanque() == null ? "—" : x.getMarche().getBanque().getNom(),
                        x.getType() == Type.DEBLOCAGE, x.getMontant(), x.getDateValeur(), x.getDateEmission(),
                        x.getStatus() == Status.PAYE))
                .toList();
    }

    private List<String> buildFilterSummary(PrefinancementSearchDTO criteria) {
        List<String> lines = new ArrayList<>();
        if (criteria == null) return lines;

        if (criteria.marcheId() != null) {
            try {
                lines.add("Marché : " + marcheService.findOrThrow(criteria.marcheId()).getNumero());
            } catch (ResourceNotFoundException ignored) { /* filtre obsolète — ignoré pour l'affichage */ }
        }
        if (criteria.banqueId() != null) {
            try {
                lines.add("Banque : " + banqueService.findOrThrow(criteria.banqueId()).getNom());
            } catch (ResourceNotFoundException ignored) { /* filtre obsolète — ignoré pour l'affichage */ }
        }
        if (criteria.type() != null)
            lines.add("Type : " + ColonnesOperationMarche.libelle(criteria.type()));
        if (criteria.status() != null)
            lines.add("Statut : " + ColonnesOperationMarche.libelle(criteria.status()));
        ColonnesOperationMarche.plage(lines, "Date d'émission", criteria.dateEmissionFrom(), criteria.dateEmissionTo());
        ColonnesOperationMarche.plage(lines, "Date d'opération", criteria.dateOperationFrom(), criteria.dateOperationTo());
        ColonnesOperationMarche.plage(lines, "Date de valeur", criteria.dateValeurFrom(), criteria.dateValeurTo());

        return lines;
    }

    private NatureLigneFonctionnelle getPrefinancementNature() {
        log.debug("Recherche de la nature de ligne fonctionnelle Préfinancement (code={})", PREFINANCEMENT_NATURE_CODE);
        return natureLigneFonctionnelleService.findByCode(PREFINANCEMENT_NATURE_CODE)
                .orElseThrow(() -> {
                    log.error("Nature de ligne fonctionnelle 'PREFINANCEMENT' introuvable en base");
                    return new ResourceNotFoundException(
                            "Nature de ligne fonctionnelle PREFINANCEMENT introuvable. " +
                            "Vérifiez la table nature_ligne_fonctionnelle."
                    );
                });
    }

    /**
     * Recherche et retourne la ligne fonctionnelle Préfinancement active pour un marché.
     * Priorité : spécifique > générale liée au marché.
     * Lève une exception si aucune ligne n'est trouvée.
     */
    private LigneResult findActivePrefinancementLine(Marche marche, NatureLigneFonctionnelle prefiNature) throws Exception {
        log.debug("Recherche d'une ligne Préfinancement active pour le marché ID: {}", marche.getId());

        Optional<LigneFonctionnelleSpecifique> ligneSpecifique =
                ligneFonctionnelleSpecifiqueReader.findByMarcheAndNatureLigneFonctionnelleAndActifTrue(marche, prefiNature);
        if (ligneSpecifique.isPresent()) {
            log.info("Ligne spécifique Préfinancement active trouvée pour le marché '{}' (ID: {})",
                    marche.getNom(), ligneSpecifique.get().getId());
            return new LigneResult(ligneSpecifique.get(), null);
        }

        Optional<LigneFonctionnelle> ligneGenerale =
                ligneFonctionnelleReader.findActiveLineForMarche(marche.getId(), prefiNature.getId());
        if (ligneGenerale.isPresent()) {
            log.info("Ligne générale Préfinancement active trouvée pour le marché '{}' (ID: {})",
                    marche.getNom(), ligneGenerale.get().getId());
            return new LigneResult(null, ligneGenerale.get());
        }

        log.error("Aucune ligne Préfinancement active pour le marché '{}'", marche.getNom());
        throw new Exception(
                "Impossible de créer un Préfinancement. Le marché '" + marche.getNom() +
                "' n'est associé à aucune ligne fonctionnelle Préfinancement active " +
                "(ni spécifique, ni générale liée à ce marché)."
        );
    }

    /** Résultat de la recherche de ligne : exactement l'une des deux est non-null. */
    private record LigneResult(LigneFonctionnelleSpecifique specifique, LigneFonctionnelle generale) {}

    /** Cumul des remboursements payés du marché (modifications comprises, déjà en base de session) comparé aux déblocages payés. */
    private void controlerCumul(Marche marche, boolean confirme) {
        controleCumulRemboursement.verifier(
                prefinancementRepository.sumMontantPayeTotal(marche, Type.DEBLOCAGE),
                prefinancementRepository.sumMontantPayeTotal(marche, Type.REMBOURSEMENT),
                confirme);
    }
}
