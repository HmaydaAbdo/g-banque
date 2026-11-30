package staport.finance.gBanque.demandesCaution.dtos.response;

import staport.finance.gBanque.demandesCaution.enums.UrgenceOuverture;

/**
 * Compte à rebours avant l'ouverture de l'appel d'offres (GBAN-81) : {@code jours} calendaires restants (négatif quand
 * l'ouverture est passée) et l'urgence déduite du délai en jours ouvrés des paramètres des cautions.
 */
public record CompteAReboursDto(long jours, UrgenceOuverture urgence) {
}
