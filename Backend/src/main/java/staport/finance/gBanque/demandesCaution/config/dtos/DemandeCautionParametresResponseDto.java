package staport.finance.gBanque.demandesCaution.config.dtos;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

/** Paramètres du domaine Caution : délai avant l'ouverture (GBAN-80) et taux de TVA des commissions en % (GBAN-83). */
public record DemandeCautionParametresResponseDto(int delaiJoursOuvres, BigDecimal tauxTvaCommission,
                                                  OffsetDateTime dateModification) {
}
