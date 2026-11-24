package staport.finance.gBanque.creditspot.services;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import staport.finance.gBanque.creditspot.dtos.request.CreditSpotRequestDto;
import staport.finance.gBanque.creditspot.dtos.request.CreditSpotSearchDto;
import staport.finance.gBanque.creditspot.dtos.response.CreditSpotResponseDto;

/** Façade publique du domaine Crédit spot. */
public interface ICreditSpotService {

    CreditSpotResponseDto creer(CreditSpotRequestDto dto);

    CreditSpotResponseDto getById(Long id);

    Page<CreditSpotResponseDto> rechercher(CreditSpotSearchDto criteres, Pageable pageable);

    /** Refusée sur un crédit archivé. */
    CreditSpotResponseDto modifier(Long id, CreditSpotRequestDto dto);

    /** Un crédit archivé ne reçoit plus de mouvement et ne se réactive pas. */
    CreditSpotResponseDto archiver(Long id);

    void supprimer(Long id);

    byte[] exporterPdf(CreditSpotSearchDto criteres);

    byte[] exporterExcel(CreditSpotSearchDto criteres);
}
