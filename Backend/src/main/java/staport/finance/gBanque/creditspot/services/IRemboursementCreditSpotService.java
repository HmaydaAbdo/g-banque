package staport.finance.gBanque.creditspot.services;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import staport.finance.gBanque.creditspot.dtos.request.RemboursementCreditSpotRequestDto;
import staport.finance.gBanque.creditspot.dtos.request.RemboursementCreditSpotSearchDto;
import staport.finance.gBanque.creditspot.dtos.response.RemboursementCreditSpotResponseDto;

/** Façade publique des remboursements de crédit spot (GBAN-68). */
public interface IRemboursementCreditSpotService {

    /** Crée un remboursement PREVU : crédit actif, remboursements du crédit ≤ ses déblocages. */
    RemboursementCreditSpotResponseDto creer(RemboursementCreditSpotRequestDto dto);

    RemboursementCreditSpotResponseDto getById(Long id);

    Page<RemboursementCreditSpotResponseDto> rechercher(RemboursementCreditSpotSearchDto criteres, Pageable pageable);

    /** Réservée à un remboursement PREVU (un remboursement PAYE se corrige depuis sa transaction) ; le crédit peut changer. */
    RemboursementCreditSpotResponseDto modifier(Long id, RemboursementCreditSpotRequestDto dto);

    /** Réservée à l'administrateur système, uniquement si le remboursement est PREVU et sans transaction liée. */
    void supprimer(Long id);

    /**
     * Retour « prévu » d'un remboursement payé (administrateur système) : sa transaction de rapprochement est annulée.
     * Refusé si le crédit est archivé.
     */
    RemboursementCreditSpotResponseDto remettrePrevu(Long id);

    byte[] exporterPdf(RemboursementCreditSpotSearchDto criteres);

    byte[] exporterExcel(RemboursementCreditSpotSearchDto criteres);
}
