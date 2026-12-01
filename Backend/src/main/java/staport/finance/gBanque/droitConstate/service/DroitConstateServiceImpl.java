package staport.finance.gBanque.droitConstate.service;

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
import staport.finance.gBanque.Bank.entities.Banque;
import staport.finance.gBanque.Bank.services.IBanqueService;
import staport.finance.gBanque.LigneFonctionnelle.NatureLigneFonctionnelle.entities.NatureLigneFonctionnelle;
import staport.finance.gBanque.LigneFonctionnelle.NatureLigneFonctionnelle.services.INatureLigneFonctionnelleService;
import staport.finance.gBanque.LigneFonctionnelle.generalLignes.entities.LigneFonctionnelle;
import staport.finance.gBanque.LigneFonctionnelle.generalLignes.services.LigneFonctionnelleReader;
import staport.finance.gBanque.LigneFonctionnelle.specifiqueLignes.entities.LigneFonctionnelleSpecifique;
import staport.finance.gBanque.LigneFonctionnelle.specifiqueLignes.services.LigneFonctionnelleSpecifiqueReader;
import staport.finance.gBanque.audit.AuditOperation;
import staport.finance.gBanque.audit.AuditableAction;
import staport.finance.gBanque.droitConstate.dtos.request.DroitConstateRequestDto;
import staport.finance.gBanque.droitConstate.dtos.request.DroitConstateSearchDto;
import staport.finance.gBanque.droitConstate.dtos.response.DroitConstateResponseDto;
import staport.finance.gBanque.droitConstate.entities.DroitConstate;
import staport.finance.gBanque.droitConstate.mapper.DroitConstateMapper;
import staport.finance.gBanque.droitConstate.repositories.DroitConstateRepository;
import staport.finance.gBanque.droitConstate.spec.DroitConstateSpec;
import staport.finance.gBanque.exception.customExceptions.ValidationException;
import staport.finance.gBanque.exception.customExceptions.ResourceNotFoundException;
import staport.finance.gBanque.marches.entities.Marche;
import staport.finance.gBanque.marches.service.IMarcheService;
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
 * Implémentation du service Droit Constaté.
 *
 * <p>Encapsulation des domaines (architecture.md) : la résolution du {@link Marche} passe par
 * {@link IMarcheService}, celle de la {@link Banque} (champ direct, indépendant de
 * {@code marche.banque}) par {@link IBanqueService}, et la résolution de la nature de ligne
 * fonctionnelle "DROIT_CONSTATE" par {@link INatureLigneFonctionnelleService} — jamais par
 * injection directe d'un {@code Repository} étranger. {@code LigneFonctionnelleReader}/
 * {@code LigneFonctionnelleSpecifiqueReader} restent inchangés (déjà des façades de lecture
 * cross-domaine conformes).
 *
 * <p>Anti-N+1 : {@code DroitConstateRepository.findAll} porte l'{@code @EntityGraph}
 * {@code "DroitConstate.avecAssociations"} (marché + banque directe).
 *
 * <p>19/09/2026 : les encours de remboursement/déblocage par banque (écrans dédiés
 * {@code droit-constate-remboursements}/{@code droit-constate-deblocage}) ont été retirés — le
 * récapitulatif unifié couvre désormais la validation de cette source. {@code getRemboursementEncoursForBanque}/
 * {@code getDeblocageEncoursForBanque}/leurs exports PDF et le calcul de somme par
 * {@code EntityManager} qu'ils utilisaient seuls ont été retirés avec eux.
 */
@Service
public class DroitConstateServiceImpl implements IDroitConstateService {

    private static final Logger log = LoggerFactory.getLogger(DroitConstateServiceImpl.class);
    private static final String DROIT_CONSTATE_NATURE_CODE = "DROIT_CONSTATE";

    private final GardeLienTransactionService gardeLienTransaction;
    private final DroitConstateRepository droitConstateRepository;
    private final DroitConstateMapper droitConstateMapper;
    private final IMarcheService marcheService;
    private final IBanqueService banqueService;
    private final INatureLigneFonctionnelleService natureLigneFonctionnelleService;
    private final LigneFonctionnelleSpecifiqueReader ligneFonctionnelleSpecifiqueReader;
    private final LigneFonctionnelleReader ligneFonctionnelleReader;
    private final EtatParMarchePdfService etatParMarchePdfService;
    private final TableauExportService tableauExportService;
    private final ControleCumulRemboursementService controleCumulRemboursement;
    private final DepassementRemboursementService depassementRemboursementService;

    public DroitConstateServiceImpl(DroitConstateRepository droitConstateRepository,
                                     DroitConstateMapper droitConstateMapper,
                                     IMarcheService marcheService,
                                     IBanqueService banqueService,
                                     INatureLigneFonctionnelleService natureLigneFonctionnelleService,
                                     LigneFonctionnelleSpecifiqueReader ligneFonctionnelleSpecifiqueReader,
                                     LigneFonctionnelleReader ligneFonctionnelleReader,
                                     EtatParMarchePdfService etatParMarchePdfService,
                                     TableauExportService tableauExportService,
            ControleCumulRemboursementService controleCumulRemboursement,
            DepassementRemboursementService depassementRemboursementService,
            GardeLienTransactionService gardeLienTransaction) {
        this.gardeLienTransaction = gardeLienTransaction;
        this.controleCumulRemboursement = controleCumulRemboursement;
        this.depassementRemboursementService = depassementRemboursementService;
        this.droitConstateRepository = droitConstateRepository;
        this.droitConstateMapper = droitConstateMapper;
        this.marcheService = marcheService;
        this.banqueService = banqueService;
        this.natureLigneFonctionnelleService = natureLigneFonctionnelleService;
        this.ligneFonctionnelleSpecifiqueReader = ligneFonctionnelleSpecifiqueReader;
        this.ligneFonctionnelleReader = ligneFonctionnelleReader;
        this.etatParMarchePdfService = etatParMarchePdfService;
        this.tableauExportService = tableauExportService;
    }

    @Override
    @Transactional
    @AuditableAction(operation = AuditOperation.CREATE, entity = DroitConstate.class)
    public DroitConstateResponseDto createDroitConstate(DroitConstateRequestDto requestDTO) throws Exception {
        log.info("Début de la création d'un droit constaté pour le marché ID: {}", requestDTO.marcheId());

        Marche marche = marcheService.findOrThrow(requestDTO.marcheId());
        log.debug("Marché récupéré: {} (Numéro: {})", marche.getNom(), marche.getNumero());

        NatureLigneFonctionnelle dcNature = getDroitConstateNature();
        LigneResult ligneResult = findActiveDroitConstateLine(marche, dcNature);

        Banque banque = banqueService.findOrThrow(requestDTO.banqueId());
        log.debug("Banque résolue pour le DC: {} (ID: {})", banque.getNom(), banque.getId());

        DroitConstate droitConstate = droitConstateMapper.toEntity(requestDTO, marche, banque);
        droitConstate.setLigneFonctionnelleSpecifique(ligneResult.specifique());
        droitConstate.setLigneFonctionnelle(ligneResult.generale());
        droitConstate.setObservation(marche.getNumero());
        droitConstate.setLibelle(marche.getNom() + " - " + droitConstate.getType());

        droitConstate = droitConstateRepository.save(droitConstate);
        log.info("Droit constaté créé avec succès - ID: {}", droitConstate.getId());

        return droitConstateMapper.toDto(droitConstate);
    }

    @Override
    @Transactional
    @AuditableAction(operation = AuditOperation.UPDATE, entity = DroitConstate.class)
    public DroitConstateResponseDto updateDroitConstate(Long id, DroitConstateRequestDto requestDTO) throws Exception {
        log.info("Début de la modification du droit constaté ID: {}", id);

        DroitConstate existingDroitConstate = droitConstateRepository.findById(id)
                .orElseThrow(() -> {
                    log.error("Droit constaté non trouvé avec l'ID: {}", id);
                    return new ResourceNotFoundException("Droit constaté not found with ID: " + id);
                });

        Marche marche = marcheService.findOrThrow(requestDTO.marcheId());
        log.debug("Marché récupéré pour la mise à jour: {}", marche.getNom());

        if (!existingDroitConstate.getMarche().getId().equals(marche.getId())) {
            log.warn("Changement de marché détecté (ancien: {}, nouveau: {}), re-validation nécessaire",
                    existingDroitConstate.getMarche().getNom(), marche.getNom());

            LigneResult ligneResult = findActiveDroitConstateLine(marche, getDroitConstateNature());
            existingDroitConstate.setLigneFonctionnelleSpecifique(ligneResult.specifique());
            existingDroitConstate.setLigneFonctionnelle(ligneResult.generale());
        }

        Banque banque = banqueService.findOrThrow(requestDTO.banqueId());
        log.debug("Banque résolue pour la mise à jour du DC: {} (ID: {})", banque.getNom(), banque.getId());

        // GBAN-40 : une ligne payée compte dans les cumuls ; la modifier (montant, sens ou marché) ne doit pas faire
        // dépasser les remboursements sur les déblocages sans confirmation.
        boolean modifiePaye = existingDroitConstate.getStatus() == Status.PAYE
                && (existingDroitConstate.getMontant().compareTo(requestDTO.montant()) != 0
                    || existingDroitConstate.getType() != requestDTO.type()
                    || !existingDroitConstate.getMarche().getId().equals(marche.getId()));
        Marche ancienMarche = existingDroitConstate.getMarche();

        existingDroitConstate.setMarche(marche);
        existingDroitConstate.setBanque(banque);
        existingDroitConstate.setDateEmission(requestDTO.dateEmission());
        existingDroitConstate.setMontant(requestDTO.montant());
        existingDroitConstate.setType(requestDTO.type());
        existingDroitConstate.setObservation(marche.getNumero());
        existingDroitConstate.setLibelle(marche.getNom() + " - " + existingDroitConstate.getType());

        if (modifiePaye) {
            boolean confirme = Boolean.TRUE.equals(requestDTO.confirmerDepassement());
            controlerCumul(marche, confirme);
            if (!ancienMarche.getId().equals(marche.getId())) {
                controlerCumul(ancienMarche, confirme);
            }
        }

        DroitConstate updatedDroitConstate = droitConstateRepository.save(existingDroitConstate);
        log.info("Droit constaté modifié avec succès - ID: {}", id);

        return droitConstateMapper.toDto(updatedDroitConstate);
    }

    @Override
    @Transactional
    @AuditableAction(operation = AuditOperation.DELETE, entity = DroitConstate.class)
    public void deleteDroitConstate(Long id) {
        log.info("Tentative de suppression du droit constaté ID: {}", id);

        DroitConstate droitConstate = droitConstateRepository.findById(id)
                .orElseThrow(() -> {
                    log.error("Impossible de supprimer - Droit constaté non trouvé avec l'ID: {}", id);
                    return new ResourceNotFoundException("Droit constate not found with ID: " + id);
                });

        if (droitConstate.getStatus() != Status.PREVU) {
            log.warn("Tentative de suppression d'un droit constaté déjà réglé — id: {}", id);
            throw new ValidationException("Le droit constaté id: " + id + " est déjà réglé et ne peut plus être supprimé.");
        }

        // GBAN-42 : jamais de suppression d'une opération déjà liée à une transaction de rapprochement.
        gardeLienTransaction.exigerSansTransaction(Set.of(TransactionSource.DROIT_CONSTATE), id);
        droitConstateRepository.deleteById(id);
        log.info("Droit constaté ID: {} supprimé avec succès", id);
    }

    @Override
    @Transactional(readOnly = true)
    public DroitConstateResponseDto findById(Long id) {
        DroitConstate droitConstate = droitConstateRepository.findById(id)
                .orElseThrow(() -> {
                    log.error("Droit constaté non trouvé avec l'ID: {}", id);
                    return new ResourceNotFoundException("Droit constaté not found with ID: " + id);
                });

        return droitConstateMapper.toDto(droitConstate);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<DroitConstateResponseDto> findAll(DroitConstateSearchDto searchDTO, Pageable pageable) {
        log.info("Recherche de droits constatés avec critères: {}", searchDTO);

        Specification<DroitConstate> spec = DroitConstateSpec.searchByCriteria(searchDTO);
        Page<DroitConstate> droitConstatePage = droitConstateRepository.findAll(spec,
                pageable.getSort().isSorted() ? pageable
                        : PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), Sort.by(Sort.Direction.ASC, "id")));

        log.info("Recherche terminée - {} résultat(s) trouvé(s) sur {} élément(s) au total",
                droitConstatePage.getNumberOfElements(), droitConstatePage.getTotalElements());

        Map<Long, BigDecimal> depassements = depassementRemboursementService.partsParLigne(TransactionSource.DROIT_CONSTATE,
                droitConstatePage.getContent().stream().filter(l -> l.getType() == Type.REMBOURSEMENT && l.getStatus() == Status.PAYE)
                        .map(DroitConstate::getMarche).toList());
        return droitConstatePage.map(l -> droitConstateMapper.toDto(l).avecDepassement(depassements.get(l.getId())));
    }

    // ── Export PDF / Excel ────────────────────────────────────────────────────

    /** Colonnes exportables, dans l'ordre de la liste ; clés alignées sur {@code DROIT_CONSTATE_COLONNES_EXPORT} du frontend. */
    static final List<ColonneExport<DroitConstate>> COLONNES_EXPORT = List.of(
            ColonneExport.centre("id", "ID", 4f, x -> x.getId() != null ? String.valueOf(x.getId()) : null),
            ColonneExport.texte("marche", "Marché", 12f, x -> x.getMarche() != null ? x.getMarche().getNumero() : null),
            ColonneExport.texte("banque", "Banque", 11f, x -> x.getBanque() != null ? x.getBanque().getNom() : null),
            ColonneExport.montant("montant", "Montant (MAD)", 10f, DroitConstate::getMontant),
            ColonneExport.texte("observation", "Observation", 14f, DroitConstate::getObservation),
            ColonneExport.date("dateEmission", "Date d'émission", 8f, DroitConstate::getDateEmission),
            ColonneExport.date("dateOperation", "Date d'opération", 8f, DroitConstate::getDateOperation),
            ColonneExport.date("dateValeur", "Date de valeur", 8f, DroitConstate::getDateValeur),
            ColonnesOperationMarche.type(DroitConstate::getType),
            ColonnesOperationMarche.statut(DroitConstate::getStatus));

    @Override
    @Transactional(readOnly = true)
    public byte[] exporter(DroitConstateSearchDto searchDTO, FormatExport format, List<String> colonnes) {
        log.info("Export {} des droits constatés — critères: {}, colonnes: {}", format, searchDTO, colonnes);
        List<DroitConstate> rows = droitConstateRepository.findAll(DroitConstateSpec.searchByCriteria(searchDTO),
                Sort.by(Sort.Direction.DESC, "dateEmission").and(Sort.by("id")));
        TableauExport<DroitConstate> export = new TableauExport<>("État des Droits Constatés", "Droits constatés", "droit(s) constaté(s)",
                buildFilterSummary(searchDTO), rows);
        return tableauExportService.exporter(format, export, TableauExportService.selectionner(COLONNES_EXPORT, colonnes));
    }

    @Override
    @Transactional(readOnly = true)
    public byte[] exportGlobalPdf() {
        return etatParMarchePdfService.generer("État global des Droits Constatés", List.of(), toLignes(droitConstateRepository.findAll()));
    }

    @Override
    @Transactional(readOnly = true)
    public List<EtatParMarchePdfService.Ligne> lignesEtatMarche(Long marcheId) {
        return toLignes(droitConstateRepository.findByMarche(marcheService.findOrThrow(marcheId)));
    }

    private List<EtatParMarchePdfService.Ligne> toLignes(List<DroitConstate> rows) {
        return rows.stream()
                .map(x -> new EtatParMarchePdfService.Ligne(x.getMarche(),
                        x.getBanque() == null ? "—" : x.getBanque().getNom(),
                        x.getType() == Type.DEBLOCAGE, x.getMontant(), x.getDateValeur(), x.getDateEmission(),
                        x.getStatus() == Status.PAYE))
                .toList();
    }

    private List<String> buildFilterSummary(DroitConstateSearchDto criteria) {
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

    private NatureLigneFonctionnelle getDroitConstateNature() {
        log.debug("Recherche de la nature de ligne fonctionnelle Droit Constaté (code={})", DROIT_CONSTATE_NATURE_CODE);
        return natureLigneFonctionnelleService.findByCode(DROIT_CONSTATE_NATURE_CODE)
                .orElseThrow(() -> {
                    log.error("Nature de ligne fonctionnelle 'DROIT_CONSTATE' introuvable en base");
                    return new ResourceNotFoundException(
                            "Nature de ligne fonctionnelle DROIT_CONSTATE introuvable. " +
                            "Vérifiez la table nature_ligne_fonctionnelle."
                    );
                });
    }

    /**
     * Recherche et retourne la ligne fonctionnelle 'Droit constaté' active pour un marché.
     * Priorité : spécifique > générale liée au marché.
     * Lève une exception si aucune ligne n'est trouvée.
     */
    private LigneResult findActiveDroitConstateLine(Marche marche, NatureLigneFonctionnelle dcNature) throws Exception {
        log.debug("Recherche d'une ligne 'Droit constaté' active pour le marché '{}' (ID: {})", marche.getNom(), marche.getId());

        Optional<LigneFonctionnelleSpecifique> ligneSpecifique =
                ligneFonctionnelleSpecifiqueReader.findByMarcheAndNatureLigneFonctionnelleAndActifTrue(marche, dcNature);
        if (ligneSpecifique.isPresent()) {
            log.info("Ligne spécifique 'Droit constaté' active trouvée pour le marché '{}' (ID: {})",
                    marche.getNom(), ligneSpecifique.get().getId());
            return new LigneResult(ligneSpecifique.get(), null);
        }

        Optional<LigneFonctionnelle> ligneGenerale =
                ligneFonctionnelleReader.findActiveLineForMarche(marche.getId(), dcNature.getId());
        if (ligneGenerale.isPresent()) {
            log.info("Ligne générale 'Droit constaté' active trouvée pour le marché '{}' (ID: {})",
                    marche.getNom(), ligneGenerale.get().getId());
            return new LigneResult(null, ligneGenerale.get());
        }

        log.error("Aucune ligne 'Droit constaté' active pour le marché '{}'", marche.getNom());
        throw new Exception(
                "Impossible de créer un droit constaté. Le marché '" + marche.getNom() +
                "' n'est associé à aucune ligne fonctionnelle 'Droit Constaté' active " +
                "(ni spécifique, ni générale liée à ce marché)."
        );
    }

    /** Résultat de la recherche de ligne : exactement l'une des deux est non-null. */
    private record LigneResult(LigneFonctionnelleSpecifique specifique, LigneFonctionnelle generale) {}

    /** Cumul des remboursements payés du marché (modifications comprises, déjà en base de session) comparé aux déblocages payés. */
    private void controlerCumul(Marche marche, boolean confirme) {
        controleCumulRemboursement.verifier(
                droitConstateRepository.sumMontantPayeTotal(marche, Type.DEBLOCAGE),
                droitConstateRepository.sumMontantPayeTotal(marche, Type.REMBOURSEMENT),
                confirme);
    }
}
