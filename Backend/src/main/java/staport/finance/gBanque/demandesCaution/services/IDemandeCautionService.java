package staport.finance.gBanque.demandesCaution.services;

import staport.finance.gBanque.demandesCaution.dtos.request.DemandeCautionCreateDto;
import staport.finance.gBanque.demandesCaution.dtos.response.DemandeCautionResponseDto;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import staport.finance.gBanque.demandesCaution.enums.StatutDemandeCaution;

public interface IDemandeCautionService {
    DemandeCautionResponseDto creer(DemandeCautionCreateDto dto, MultipartFile exempleModele, String username);
    DemandeCautionResponseDto modifier(Long id, DemandeCautionCreateDto dto, MultipartFile exempleModele);
    void supprimer(Long id);
    Page<DemandeCautionResponseDto> lister(StatutDemandeCaution statut, String recherche, Pageable pageable);
    DemandeCautionResponseDto consulter(Long id);
    long compter(StatutDemandeCaution statut);
}
