package staport.finance.gBanque.prelevements.service;

import staport.finance.gBanque.reports.charte.Charte.Ton;
import staport.finance.gBanque.transactions.service.GardeLienTransactionService;
import java.util.Set;
import staport.finance.gBanque.transactions.enums.TransactionSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import staport.finance.gBanque.moyensDePaiements.export.ColonnesMoyenPaiement;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import staport.finance.gBanque.Bank.entities.Banque;
import staport.finance.gBanque.Bank.services.IBanqueService;
import staport.finance.gBanque.audit.AuditOperation;
import staport.finance.gBanque.audit.AuditableAction;
import staport.finance.gBanque.exception.customExceptions.ResourceNotFoundException;
import staport.finance.gBanque.prefinancement.enums.Status;
import staport.finance.gBanque.prelevements.dtos.PrelevementRequestDto;
import staport.finance.gBanque.prelevements.dtos.PrelevementResponseDto;
import staport.finance.gBanque.prelevements.dtos.PrelevementSearchDto;
import staport.finance.gBanque.prelevements.entitie.Prelevement;
import staport.finance.gBanque.prelevements.exceptions.PrelevementBusinessException;
import staport.finance.gBanque.prelevements.mapper.PrelevementMapper;
import staport.finance.gBanque.prelevements.metrics.PrelevementMetrics;
import staport.finance.gBanque.prelevements.repository.PrelevementRepository;
import staport.finance.gBanque.prelevements.spec.PrelevementSpec;
import staport.finance.gBanque.reports.export.ColonneExport;
import staport.finance.gBanque.reports.export.FormatExport;
import staport.finance.gBanque.reports.export.TableauExport;
import staport.finance.gBanque.reports.export.TableauExportService;
import staport.finance.gBanque.reports.utils.MontantFormatter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Service
public class PrelevementService implements IPrelevementService {

    private static final Logger log = LoggerFactory.getLogger(PrelevementService.class);
    private final GardeLienTransactionService gardeLienTransaction;
    private final PrelevementRepository prelevementRepository;
    private final IBanqueService banqueService;
    private final PrelevementMapper prelevementMapper;
    private final PrelevementMetrics prelevementMetrics;
    private final TableauExportService tableauExportService;

    public PrelevementService(PrelevementRepository prelevementRepository, IBanqueService banqueService, PrelevementMapper prelevementMapper,
                               PrelevementMetrics prelevementMetrics, TableauExportService tableauExportService,
            GardeLienTransactionService gardeLienTransaction) {
        this.gardeLienTransaction = gardeLienTransaction;
        this.prelevementRepository = prelevementRepository;
        this.banqueService = banqueService;
        this.prelevementMapper = prelevementMapper;
        this.prelevementMetrics = prelevementMetrics;
        this.tableauExportService = tableauExportService;
        log.info("Initialisation du service Prelevement");
    }

    @Override
    @Transactional(readOnly = true)
    public boolean existsChargeFixeGeneree(Long banqueId, String libelle, LocalDate debut, LocalDate fin) {
        // Un prélèvement qui règle une avance de leasing porte « <libellé> | Avance — … » : il reste la même charge fixe,
        // à ne pas générer une seconde fois.
        return prelevementRepository.existsByBanqueIdAndLibelleAndDateEmissionBetween(banqueId, libelle, debut, fin)
                || prelevementRepository.existsByBanqueIdAndLibelleStartingWithAndDateEmissionBetween(
                        banqueId, libelle + " | Avance", debut, fin);
    }

    /**
     * Crée un nouveau prélèvement
     *
     * @param requestDto Données du prélèvement à créer
     * @return Le prélèvement créé
     */
    @Override
    @Transactional
    @AuditableAction(operation = AuditOperation.CREATE, entity = Prelevement.class, idAccessor = "getId")
    public PrelevementResponseDto createPrelevement(PrelevementRequestDto requestDto) {
        log.info("Création d'un prélèvement - Banque ID: {}, Libellé: '{}', Montant: {}",
                requestDto.getBanqueId(), requestDto.getLibelle(), requestDto.getMontant());

        Banque banque = banqueService.findOrThrow(requestDto.getBanqueId());

        log.debug("Banque trouvée: {} (ID: {})", banque.getNom(), banque.getId());

        Prelevement prelevement = prelevementMapper.toEntity(requestDto, banque);
        Prelevement savedPrelevement = prelevementRepository.save(prelevement);
        prelevementMetrics.incrementerCreation();

        log.info("Prélèvement créé avec succès - ID: {}, Statut: {}", savedPrelevement.getId(), savedPrelevement.getStatus());
        return prelevementMapper.toResponseDto(savedPrelevement);
    }

    /**
     * Récupère un prélèvement par son ID
     *
     * @param id Identifiant du prélèvement
     * @return Le prélèvement demandé
     */
    @Transactional(readOnly = true)
    public PrelevementResponseDto getById(Long id) {
        log.info("Récupération du prélèvement avec l'ID: {}", id);

        Prelevement prelevement = prelevementRepository.findById(id)
                .orElseThrow(() -> {
                    log.error("Prélèvement non trouvé avec l'ID: {}", id);
                    return new ResourceNotFoundException("Prélèvement non trouvé avec l'ID: " + id);
                });

        log.debug("Prélèvement trouvé - Libellé: '{}', Montant: {}, Statut: {}",
                prelevement.getLibelle(), prelevement.getMontant(), prelevement.getStatus());
        return prelevementMapper.toResponseDto(prelevement);
    }

    /**
     * Recherche des prélèvements selon des critères avec pagination
     *
     * @param searchDto Critères de recherche
     * @param pageable Informations de pagination
     * @return Page de prélèvements correspondant aux critères
     */
    @Transactional(readOnly = true)
    public Page<PrelevementResponseDto> searchPrelevements(PrelevementSearchDto searchDto, Pageable pageable) {
        log.info("Recherche de prélèvements avec critères: {}, Page: {}, Taille: {}",
                searchDto, pageable.getPageNumber(), pageable.getPageSize());

        Page<PrelevementResponseDto> result = prelevementRepository.findAll(
                        PrelevementSpec.buildSpecification(searchDto),
                        pageable
                )
                .map(prelevementMapper::toResponseDto);

        log.info("Recherche terminée - {} prélèvement(s) trouvé(s) sur {} au total",
                result.getNumberOfElements(), result.getTotalElements());
        return result;
    }

    /**
     * Met à jour un prélèvement existant
     *
     * @param id Identifiant du prélèvement à modifier
     * @param requestDto Nouvelles données du prélèvement
     * @return Le prélèvement mis à jour
     */
    @Transactional
    @AuditableAction(operation = AuditOperation.UPDATE, entity = Prelevement.class, idAccessor = "getId")
    public PrelevementResponseDto updatePrelevement(Long id, PrelevementRequestDto requestDto) {
        log.info("Mise à jour du prélèvement ID: {} - Nouveau libellé: '{}', Nouveau montant: {}",
                id, requestDto.getLibelle(), requestDto.getMontant());

        Prelevement prelevement = prelevementRepository.findById(id)
                .orElseThrow(() -> {
                    log.error("Prélèvement non trouvé avec l'ID: {}", id);
                    return new ResourceNotFoundException("Prélèvement non trouvé avec l'ID: " + id);
                });

        log.debug("Prélèvement actuel avant modification - Libellé: '{}', Montant: {}, Statut: {}",
                prelevement.getLibelle(), prelevement.getMontant(), prelevement.getStatus());

        if (prelevement.getStatus() == Status.PAYE) {
            log.warn("Tentative de modification d'un prélèvement déjà payé — id: {}", id);
            throw new PrelevementBusinessException("Modification interdite : le prélèvement id " + id + " est déjà payé.");
        }

        Banque banque = banqueService.findOrThrow(requestDto.getBanqueId());

        prelevement.setLibelle(requestDto.getLibelle());
        prelevement.setMontant(requestDto.getMontant());
        prelevement.setBanque(banque);
        prelevement.setDateEmission(requestDto.getDateEmission());

        Prelevement updatedPrelevement = prelevementRepository.save(prelevement);
        log.info("Prélèvement ID: {} mis à jour avec succès", id);
        return prelevementMapper.toResponseDto(updatedPrelevement);
    }

    /**
     * Supprime un prélèvement
     *
     * @param id Identifiant du prélèvement à supprimer
     */
    @Transactional
    @AuditableAction(operation = AuditOperation.DELETE, entity = Prelevement.class)
    public void deletePrelevement(Long id) {
        log.info("Suppression du prélèvement avec l'ID: {}", id);

        Prelevement prelevement = prelevementRepository.findById(id)
                .orElseThrow(() -> {
                    log.error("Prélèvement non trouvé avec l'ID: {}", id);
                    return new ResourceNotFoundException("Prélèvement non trouvé avec l'ID: " + id);
                });

        if (prelevement.getStatus() == Status.PAYE) {
            log.warn("Tentative de suppression d'un prélèvement déjà payé — id: {}", id);
            throw new PrelevementBusinessException("Suppression interdite : le prélèvement id " + id + " est déjà payé.");
        }

        // GBAN-42 : jamais de suppression d'une opération déjà liée à une transaction de rapprochement.
        gardeLienTransaction.exigerSansTransaction(Set.of(TransactionSource.PRELEVEMENT), id);
        prelevementRepository.deleteById(id);
        log.info("Prélèvement ID: {} supprimé avec succès", id);
    }

    // ── Export PDF / Excel ────────────────────────────────────────────────────

    /** Colonnes exportables, dans l'ordre de la liste ; clés alignées sur {@code PRELEVEMENT_COLONNES_EXPORT} du frontend. */
    static final List<ColonneExport<Prelevement>> COLONNES_EXPORT = List.of(
            ColonneExport.texte("libelle", "Libellé", 14f, Prelevement::getLibelle),
            ColonneExport.texte("banque", "Banque", 10f, p -> p.getBanque() != null ? p.getBanque().getNom() : null),
            ColonneExport.montant("montant", "Montant (MAD)", 10f, Prelevement::getMontant, p -> Ton.ROUGE),
            ColonneExport.date("dateEmission", "Date d'émission", 8f, Prelevement::getDateEmission),
            ColonneExport.date("dateOperation", "Date d'opération", 8f, Prelevement::getDateOperation),
            ColonneExport.date("dateValeur", "Date de valeur", 8f, Prelevement::getDateValeur),
            ColonneExport.texte("observation", "Observation", 12f, Prelevement::getObservation),
            ColonneExport.statut("statut", "Statut", 8f,
                    p -> libelleStatut(p.getStatus()),
                    p -> p.getStatus() == Status.PAYE ? Ton.VERT : Ton.ROUGE));

    /**
     * Exporte tous les prélèvements filtrés (sans pagination), un tableau par banque trié par date d'émission,
     * avec les colonnes demandées ({@code null} : toutes).
     */
    @Transactional(readOnly = true)
    public byte[] exporter(PrelevementSearchDto searchDto, FormatExport format, List<String> colonnes) {
        log.info("Export {} des prélèvements — critères: {}, colonnes: {}", format, searchDto, colonnes);
        List<Prelevement> prelevements = prelevementRepository.findAll(PrelevementSpec.buildSpecification(searchDto),
                Sort.by("dateEmission", "id"));
        TableauExport<Prelevement> export = ColonnesMoyenPaiement.parBanque("État des Prélèvements", "Prélèvements",
                "prélèvement(s)", filtres(searchDto), prelevements,
                p -> p.getBanque() != null ? p.getBanque().getNom() : null);
        return tableauExportService.exporter(format, export, TableauExportService.selectionner(COLONNES_EXPORT, colonnes));
    }

    private List<String> filtres(PrelevementSearchDto dto) {
        List<String> lignes = new ArrayList<>();
        if (dto == null) return lignes;
        if (dto.getBanqueId() != null) {
            try {
                lignes.add("Banque : " + banqueService.findOrThrow(dto.getBanqueId()).getNom());
            } catch (ResourceNotFoundException ignored) {
                // Filtre obsolète (banque supprimée depuis) — ignoré dans le rappel des filtres.
            }
        }
        if (dto.getLibelle() != null && !dto.getLibelle().isBlank())
            lignes.add("Libellé : " + dto.getLibelle());
        if (dto.getStatus() != null)
            lignes.add("Statut : " + libelleStatut(dto.getStatus()));
        if (dto.getMontant() != null)
            lignes.add("Montant : " + MontantFormatter.format(dto.getMontant()) + " MAD");
        ColonnesMoyenPaiement.plage(lignes, "Date émission", dto.getDateEmissionFrom(), dto.getDateEmissionTo());
        return lignes;
    }

    private static String libelleStatut(Status status) {
        if (status == null) return null;
        return status == Status.PAYE ? "Payé" : "Prévu";
    }
}