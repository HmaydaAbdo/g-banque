package staport.finance.gBanque.creditspot.services;

import java.util.List;
import staport.finance.gBanque.reports.export.FormatExport;
import java.time.LocalDate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import staport.finance.gBanque.creditspot.dtos.request.CreditSpotRequestDto;
import staport.finance.gBanque.creditspot.dtos.request.CreditSpotSearchDto;
import staport.finance.gBanque.creditspot.dtos.response.CreditSpotEncoursResponseDto;
import staport.finance.gBanque.creditspot.dtos.response.CreditSpotResponseDto;

/**
 * Façade publique du domaine Crédit spot. Encours et disponible sont calculés à la date {@code dateReference}
 * (aujourd'hui si absente, jamais future) ; {@code payeSeulement} ignore les mouvements prévus (GBAN-71).
 */
public interface ICreditSpotService {

    CreditSpotResponseDto creer(CreditSpotRequestDto dto);

    CreditSpotResponseDto getById(Long id);

    Page<CreditSpotResponseDto> rechercher(CreditSpotSearchDto criteres, Pageable pageable, LocalDate dateReference,
                                           boolean payeSeulement);

    /** Détail de l'encours : le crédit et les déblocages et remboursements comptés à la date. */
    CreditSpotEncoursResponseDto encours(Long id, LocalDate dateReference, boolean payeSeulement);

    /** Refusée sur un crédit archivé. */
    CreditSpotResponseDto modifier(Long id, CreditSpotRequestDto dto);

    /** Un crédit archivé ne reçoit plus de mouvement et ne se réactive pas. */
    CreditSpotResponseDto archiver(Long id);

    void supprimer(Long id);

    byte[] exporter(CreditSpotSearchDto criteres, LocalDate dateReference, boolean payeSeulement, FormatExport format, List<String> colonnes);
}
