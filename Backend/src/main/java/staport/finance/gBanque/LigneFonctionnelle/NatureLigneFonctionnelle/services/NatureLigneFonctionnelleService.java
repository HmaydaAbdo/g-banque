package staport.finance.gBanque.LigneFonctionnelle.NatureLigneFonctionnelle.services;

import staport.finance.gBanque.reports.export.TableauExportService;
import staport.finance.gBanque.reports.export.TableauExport;
import staport.finance.gBanque.reports.export.FormatExport;
import staport.finance.gBanque.reports.export.ColonneExport;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import staport.finance.gBanque.LigneFonctionnelle.NatureLigneFonctionnelle.dtos.NatureLigneFonctionnelleRequest;
import staport.finance.gBanque.LigneFonctionnelle.NatureLigneFonctionnelle.dtos.NatureLigneFonctionnelleResponse;
import staport.finance.gBanque.LigneFonctionnelle.NatureLigneFonctionnelle.dtos.NatureLigneFonctionnelleSearchCriteria;
import staport.finance.gBanque.LigneFonctionnelle.NatureLigneFonctionnelle.entities.NatureLigneFonctionnelle;
import staport.finance.gBanque.LigneFonctionnelle.NatureLigneFonctionnelle.enums.PorteeNature;
import staport.finance.gBanque.LigneFonctionnelle.NatureLigneFonctionnelle.exceptions.NatureLFDeletionException;
import staport.finance.gBanque.LigneFonctionnelle.NatureLigneFonctionnelle.mappers.NatureLigneFonctionnelleMapper;
import staport.finance.gBanque.LigneFonctionnelle.NatureLigneFonctionnelle.repositories.NatureLigneFonctionnelleRepository;
import staport.finance.gBanque.LigneFonctionnelle.NatureLigneFonctionnelle.specifications.NatureLigneFonctionnelleSpecification;
import staport.finance.gBanque.LigneFonctionnelle.generalLignes.services.ILigneFonctionnelleService;
import staport.finance.gBanque.LigneFonctionnelle.specifiqueLignes.services.ILigneFonctionnelleSpecifiqueService;
import staport.finance.gBanque.audit.AuditOperation;
import staport.finance.gBanque.audit.AuditableAction;
import staport.finance.gBanque.exception.customExceptions.DuplicateEntryException;
import staport.finance.gBanque.exception.customExceptions.ResourceNotFoundException;

import java.util.List;
import java.util.Optional;

/**
 * Business logic implementation for the NatureLigneFonctionnelle module.
 *
 * The controller injects {@link INatureLigneFonctionnelleService} (DIP).
 * Audit passe par {@code @Audited} (entité) + {@code @AuditableAction} (méthodes) —
 * {@code GenericAuditAspect}, comme le reste des modules déjà migrés (Bank, Leasing, CMT).
 */
@Service
@Transactional(readOnly = true)
public class NatureLigneFonctionnelleService implements INatureLigneFonctionnelleService {

    private static final Logger log = LoggerFactory.getLogger(NatureLigneFonctionnelleService.class);

    /**
     * Codes système des natures de ligne fonctionnelle nécessitant un traitement métier spécifique
     * (calcul d'encours/solde, association automatique). Le {@code code} est immuable (voir
     * {@link #updateNatureLigneFonctionnelle}) — contrairement à l'ID technique, il peut être
     * référencé en toute sécurité dans le code métier.
     */
    public static final String FC_CODE = "FC";
    public static final String ESC_COM_CODE = "ESC_COM";
    public static final String PREFINANCEMENT_CODE = "PREFINANCEMENT";
    public static final String DROIT_CONSTATE_CODE = "DROIT_CONSTATE";
    public static final String FACTORING_CODE = "FACTORING";
    public static final String CAUT_ADMIN_CODE = "CAUT_ADMIN";
    /** Caution provisoire — seule nature de caution pouvant exister sans marché (appel d'offres). */
    public static final String CAUT_PROV_CODE = "CAUT_PROV";
    public static final String CAUT_REST_ACOMP_CODE = "CAUT_REST_ACOMP";
    public static final String CAUT_DEF_CODE = "CAUT_DEF";
    public static final String CAUT_RET_GAR_CODE = "CAUT_RET_GAR";
    public static final String CAUT_DIV_CODE = "CAUT_DIV";

    /**
     * Natures de caution : seules concernées par le calcul d'encours fondé sur les cautions
     * (voir {@code EncoursCautionService}). Les autres natures gardent leur calcul propre ou aucun.
     */
    public static final java.util.Set<String> CAUTION_CODES = java.util.Set.of(
            CAUT_ADMIN_CODE, CAUT_REST_ACOMP_CODE, CAUT_PROV_CODE, CAUT_DEF_CODE, CAUT_RET_GAR_CODE, CAUT_DIV_CODE);

    private final NatureLigneFonctionnelleRepository repository;
    private final NatureLigneFonctionnelleMapper mapper;
    private final ILigneFonctionnelleService ligneFonctionnelleService;
    private final ILigneFonctionnelleSpecifiqueService ligneFonctionnelleSpecifiqueService;
    private final TableauExportService tableauExportService;

    public NatureLigneFonctionnelleService(
            NatureLigneFonctionnelleRepository repository,
            NatureLigneFonctionnelleMapper mapper,
            ILigneFonctionnelleService ligneFonctionnelleService,
            ILigneFonctionnelleSpecifiqueService ligneFonctionnelleSpecifiqueService,
            TableauExportService tableauExportService) {
        this.repository                   = repository;
        this.mapper                       = mapper;
        this.ligneFonctionnelleService = ligneFonctionnelleService;
        this.ligneFonctionnelleSpecifiqueService = ligneFonctionnelleSpecifiqueService;
        this.tableauExportService = tableauExportService;
    }

    // ── Create ───────────────────────────────────────────────────────────────

    @Override
    @Transactional
    @AuditableAction(operation = AuditOperation.CREATE, entity = NatureLigneFonctionnelle.class)
    public NatureLigneFonctionnelleResponse createNatureLigneFonctionnelle(NatureLigneFonctionnelleRequest request) {
        log.info("Création NatureLigneFonctionnelle — label: {}, code: {}", request.label(), request.code());

        if (repository.existsByLabel(request.label())) {
            throw new DuplicateEntryException("Le label '" + request.label() + "' est déjà utilisé.");
        }

        if (repository.existsByCode(request.code())) {
            throw new DuplicateEntryException("Le code '" + request.code() + "' est déjà utilisé.");
        }

        NatureLigneFonctionnelle saved = repository.save(mapper.toEntity(request));
        return mapper.toDto(saved);
    }

    // ── Read ─────────────────────────────────────────────────────────────────

    @Override
    public NatureLigneFonctionnelleResponse getNatureLigneFonctionnelleById(Long id) {
        return mapper.toDto(findOrThrow(id));
    }

    @Override
    public Page<NatureLigneFonctionnelleResponse> getAllNatureLigneFonctionnelles(
            NatureLigneFonctionnelleSearchCriteria criteria, Pageable pageable) {

        Specification<NatureLigneFonctionnelle> spec =
                NatureLigneFonctionnelleSpecification.searchByCriteria(criteria);
        return repository.findAll(spec, pageable.getSort().isSorted() ? pageable : PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), Sort.by(Sort.Direction.ASC, "id"))).map(mapper::toDto);
    }

    @Override
    public List<NatureLigneFonctionnelleResponse> getAllNatureLigneFonctionnellesList(PorteeNature portee) {

        if (portee == null) {
            return mapper.toDtoList(repository.findAll());
        }
        List<PorteeNature> porteesFiltrees = switch (portee) {
            case GENERALE   -> List.of(PorteeNature.GENERALE,   PorteeNature.GENERALE_ET_SPECIFIQUE);
            case SPECIFIQUE -> List.of(PorteeNature.SPECIFIQUE, PorteeNature.GENERALE_ET_SPECIFIQUE);
            case GENERALE_ET_SPECIFIQUE -> List.of(PorteeNature.values()); // cas improbable depuis l'UI
        };
        return mapper.toDtoList(repository.findByPorteeIn(porteesFiltrees));
    }

    // ── Update ───────────────────────────────────────────────────────────────

    /**
     * Updates label and description only. {@code code} is immutable — the mapper
     * intentionally ignores any code value present in the request.
     */
    @Override
    @Transactional
    @AuditableAction(operation = AuditOperation.UPDATE, entity = NatureLigneFonctionnelle.class)
    public NatureLigneFonctionnelleResponse updateNatureLigneFonctionnelle(Long id, NatureLigneFonctionnelleRequest request) {
        log.info("Mise à jour NatureLigneFonctionnelle — id: {}", id);
        NatureLigneFonctionnelle existing = findOrThrow(id);

        // Business Logic: Check label uniqueness only if the label has actually changed
        if (!existing.getLabel().equals(request.label()) && repository.existsByLabel(request.label())) {
            throw new DuplicateEntryException("Le nouveau label est déjà utilisé par une autre nature.");
        }

        // Explicit updates (code est immuable, portee est modifiable)
        existing.setLabel(request.label());
        existing.setDescription(request.description());
        existing.setPortee(request.portee());

        return mapper.toDto(existing);
    }

    // ── Delete ───────────────────────────────────────────────────────────────

    @Override
    @Transactional
    @AuditableAction(operation = AuditOperation.DELETE, entity = NatureLigneFonctionnelle.class)
    public void deleteNatureLigneFonctionnelle(Long id) {
        if (!repository.existsById(id)) {
            throw new ResourceNotFoundException("ID introuvable: " + id);
        }

        if (ligneFonctionnelleService.existsByNatureId(id) || ligneFonctionnelleSpecifiqueService.existsByNatureId(id)) {
            throw new NatureLFDeletionException(
                    "Impossible de supprimer cette nature : elle est référencée par au moins une ligne fonctionnelle (générale ou spécifique).");
        }

        log.info("Suppression NatureLigneFonctionnelle — id: {}", id);
        repository.deleteById(id);
    }

    @Override
    public Long findFaciliteDeCaisseNatureId() {
        return repository.findByCode(FC_CODE)
                .orElseThrow(() -> new ResourceNotFoundException("Code système FC introuvable."))
                .getId();
    }

    @Override
    @Transactional(readOnly = true)
    public NatureLigneFonctionnelle findOrThrow(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Nature de ligne fonctionnelle non trouvée avec l'ID : " + id));
    }

    @Override
    public Optional<NatureLigneFonctionnelle> findByCode(String code) {
        return repository.findByCode(code);
    }

    @Override
    public Optional<NatureLigneFonctionnelle> findByLabel(String label) {
        return repository.findByLabel(label);
    }

    // ── Export PDF / Excel ────────────────────────────────────────────────────

    /** Colonnes exportables, dans l'ordre de la liste ; clés alignées sur le catalogue du frontend. */
    static final List<ColonneExport<NatureLigneFonctionnelle>> COLONNES_EXPORT = List.of(
            ColonneExport.centre("code", "Code", 8f, NatureLigneFonctionnelle::getCode),
            ColonneExport.texte("libelle", "Libellé", 16f, NatureLigneFonctionnelle::getLabel),
            ColonneExport.texte("description", "Description", 24f, NatureLigneFonctionnelle::getDescription),
            ColonneExport.centre("portee", "Portée", 12f, x -> porteeLabel(x.getPortee())));

    /**
     * Exporte, en PDF ou en Excel, toutes les lignes correspondant aux critères de la liste (sans
     * pagination), avec les colonnes demandées ({@code null} : toutes).
     */
    @Override
    @Transactional(readOnly = true)
    public byte[] exporter(NatureLigneFonctionnelleSearchCriteria criteria, FormatExport format, List<String> colonnes) {
        log.info("Export {} des natures de lignes fonctionnelles — critères: {}, colonnes: {}", format, criteria, colonnes);
        List<NatureLigneFonctionnelle> lignes = repository.findAll(NatureLigneFonctionnelleSpecification.searchByCriteria(criteria),
                Sort.by(Sort.Direction.ASC, "id"));
        TableauExport<NatureLigneFonctionnelle> export = new TableauExport<>("Natures de lignes fonctionnelles", "Natures",
                "nature(s)", List.of(), lignes);
        return tableauExportService.exporter(format, export, TableauExportService.selectionner(COLONNES_EXPORT, colonnes));
    }

    private static String porteeLabel(PorteeNature portee) {
        if (portee == null) return "—";
        return switch (portee) {
            case GENERALE -> "Générale uniquement";
            case SPECIFIQUE -> "Spécifique uniquement";
            case GENERALE_ET_SPECIFIQUE -> "Générale et Spécifique";
        };
    }
}
