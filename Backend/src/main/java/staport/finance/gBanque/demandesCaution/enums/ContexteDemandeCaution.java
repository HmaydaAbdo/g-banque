package staport.finance.gBanque.demandesCaution.enums;

/** Contexte dans lequel une caution est demandée ; il découle du type de caution. */
public enum ContexteDemandeCaution {
    APPEL_OFFRES,
    MARCHE_ACQUIS,
    /** Caution diverse liée à un fournisseur (saisi en texte libre), ni marché ni appel d'offres. */
    FOURNISSEUR
}
