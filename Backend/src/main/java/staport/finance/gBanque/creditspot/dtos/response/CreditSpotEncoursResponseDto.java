package staport.finance.gBanque.creditspot.dtos.response;

import java.time.LocalDate;
import java.util.List;

/** Détail de l'encours d'un crédit spot à une date (GBAN-71) : le crédit, puis les mouvements qui expliquent son encours. */
public record CreditSpotEncoursResponseDto(
        CreditSpotResponseDto credit,
        LocalDate dateReference,
        boolean payeSeulement,
        List<MouvementEncoursCreditSpotDto> mouvements
) {}
