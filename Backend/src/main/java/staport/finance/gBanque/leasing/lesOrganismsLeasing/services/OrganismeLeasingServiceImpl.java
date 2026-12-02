package staport.finance.gBanque.leasing.lesOrganismsLeasing.services;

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
import staport.finance.gBanque.audit.AuditOperation;
import staport.finance.gBanque.audit.AuditableAction;
import staport.finance.gBanque.exception.customExceptions.ResourceNotFoundException;
import staport.finance.gBanque.exception.customExceptions.ValidationException;
import staport.finance.gBanque.leasing.lesOrganismsLeasing.dtos.OrganismeLeasingRequestDTO;
import staport.finance.gBanque.leasing.lesOrganismsLeasing.dtos.OrganismeLeasingResponseDTO;
import staport.finance.gBanque.leasing.lesOrganismsLeasing.dtos.OrganismeLeasingSearchDTO;
import staport.finance.gBanque.leasing.lesOrganismsLeasing.entities.OrganismeLeasing;
import staport.finance.gBanque.leasing.lesOrganismsLeasing.mappers.OrganismeLeasingMapper;
import staport.finance.gBanque.leasing.lesOrganismsLeasing.repositories.OrganismeLeasingRepository;
import staport.finance.gBanque.leasing.lesOrganismsLeasing.services.interfaces.OrganismeLeasingService;
import staport.finance.gBanque.leasing.lesOrganismsLeasing.specifications.OrganismeLeasingSpecification;

import java.util.List;

@Service
public class OrganismeLeasingServiceImpl implements OrganismeLeasingService {

    private static final Logger log = LoggerFactory.getLogger(OrganismeLeasingServiceImpl.class);

    private final OrganismeLeasingRepository repository;
    private final OrganismeLeasingMapper mapper;
    private final TableauExportService tableauExportService;

    public OrganismeLeasingServiceImpl(OrganismeLeasingRepository repository, OrganismeLeasingMapper mapper,
                                        TableauExportService tableauExportService) {
        this.repository = repository;
        this.mapper = mapper;
        this.tableauExportService = tableauExportService;
    }

    @AuditableAction(operation = AuditOperation.CREATE, entity = OrganismeLeasing.class)
    @Transactional
    @Override
    public OrganismeLeasingResponseDTO create(OrganismeLeasingRequestDTO dto) {
        OrganismeLeasing entity = mapper.toEntity(dto);
        OrganismeLeasing savedEntity = repository.save(entity);
        log.info("Organisme de leasing créé — ID : {}", savedEntity.getId());
        return mapper.toDto(savedEntity);
    }

    @AuditableAction(operation = AuditOperation.UPDATE, entity = OrganismeLeasing.class)
    @Transactional
    @Override
    public OrganismeLeasingResponseDTO update(Long id, OrganismeLeasingRequestDTO dto) {
        OrganismeLeasing existing = findOrThrow(id);
        mapper.updateOrganismeLeasingFromDto(dto, existing);
        OrganismeLeasing updatedEntity = repository.save(existing);
        log.info("Organisme de leasing mis à jour — ID : {}", id);
        return mapper.toDto(updatedEntity);
    }

    @Transactional(readOnly = true)
    @Override
    public OrganismeLeasingResponseDTO getById(Long id) {
        return mapper.toDto(findOrThrow(id));
    }

    @AuditableAction(operation = AuditOperation.DELETE, entity = OrganismeLeasing.class)
    @Transactional
    @Override
    public void delete(Long id) {
        OrganismeLeasing entity = findOrThrow(id);
        if (!entity.getContratsCadres().isEmpty()) {
            log.warn("Suppression bloquée — organisme ID : {} lié à des contrats cadres existants", id);
            throw new ValidationException(
                    "Impossible de supprimer l'organisme avec l'ID " + id +
                            " car il est lié à des contrats cadres existants.");
        }
        repository.delete(entity);
        log.info("Organisme de leasing supprimé — ID : {}", id);
    }

    @Transactional(readOnly = true)
    @Override
    public OrganismeLeasing findOrThrow(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> {
                    log.warn("OrganismeLeasing non trouvé — ID : {}", id);
                    return new ResourceNotFoundException("OrganismeLeasing non trouvé avec l'ID: " + id);
                });
    }

    @Transactional(readOnly = true)
    @Override
    public Page<OrganismeLeasingResponseDTO> search(OrganismeLeasingSearchDTO criteria, Pageable pageable) {
        Specification<OrganismeLeasing> spec = OrganismeLeasingSpecification.searchByCriteria(criteria);
        Pageable effective = pageable.getSort().isSorted()
                ? pageable
                : PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), Sort.by(Sort.Direction.ASC, "id"));
        return repository.findAll(spec, effective).map(mapper::toDto);
    }

    // ── Export PDF / Excel ────────────────────────────────────────────────────

    /** Colonnes exportables, dans l'ordre de la liste ; clés alignées sur le catalogue du frontend. */
    static final List<ColonneExport<OrganismeLeasing>> COLONNES_EXPORT = List.of(
            ColonneExport.texte("nom", "Nom", 20f, OrganismeLeasing::getNom),
            ColonneExport.date("dateCreation", "Date de création", 10f, x -> x.getDateCreation() != null ? x.getDateCreation().toLocalDate() : null),
            ColonneExport.centre("contratsCadres", "Contrats cadres", 8f, x -> String.valueOf(x.getContratsCadres().size())));

    /**
     * Exporte, en PDF ou en Excel, toutes les lignes correspondant aux critères de la liste (sans
     * pagination), avec les colonnes demandées ({@code null} : toutes).
     */
    @Override
    @Transactional(readOnly = true)
    public byte[] exporter(OrganismeLeasingSearchDTO criteria, FormatExport format, List<String> colonnes) {
        log.info("Export {} des organismes de leasing — critères: {}, colonnes: {}", format, criteria, colonnes);
        List<OrganismeLeasing> lignes = repository.findAll(OrganismeLeasingSpecification.searchByCriteria(criteria),
                Sort.by(Sort.Direction.ASC, "nom"));
        List<String> filtres = criteria != null && criteria.nom() != null && !criteria.nom().isBlank()
                ? List.of("Nom : " + criteria.nom()) : List.of();
        TableauExport<OrganismeLeasing> export = new TableauExport<>("Organismes de leasing", "Organismes de leasing",
                "organisme(s)", filtres, lignes);
        return tableauExportService.exporter(format, export, TableauExportService.selectionner(COLONNES_EXPORT, colonnes));
    }

}
