package staport.finance.gBanque.demandesCaution.dtos.response;

import java.time.LocalDate;

/**
 * Date souhaitée de réception proposée pour une date d'ouverture : {@code urgente} quand le délai en vigueur
 * ({@code delaiJoursOuvres}) ne peut plus être respecté ; {@code compteARebours} : jours restants avant cette ouverture
 * (GBAN-81).
 */
public record DateSouhaiteeProposeeDto(LocalDate dateSouhaitee, boolean urgente, int delaiJoursOuvres,
                                       CompteAReboursDto compteARebours) {
}
