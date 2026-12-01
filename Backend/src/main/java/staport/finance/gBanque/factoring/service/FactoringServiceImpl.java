package staport.finance.gBanque.factoring.service;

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
import staport.finance.gBanque.audit.AuditOperation;
import staport.finance.gBanque.audit.AuditableAction;
import staport.finance.gBanque.exception.customExceptions.ResourceNotFoundException;
import staport.finance.gBanque.exception.customExceptions.ValidationException;
import staport.finance.gBanque.factoring.dtos.request.FactoringRequestDto;
import staport.finance.gBanque.factoring.dtos.request.FactoringSearchDto;
import staport.finance.gBanque.factoring.dtos.response.FactoringResponseDto;
import staport.finance.gBanque.factoring.entities.Factoring;
import staport.finance.gBanque.factoring.mapper.FactoringMapper;
import staport.finance.gBanque.factoring.repository.FactoringRepository;
import staport.finance.gBanque.factoring.spec.FactoringSpec;
import staport.finance.gBanque.marches.entities.Marche;
import staport.finance.gBanque.marches.service.IMarcheService;
import staport.finance.gBanque.Bank.services.IBanqueService;
import staport.finance.gBanque.prefinancement.enums.Status;
import staport.finance.gBanque.prefinancement.enums.Type;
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
 * Implémentation du service Factoring.
 *
 * <p>Encapsulation des domaines (architecture.md) : la résolution du {@link Marche} passe par
 * {@link IMarcheService}, la résolution de la nature de ligne fonctionnelle "FACTORING" par
 * {@link INatureLigneFonctionnelleService} — jamais par injection directe d'un {@code Repository}
 * étranger. {@code LigneFonctionnelleReader}/{@code LigneFonctionnelleSpecifiqueReader} restent
 * inchangés (déjà des façades de lecture cross-domaine conformes).
 *
 * <p>Anti-N+1 : {@code FactoringRepository.findAll} porte l'{@code @EntityGraph}
 * {@code "Factoring.avecAssociations"} (marché + banque du marché).
 *
 * <p>{@link IBanqueService} est injecté uniquement pour résoudre le nom de banque affiché dans le
 * résumé des filtres de {@link #exportPdf} — sans risque de cycle de bean : {@code BanqueServiceImpl}
 * ne dépend d'aucune classe du module Factoring (vérifié par recherche globale).
 *
 * <p>19/09/2026 : les encours de remboursement/déblocage par banque (écrans dédiés
 * {@code factoring-remboursement}/{@code factoring-deblocage}) ont été retirés — le récapitulatif
 * unifié couvre désormais la validation de cette source. {@code getRemboursementEncoursForBanque}/
 * {@code getDeblocageEncoursForBanque}/leurs exports PDF et le calcul de somme par
 * {@code EntityManager} qu'ils utilisaient seuls ont été retirés avec eux.
 */
@Service
public class FactoringServiceImpl implements IFactoringService {

    private static final Logger log = LoggerFactory.getLogger(FactoringServiceImpl.class);
    private static final String FACTORING_NATURE_CODE = "FACTORING";

    private final GardeLienTransactionService gardeLienTransaction;
    private final FactoringRepository factoringRepository;
    private final IMarcheService marcheService;
    private final IBanqueService banqueService;
    private final FactoringMapper factoringMapper;
    private final LigneFonctionnelleSpecifiqueReader ligneFonctionnelleSpecifiqueReader;
    private final LigneFonctionnelleReader ligneFonctionnelleReader;
    private final INatureLigneFonctionnelleService natureLigneFonctionnelleService;
    private final EtatParMarchePdfService etatParMarchePdfService;
    private final TableauExportService tableauExportService;
    private final ControleCumulRemboursementService controleCumulRemboursement;
    private final DepassementRemboursementService depassementRemboursementService;

    public FactoringServiceImpl(FactoringRepository factoringRepository,
                                 IMarcheService marcheService,
                                 IBanqueService banqueService,
                                 FactoringMapper factoringMapper,
                                 LigneFonctionnelleSpecifiqueReader ligneFonctionnelleSpecifiqueReader,
                                 LigneFonctionnelleReader ligneFonctionnelleReader,
                                 INatureLigneFonctionnelleService natureLigneFonctionnelleService,
                                 EtatParMarchePdfService etatParMarchePdfService,
                                 TableauExportService tableauExportService,
            ControleCumulRemboursementService controleCumulRemboursement,
            DepassementRemboursementService depassementRemboursementService,
            GardeLienTransactionService gardeLienTransaction) {
        this.gardeLienTransaction = gardeLienTransaction;
        this.controleCumulRemboursement = controleCumulRemboursement;
        this.depassementRemboursementService = depassementRemboursementService;
        this.factoringRepository = factoringRepository;
        this.marcheService = marcheService;
        this.banqueService = banqueService;
        this.factoringMapper = factoringMapper;
        this.ligneFonctionnelleSpecifiqueReader = ligneFonctionnelleSpecifiqueReader;
        this.ligneFonctionnelleReader = ligneFonctionnelleReader;
        this.natureLigneFonctionnelleService = natureLigneFonctionnelleService;
        this.etatParMarchePdfService = etatParMarchePdfService;
        this.tableauExportService = tableauExportService;
        log.info("FactoringServiceImpl initialisé avec succès");
    }

    @Override
    @Transactional
    @AuditableAction(operation = AuditOperation.CREATE, entity = Factoring.class)
    public FactoringResponseDto createFactoring(FactoringRequestDto requestDTO) throws Exception {
        log.info("Début de la création d'un factoring pour le marché ID: {}", requestDTO.marcheId());

        Marche marche = marcheService.findOrThrow(requestDTO.marcheId());
        log.debug("Marché récupéré: {} (Numéro: {})", marche.getNom(), marche.getNumero());

        NatureLigneFonctionnelle factoringNature = getFactoringNature();
        LigneResult ligneResult = findActiveFactoringLine(marche, factoringNature);

        Factoring factoring = factoringMapper.toEntity(requestDTO, marche);
        factoring.setLigneFonctionnelleSpecifique(ligneResult.specifique());
        factoring.setLigneFonctionnelle(ligneResult.generale());
        factoring.setObservation(marche.getNumero());
        factoring.setLibelle(marche.getNom() + " - " + factoring.getType());
        factoring = factoringRepository.save(factoring);

        log.info("Factoring créé avec succès - ID: {}", factoring.getId());

        return factoringMapper.toDto(factoring);
    }

    @Override
    @Transactional
    @AuditableAction(operation = AuditOperation.UPDATE, entity = Factoring.class)
    public FactoringResponseDto updateFactoring(Long id, FactoringRequestDto requestDTO) throws Exception {
        log.info("Début de la modification du factoring ID: {}", id);

        Factoring existingFactoring = factoringRepository.findById(id)
                .orElseThrow(() -> {
                    log.error("Factoring non trouvé avec l'ID: {}", id);
                    return new ResourceNotFoundException("Factoring not found with ID: " + id);
                });

        Marche marche = marcheService.findOrThrow(requestDTO.marcheId());
        log.debug("Marché récupéré pour la mise à jour: {}", marche.getNom());

        if (!existingFactoring.getMarche().getId().equals(marche.getId())) {
            log.warn("Changement de marché détecté (ancien: {}, nouveau: {}), re-validation nécessaire",
                    existingFactoring.getMarche().getNom(), marche.getNom());

            NatureLigneFonctionnelle factoringNature = getFactoringNature();
            LigneResult ligneResult = findActiveFactoringLine(marche, factoringNature);
            existingFactoring.setLigneFonctionnelleSpecifique(ligneResult.specifique());
            existingFactoring.setLigneFonctionnelle(ligneResult.generale());
        }

        // GBAN-40 : une ligne payée compte dans les cumuls ; la modifier (montant, sens ou marché) ne doit pas faire
        // dépasser les remboursements sur les déblocages sans confirmation.
        boolean modifiePaye = existingFactoring.getStatus() == Status.PAYE
                && (existingFactoring.getMontant().compareTo(requestDTO.montant()) != 0
                    || existingFactoring.getType() != requestDTO.type()
                    || !existingFactoring.getMarche().getId().equals(marche.getId()));
        Marche ancienMarche = existingFactoring.getMarche();

        existingFactoring.setMarche(marche);
        existingFactoring.setDateEmission(requestDTO.dateEmission());
        existingFactoring.setMontant(requestDTO.montant());
        existingFactoring.setType(requestDTO.type());
        existingFactoring.setObservation(marche.getNumero());
        existingFactoring.setLibelle(marche.getNom() + " - " + existingFactoring.getType());

        if (modifiePaye) {
            boolean confirme = Boolean.TRUE.equals(requestDTO.confirmerDepassement());
            controlerCumul(marche, confirme);
            if (!ancienMarche.getId().equals(marche.getId())) {
                controlerCumul(ancienMarche, confirme);
            }
        }

        Factoring updatedFactoring = factoringRepository.save(existingFactoring);
        log.info("Factoring modifié avec succès - ID: {}", id);

        return factoringMapper.toDto(updatedFactoring);
    }

    @Override
    @Transactional
    @AuditableAction(operation = AuditOperation.DELETE, entity = Factoring.class)
    public void deleteFactoring(Long id) {
        log.info("Tentative de suppression du factoring ID: {}", id);

        Factoring factoring = factoringRepository.findById(id)
                .orElseThrow(() -> {
                    log.error("Impossible de supprimer - Factoring non trouvé avec l'ID: {}", id);
                    return new ResourceNotFoundException("Factoring not found with ID: " + id);
                });

        if (factoring.getStatus() != Status.PREVU) {
            log.warn("Tentative de suppression d'un factoring déjà réglé — id: {}", id);
            throw new ValidationException("Le factoring id: " + id + " est déjà réglé et ne peut plus être supprimé.");
        }

        // GBAN-42 : jamais de suppression d'une opération déjà liée à une transaction de rapprochement.
        gardeLienTransaction.exigerSansTransaction(Set.of(TransactionSource.FACTORING), id);
        factoringRepository.deleteById(id);
        log.info("Factoring ID: {} supprimé avec succès", id);
    }

    @Override
    @Transactional(readOnly = true)
    public FactoringResponseDto findById(Long id) {
        Factoring factoring = factoringRepository.findById(id)
                .orElseThrow(() -> {
                    log.error("Factoring non trouvé avec l'ID: {}", id);
                    return new ResourceNotFoundException("Factoring not found with ID: " + id);
                });

        return factoringMapper.toDto(factoring);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<FactoringResponseDto> findAll(FactoringSearchDto searchDTO, Pageable pageable) {
        log.info("Recherche de factorings avec critères: {}", searchDTO);

        Specification<Factoring> spec = FactoringSpec.searchByCriteria(searchDTO);
        Page<Factoring> factoringPage = factoringRepository.findAll(spec,
                pageable.getSort().isSorted() ? pageable
                        : PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), Sort.by(Sort.Direction.ASC, "id")));

        log.info("Recherche terminée - {} résultat(s) trouvé(s) sur {} élément(s) au total",
                factoringPage.getNumberOfElements(), factoringPage.getTotalElements());

        Map<Long, BigDecimal> depassements = depassementRemboursementService.partsParLigne(TransactionSource.FACTORING,
                factoringPage.getContent().stream().filter(l -> l.getType() == Type.REMBOURSEMENT && l.getStatus() == Status.PAYE)
                        .map(Factoring::getMarche).toList());
        return factoringPage.map(l -> factoringMapper.toDto(l).avecDepassement(depassements.get(l.getId())));
    }

    // ── Export PDF / Excel ────────────────────────────────────────────────────

    /** Colonnes exportables, dans l'ordre de la liste ; clés alignées sur {@code FACTORING_COLONNES_EXPORT} du frontend. */
    static final List<ColonneExport<Factoring>> COLONNES_EXPORT = List.of(
            ColonneExport.centre("id", "ID", 4f, x -> x.getId() != null ? String.valueOf(x.getId()) : null),
            ColonneExport.texte("marche", "Marché", 12f, x -> x.getMarche() != null ? x.getMarche().getNumero() : null),
            ColonneExport.texte("banque", "Banque", 11f, x -> x.getMarche() != null && x.getMarche().getBanque() != null ? x.getMarche().getBanque().getNom() : null),
            ColonneExport.montant("montant", "Montant (MAD)", 10f, Factoring::getMontant),
            ColonneExport.texte("observation", "Observation", 14f, Factoring::getObservation),
            ColonneExport.date("dateEmission", "Date d'émission", 8f, Factoring::getDateEmission),
            ColonneExport.date("dateOperation", "Date d'opération", 8f, Factoring::getDateOperation),
            ColonneExport.date("dateValeur", "Date de valeur", 8f, Factoring::getDateValeur),
            ColonnesOperationMarche.type(Factoring::getType),
            ColonnesOperationMarche.statut(Factoring::getStatus));

    @Override
    @Transactional(readOnly = true)
    public byte[] exporter(FactoringSearchDto searchDTO, FormatExport format, List<String> colonnes) {
        log.info("Export {} des factorings — critères: {}, colonnes: {}", format, searchDTO, colonnes);
        List<Factoring> rows = factoringRepository.findAll(FactoringSpec.searchByCriteria(searchDTO),
                Sort.by(Sort.Direction.DESC, "dateEmission").and(Sort.by("id")));
        TableauExport<Factoring> export = new TableauExport<>("État des Factorings", "Factoring", "factoring(s)",
                buildFilterSummary(searchDTO), rows);
        return tableauExportService.exporter(format, export, TableauExportService.selectionner(COLONNES_EXPORT, colonnes));
    }

    @Override
    @Transactional(readOnly = true)
    public byte[] exportGlobalPdf() {
        return etatParMarchePdfService.generer("État global des Factorings", List.of(), toLignes(factoringRepository.findAll()));
    }

    @Override
    @Transactional(readOnly = true)
    public List<EtatParMarchePdfService.Ligne> lignesEtatMarche(Long marcheId) {
        return toLignes(factoringRepository.findByMarche(marcheService.findOrThrow(marcheId)));
    }

    private List<EtatParMarchePdfService.Ligne> toLignes(List<Factoring> rows) {
        return rows.stream()
                .map(x -> new EtatParMarchePdfService.Ligne(x.getMarche(),
                        x.getMarche() == null || x.getMarche().getBanque() == null ? "—" : x.getMarche().getBanque().getNom(),
                        x.getType() == Type.DEBLOCAGE, x.getMontant(), x.getDateValeur(), x.getDateEmission(),
                        x.getStatus() == Status.PAYE))
                .toList();
    }

    private List<String> buildFilterSummary(FactoringSearchDto criteria) {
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

    private NatureLigneFonctionnelle getFactoringNature() {
        log.debug("Recherche de la nature de ligne fonctionnelle Factoring (code={})", FACTORING_NATURE_CODE);
        return natureLigneFonctionnelleService.findByCode(FACTORING_NATURE_CODE)
                .orElseThrow(() -> {
                    log.error("Nature de ligne fonctionnelle 'FACTORING' introuvable en base");
                    return new ResourceNotFoundException(
                            "Nature de ligne fonctionnelle FACTORING introuvable. " +
                            "Vérifiez la table nature_ligne_fonctionnelle."
                    );
                });
    }

    /**
     * Recherche et retourne la ligne fonctionnelle Factoring active pour un marché.
     * Priorité : spécifique > générale liée au marché.
     * Lève une exception si aucune ligne n'est trouvée.
     */
    private LigneResult findActiveFactoringLine(Marche marche, NatureLigneFonctionnelle factoringNature) throws Exception {
        log.debug("Recherche d'une ligne Factoring active pour le marché '{}' (ID: {})", marche.getNom(), marche.getId());

        Optional<LigneFonctionnelleSpecifique> ligneSpecifique =
                ligneFonctionnelleSpecifiqueReader.findByMarcheAndNatureLigneFonctionnelleAndActifTrue(marche, factoringNature);
        if (ligneSpecifique.isPresent()) {
            log.info("Ligne spécifique Factoring active trouvée pour le marché '{}' (ID: {})",
                    marche.getNom(), ligneSpecifique.get().getId());
            return new LigneResult(ligneSpecifique.get(), null);
        }

        Optional<LigneFonctionnelle> ligneGenerale =
                ligneFonctionnelleReader.findActiveLineForMarche(marche.getId(), factoringNature.getId());
        if (ligneGenerale.isPresent()) {
            log.info("Ligne générale Factoring active trouvée pour le marché '{}' (ID: {})",
                    marche.getNom(), ligneGenerale.get().getId());
            return new LigneResult(null, ligneGenerale.get());
        }

        log.error("Aucune ligne Factoring active pour le marché '{}'", marche.getNom());
        throw new Exception(
                "Impossible de créer un factoring. Le marché '" + marche.getNom() +
                "' n'est associé à aucune ligne fonctionnelle Factoring active " +
                "(ni spécifique, ni générale liée à ce marché)."
        );
    }

    /** Résultat de la recherche de ligne : exactement l'une des deux est non-null. */
    private record LigneResult(LigneFonctionnelleSpecifique specifique, LigneFonctionnelle generale) {}

    /** Cumul des remboursements payés du marché (modifications comprises, déjà en base de session) comparé aux déblocages payés. */
    private void controlerCumul(Marche marche, boolean confirme) {
        controleCumulRemboursement.verifier(
                factoringRepository.sumMontantPayeTotal(marche, Type.DEBLOCAGE),
                factoringRepository.sumMontantPayeTotal(marche, Type.REMBOURSEMENT),
                confirme);
    }
}
