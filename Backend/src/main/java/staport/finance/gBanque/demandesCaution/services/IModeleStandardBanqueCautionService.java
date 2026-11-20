package staport.finance.gBanque.demandesCaution.services;

import org.springframework.web.multipart.MultipartFile;
import staport.finance.gBanque.demandesCaution.dtos.response.ModeleStandardBanqueCautionDto;
import staport.finance.gBanque.demandesCaution.dtos.response.FichierModeleStandardCautionDto;

import java.util.List;

public interface IModeleStandardBanqueCautionService {
    List<ModeleStandardBanqueCautionDto> lister();
    ModeleStandardBanqueCautionDto enregistrer(Long banqueId, MultipartFile fichier, String username);
    ModeleStandardBanqueCautionDto consulter(Long id);
    ModeleStandardBanqueCautionDto modifier(Long id, Long banqueId, MultipartFile fichier);
    void supprimer(Long id);
    FichierModeleStandardCautionDto telecharger(Long id);
}
