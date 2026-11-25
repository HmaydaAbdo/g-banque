package staport.finance.gBanque.creditspot.services;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import staport.finance.gBanque.creditspot.dtos.request.DeblocageCreditSpotRequestDto;
import staport.finance.gBanque.creditspot.dtos.request.DeblocageCreditSpotSearchDto;
import staport.finance.gBanque.creditspot.dtos.response.DeblocageCreditSpotResponseDto;

/** Façade publique des déblocages de crédit spot. */
public interface IDeblocageCreditSpotService {

    /** Crée un déblocage PREVU : crédit actif, dates cohérentes avec le crédit, plafond respecté. */
    DeblocageCreditSpotResponseDto creer(DeblocageCreditSpotRequestDto dto);

    DeblocageCreditSpotResponseDto getById(Long id);

    Page<DeblocageCreditSpotResponseDto> rechercher(DeblocageCreditSpotSearchDto criteres, Pageable pageable);

    /** Réservée à un déblocage PREVU (un déblocage PAYE se corrige depuis sa transaction) ; le crédit peut changer. */
    DeblocageCreditSpotResponseDto modifier(Long id, DeblocageCreditSpotRequestDto dto);

    /** Réservée à l'administrateur système, uniquement si le déblocage est PREVU et sans transaction liée. */
    void supprimer(Long id);

    /**
     * Retour « prévu » d'un déblocage payé (administrateur système) : sa transaction de rapprochement est annulée.
     * Refusé si le crédit est archivé.
     */
    DeblocageCreditSpotResponseDto remettrePrevu(Long id);

    byte[] exporterPdf(DeblocageCreditSpotSearchDto criteres);

    byte[] exporterExcel(DeblocageCreditSpotSearchDto criteres);
}
