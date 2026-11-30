package staport.finance.gBanque.Bank.dtos.response;

/** Adresses e-mail du courrier des demandes de caution d'une banque (GBAN-83) ; {@code null} : aucune adresse. */
public record EmailsCourrierBanqueResponse(
        Long banqueId,
        String nom,
        String emailsCourrier
) {
}
