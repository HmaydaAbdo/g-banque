package staport.finance.gBanque.demandesCaution.enums;

/**
 * États du circuit interne d'une demande de caution, sans papier ni scan (GBAN-76, GBAN-77) : la Direction technique
 * puis la Direction financière valident ou refusent dans G-Banque. Aucun déplacement manuel : l'état change à chaque
 * validation ou refus.
 */
public enum StatutDemandeCaution {
    /** Demande enregistrée par Marchés ; la Direction technique (DT) la valide ou la refuse. */
    A_VALIDER_DT,
    /** Validée par la DT ; la Direction financière (DAF) choisit la banque, puis valide ou refuse. */
    A_VALIDER_DAF,
    /** Validée par la DAF, dépôt physique : le secrétariat remet la demande au coursier, qui la dépose à la banque. */
    A_RECUPERER_SECRETARIAT,
    /** Validée par la DAF, dépôt électronique : Marchés dépose la demande sur le portail des marchés publics. */
    A_DEPOSER_PORTAIL,
    /** Refusée par la DT ou la DAF, avec un motif : état définitif. */
    REFUSEE;

    /** Libellé affiché, identique à celui des écrans. */
    public String libelle() {
        return switch (this) {
            case A_VALIDER_DT -> "À valider DT";
            case A_VALIDER_DAF -> "À valider DAF";
            case A_RECUPERER_SECRETARIAT -> "À récupérer par secrétariat";
            case A_DEPOSER_PORTAIL -> "À déposer sur le portail";
            case REFUSEE -> "Refusée";
        };
    }
}
