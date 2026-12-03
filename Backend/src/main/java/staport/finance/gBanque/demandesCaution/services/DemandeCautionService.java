package staport.finance.gBanque.demandesCaution.services;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import staport.finance.gBanque.audit.AuditOperation;
import staport.finance.gBanque.audit.AuditableAction;
import staport.finance.gBanque.demandesCaution.dtos.request.DemandeCautionCreateDto;
import staport.finance.gBanque.demandesCaution.dtos.response.DateSouhaiteeProposeeDto;
import staport.finance.gBanque.demandesCaution.dtos.response.DemandeCautionResponseDto;
import staport.finance.gBanque.demandesCaution.entities.DemandeCaution;
import staport.finance.gBanque.demandesCaution.dtos.response.FichierModeleStandardCautionDto;
import staport.finance.gBanque.demandesCaution.enums.ContexteDemandeCaution;
import staport.finance.gBanque.demandesCaution.mappers.DemandeCautionMapper;
import staport.finance.gBanque.demandesCaution.repositories.DemandeCautionRepository;
import staport.finance.gBanque.marches.service.IMarcheService;
import staport.finance.gBanque.exception.customExceptions.ResourceNotFoundException;
import staport.finance.gBanque.demandesCaution.enums.ModeleCautionDemande;
import staport.finance.gBanque.exception.customExceptions.FileStorageException;
import staport.finance.gBanque.exception.customExceptions.ValidationException;
import org.springframework.web.multipart.MultipartFile;
import java.io.IOException;
import java.time.LocalDate;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import staport.finance.gBanque.demandesCaution.enums.StatutDemandeCaution;

@Service
@Transactional(readOnly = true)
public class DemandeCautionService implements IDemandeCautionService {

    private static final Logger log = LoggerFactory.getLogger(DemandeCautionService.class);

    private final DemandeCautionRepository repository;
    private final DemandeCautionMapper mapper;
    private final IMarcheService marcheService;
    private final DateSouhaiteeRegle dateSouhaiteeRegle;
    private final DemandeCautionPdfService documentPdf;

    public DemandeCautionService(DemandeCautionRepository repository, DemandeCautionMapper mapper,
                                 IMarcheService marcheService, DateSouhaiteeRegle dateSouhaiteeRegle,
                                 DemandeCautionPdfService documentPdf) {
        this.repository = repository;
        this.mapper = mapper;
        this.marcheService = marcheService;
        this.dateSouhaiteeRegle = dateSouhaiteeRegle;
        this.documentPdf = documentPdf;
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    @AuditableAction(operation = AuditOperation.CREATE, entity = DemandeCaution.class)
    public DemandeCautionResponseDto creer(DemandeCautionCreateDto dto, MultipartFile exempleModele, String username) {
        DemandeCaution demande = mapper.toEntity(dto);
        appliquerExemple(demande, dto, exempleModele);
        appliquerMarche(demande, dto);
        demande.setStatut(StatutDemandeCaution.A_VALIDER_DT);
        demande.setCreePar(username);
        DemandeCaution saved = repository.save(demande);
        log.info("Demande de caution enregistrée — id: {}, référence: {}, auteur: {}",
                saved.getId(), saved.getReferenceContexte(), username);
        return mapper.toDto(saved);
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    @AuditableAction(operation = AuditOperation.UPDATE, entity = DemandeCaution.class)
    public DemandeCautionResponseDto modifier(Long id, DemandeCautionCreateDto dto, MultipartFile exempleModele) {
        DemandeCaution demande = trouver(id);
        exigerAvantValidationDt(demande, "modifiée");
        mapper.updateEntity(dto, demande);
        appliquerExemple(demande, dto, exempleModele);
        appliquerMarche(demande, dto);
        DemandeCaution saved = repository.save(demande);
        log.info("Demande de caution modifiée — id: {}, référence: {}", saved.getId(), saved.getReferenceContexte());
        return mapper.toDto(saved);
    }

    @Override
    @Transactional
    @AuditableAction(operation = AuditOperation.DELETE, entity = DemandeCaution.class)
    public void supprimer(Long id) {
        DemandeCaution demande = trouver(id);
        exigerAvantValidationDt(demande, "supprimée");
        repository.delete(demande);
        log.info("Demande de caution supprimée — id: {}, référence: {}", id, demande.getReferenceContexte());
    }

    @Override
    public DateSouhaiteeProposeeDto proposerDateSouhaitee(LocalDate dateOuverture) {
        return dateSouhaiteeRegle.proposer(dateOuverture);
    }

    /**
     * Exemple joint : obligatoire pour un modèle spécifique (un exemple déjà enregistré suffit en
     * modification), refusé pour un modèle standard (l'exemple éventuel est alors retiré).
     */
    private void appliquerExemple(DemandeCaution demande, DemandeCautionCreateDto dto, MultipartFile exempleModele) {
        boolean fichierFourni = exempleModele != null && !exempleModele.isEmpty();
        if (dto.modeleCaution() != ModeleCautionDemande.SPECIFIQUE) {
            if (fichierFourni) {
                throw new ValidationException("Un exemple joint n'est accepté que pour un modèle spécifique.");
            }
            demande.setExempleNomFichier(null);
            demande.setExempleTypeContenu(null);
            demande.setExempleContenu(null);
            return;
        }
        if (!fichierFourni) {
            if (demande.getExempleNomFichier() == null) {
                throw new ValidationException("Joignez l'exemple du modèle spécifique choisi.");
            }
            return;
        }
        try {
            demande.setExempleNomFichier(exempleModele.getOriginalFilename());
            demande.setExempleTypeContenu(exempleModele.getContentType());
            demande.setExempleContenu(exempleModele.getBytes());
        } catch (IOException ex) {
            throw new FileStorageException("Impossible de lire l'exemple du modèle spécifique.", ex);
        }
    }

    /**
     * Le contexte découle du type de caution. Marché acquis : la demande est rattachée au marché actif
     * sélectionné ; les données de référence (numéro, nom, montant, maître d'ouvrage) sont celles que
     * l'utilisateur a validées ou modifiées à l'écran, le marché lui-même n'est pas modifié. Caution diverse : seul
     * le fournisseur est retenu, sans montant de marché ; toute autre caution n'a pas de fournisseur.
     */
    private void appliquerMarche(DemandeCaution demande, DemandeCautionCreateDto dto) {
        demande.setContexte(dto.typeCaution().contexte());
        if (demande.getContexte() == ContexteDemandeCaution.FOURNISSEUR) {
            demande.setFournisseur(dto.fournisseur().trim());
            demande.setMontantMarche(null);
        } else {
            demande.setFournisseur(null);
        }
        if (dto.marcheId() == null) {
            demande.setMarche(null);
            return;
        }
        var marche = marcheService.findOrThrow(dto.marcheId());
        if (!marche.isActif()) {
            throw new ResourceNotFoundException("Le marché sélectionné est archivé et ne peut pas recevoir de demande");
        }
        demande.setMarche(marche);
    }

    /** Une demande validée (ou refusée) par la DT ne se modifie ni ne se supprime plus. */
    private static void exigerAvantValidationDt(DemandeCaution demande, String action) {
        if (demande.getStatut() != StatutDemandeCaution.A_VALIDER_DT) {
            throw new ValidationException("La demande n° " + demande.getId() + " ne peut plus être " + action
                    + " : la Direction technique l'a déjà validée ou refusée.");
        }
    }

    private DemandeCaution trouver(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Demande de caution introuvable : " + id));
    }

    @Override
    public Page<DemandeCautionResponseDto> lister(StatutDemandeCaution statut, String recherche, Pageable pageable) {
        return repository.findAll((root, query, cb) -> {
            var predicates = new java.util.ArrayList<jakarta.persistence.criteria.Predicate>();
            if (statut != null) predicates.add(cb.equal(root.get("statut"), statut));
            if (recherche != null && !recherche.isBlank()) {
                String motif = "%" + recherche.trim().toLowerCase(java.util.Locale.ROOT) + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("referenceContexte")), motif),
                        cb.like(cb.lower(root.get("nomMarche")), motif),
                        cb.like(cb.lower(root.get("maitreOuvrage")), motif)));
            }
            return cb.and(predicates.toArray(jakarta.persistence.criteria.Predicate[]::new));
        }, pageable).map(mapper::toDto);
    }

    @Override
    public DemandeCautionResponseDto consulter(Long id) {
        return mapper.toDto(trouver(id));
    }

    @Override
    public long compter(StatutDemandeCaution statut) {
        return repository.countByStatut(statut);
    }

    @Override
    public FichierModeleStandardCautionDto document(List<Long> demandeIds) {
        List<DemandeCaution> demandes = DemandeCautionCircuitService.toutesOuErreur(repository, demandeIds);
        return new FichierModeleStandardCautionDto(DemandeCautionPdfService.nomFichier(demandes), documentPdf.generer(demandes));
    }
}
