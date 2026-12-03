package staport.finance.gBanque.demandesCaution.enums;

/** Types de caution proposés à la création d'une demande interne. */
public enum TypeCautionDemande {
    DEFINITIVE,
    PROVISOIRE,
    AVANCE,
    RETENUE_GARANTIE,
    DIVERSE;

    /**
     * Contexte imposé par le type : une caution provisoire accompagne un appel d'offres (saisie manuelle), une caution
     * diverse se rattache à un fournisseur, toute autre caution à un marché acquis.
     */
    public ContexteDemandeCaution contexte() {
        return switch (this) {
            case PROVISOIRE -> ContexteDemandeCaution.APPEL_OFFRES;
            case DIVERSE -> ContexteDemandeCaution.FOURNISSEUR;
            case DEFINITIVE, AVANCE, RETENUE_GARANTIE -> ContexteDemandeCaution.MARCHE_ACQUIS;
        };
    }

    /** Libellé court, partagé par le document interne et le courrier à la banque. */
    public String libelleCourt() {
        return switch (this) {
            case PROVISOIRE -> "Provisoire";
            case DEFINITIVE -> "Définitive";
            case AVANCE -> "Restitution d’avance";
            case RETENUE_GARANTIE -> "Retenue de garantie";
            case DIVERSE -> "Diverse";
        };
    }

    /** Libellé complet de la nature de la caution. */
    public String libelleLong() {
        return switch (this) {
            case PROVISOIRE -> "Caution provisoire";
            case DEFINITIVE -> "Caution définitive";
            case AVANCE -> "Caution de restitution d’avance";
            case RETENUE_GARANTIE -> "Retenue de garantie";
            case DIVERSE -> "Caution diverse";
        };
    }
}
