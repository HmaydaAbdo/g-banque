package staport.finance.gBanque.demandesCaution.services;

import staport.finance.gBanque.demandesCaution.dtos.response.FichierModeleStandardCautionDto;
import java.util.List;

import staport.finance.gBanque.demandesCaution.dtos.request.DemandeCautionCreateDto;
import staport.finance.gBanque.demandesCaution.dtos.response.DateSouhaiteeProposeeDto;
import staport.finance.gBanque.demandesCaution.dtos.response.DemandeCautionResponseDto;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import staport.finance.gBanque.demandesCaution.enums.StatutDemandeCaution;

import java.time.LocalDate;

public interface IDemandeCautionService {
    DemandeCautionResponseDto creer(DemandeCautionCreateDto dto, MultipartFile exempleModele, String username);
    DemandeCautionResponseDto modifier(Long id, DemandeCautionCreateDto dto, MultipartFile exempleModele);
    void supprimer(Long id);
    Page<DemandeCautionResponseDto> lister(StatutDemandeCaution statut, String recherche, Pageable pageable);
    DemandeCautionResponseDto consulter(Long id);
    long compter(StatutDemandeCaution statut);
    /** Date souhaitée de réception proposée pour une date d'ouverture (ouverture − délai en jours ouvrés). */
    DateSouhaiteeProposeeDto proposerDateSouhaitee(LocalDate dateOuverture);
    /**
     * PDF interne d'une ou plusieurs demandes, à tout état du circuit, avec les validations électroniques déjà acquises.
     * Rien n'est enregistré : le regroupement n'existe que le temps de l'impression.
     */
    FichierModeleStandardCautionDto document(List<Long> demandeIds);
}
