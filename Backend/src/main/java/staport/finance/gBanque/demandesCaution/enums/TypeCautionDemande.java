package staport.finance.gBanque.demandesCaution.enums;

/** Types de caution proposés à la création d'une demande interne. */
public enum TypeCautionDemande {
    DEFINITIVE,
    PROVISOIRE,
    AVANCE,
    RETENUE_GARANTIE;

    /**
     * Contexte imposé par le type : une caution provisoire accompagne un appel d'offres (saisie
     * manuelle), toute autre caution se rattache à un marché acquis.
     */
    public ContexteDemandeCaution contexte() {
        return this == PROVISOIRE ? ContexteDemandeCaution.APPEL_OFFRES : ContexteDemandeCaution.MARCHE_ACQUIS;
    }
}
