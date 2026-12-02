package staport.finance.gBanque.creditspot.services;

import java.util.List;
import staport.finance.gBanque.reports.export.FormatExport;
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

    byte[] exporter(DeblocageCreditSpotSearchDto criteres, FormatExport format, List<String> colonnes);
}
