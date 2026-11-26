package staport.finance.gBanque.demandesCaution.config.dtos;

import java.time.OffsetDateTime;

public record DemandeCautionParametresResponseDto(int delaiJoursOuvres, OffsetDateTime dateModification) {
}
