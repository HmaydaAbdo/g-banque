package staport.finance.gBanque.Bank.dtos.response;

/**
 * Réglages du courrier des demandes de caution d'une banque : adresses e-mail (GBAN-83, {@code null} : aucune adresse)
 * et exigence d'une demande remplie à la main puis scannée (GBAN-96).
 */
public record EmailsCourrierBanqueResponse(
        Long banqueId,
        String nom,
        String emailsCourrier,
        boolean demandeManuscrite
) {
}
