package staport.finance.gBanque.demandesCaution.services;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import staport.finance.gBanque.Bank.entities.Banque;
import staport.finance.gBanque.Bank.services.IBanqueService;
import staport.finance.gBanque.audit.AuditOperation;
import staport.finance.gBanque.audit.AuditableAction;
import staport.finance.gBanque.demandesCaution.dtos.response.ModeleStandardBanqueCautionDto;
import staport.finance.gBanque.demandesCaution.dtos.response.FichierModeleStandardCautionDto;
import staport.finance.gBanque.demandesCaution.entities.ModeleStandardBanqueCaution;
import staport.finance.gBanque.demandesCaution.repositories.ModeleStandardBanqueCautionRepository;
import staport.finance.gBanque.exception.customExceptions.DuplicateEntryException;
import staport.finance.gBanque.exception.customExceptions.FileStorageException;
import staport.finance.gBanque.exception.customExceptions.ValidationException;
import staport.finance.gBanque.exception.customExceptions.ResourceNotFoundException;

import java.io.IOException;
import java.util.List;

@Service
@Transactional(readOnly = true)
public class ModeleStandardBanqueCautionService implements IModeleStandardBanqueCautionService {

    private final ModeleStandardBanqueCautionRepository repository;
    private final IBanqueService banqueService;

    public ModeleStandardBanqueCautionService(ModeleStandardBanqueCautionRepository repository,
                                               IBanqueService banqueService) {
        this.repository = repository;
        this.banqueService = banqueService;
    }

    @Override
    public List<ModeleStandardBanqueCautionDto> lister() {
        return repository.findAll().stream().map(this::toDto).toList();
    }

    @Override
    @Transactional
    @AuditableAction(operation = AuditOperation.CREATE, entity = ModeleStandardBanqueCaution.class)
    public ModeleStandardBanqueCautionDto enregistrer(Long banqueId, MultipartFile fichier, String username) {
        if (repository.findByBanqueId(banqueId).isPresent()) {
            throw new DuplicateEntryException("Un modèle standard existe déjà pour cette banque.");
        }
        Banque banque = banqueService.findOrThrow(banqueId);
        ModeleStandardBanqueCaution modele = ModeleStandardBanqueCaution.nouveauModele();
        modele.setBanque(banque);
        renseignerFichier(modele, fichier);
        modele.setCreePar(username);
        return toDto(repository.save(modele));
    }

    @Override
    public ModeleStandardBanqueCautionDto consulter(Long id) {
        return toDto(trouver(id));
    }

    @Override
    @Transactional
    @AuditableAction(operation = AuditOperation.UPDATE, entity = ModeleStandardBanqueCaution.class)
    public ModeleStandardBanqueCautionDto modifier(Long id, Long banqueId, MultipartFile fichier) {
        ModeleStandardBanqueCaution modele = trouver(id);
        if (!modele.getBanque().getId().equals(banqueId)) {
            if (repository.findByBanqueId(banqueId).isPresent()) {
                throw new DuplicateEntryException("Un modèle standard existe déjà pour cette banque.");
            }
            modele.setBanque(banqueService.findOrThrow(banqueId));
        }
        if (fichier != null && !fichier.isEmpty()) {
            renseignerFichier(modele, fichier);
        }
        return toDto(repository.save(modele));
    }

    @Override
    @Transactional
    @AuditableAction(operation = AuditOperation.DELETE, entity = ModeleStandardBanqueCaution.class)
    public void supprimer(Long id) {
        repository.delete(trouver(id));
    }

    @Override
    public FichierModeleStandardCautionDto telecharger(Long id) {
        ModeleStandardBanqueCaution modele = trouver(id);
        return new FichierModeleStandardCautionDto(modele.getNomFichier(), modele.getContenu());
    }

    private ModeleStandardBanqueCaution trouver(Long id) {
        return repository.findById(id).orElseThrow(
                () -> new ResourceNotFoundException("Modèle standard de caution introuvable: " + id));
    }

    private void renseignerFichier(ModeleStandardBanqueCaution modele, MultipartFile fichier) {
        if (fichier == null || fichier.isEmpty()) {
            throw new ValidationException("Le fichier du modèle bancaire est obligatoire.");
        }
        try {
            modele.setNomFichier(fichier.getOriginalFilename() == null ? "modele" : fichier.getOriginalFilename());
            modele.setTypeContenu(fichier.getContentType() == null ? "application/octet-stream" : fichier.getContentType());
            modele.setContenu(fichier.getBytes());
        } catch (IOException ex) {
            throw new FileStorageException("Impossible de lire le fichier du modèle bancaire.", ex);
        }
    }

    private ModeleStandardBanqueCautionDto toDto(ModeleStandardBanqueCaution modele) {
        return new ModeleStandardBanqueCautionDto(modele.getId(), modele.getBanque().getId(),
                modele.getBanque().getNom(), modele.getNomFichier(), modele.getTypeContenu(), modele.getCreatedAt());
    }
}
