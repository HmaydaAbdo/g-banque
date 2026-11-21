package staport.finance.gBanque.demandesCaution.dtos.response;

/**
 * Anomalie relevée sur une ligne du fichier d'import. {@code champ} désigne la propriété de la ligne
 * concernée ; une anomalie bloquante doit être corrigée avant de continuer, un avertissement informe.
 */
public record AnomalieImportDto(String champ, String message, boolean bloquante) {
}
