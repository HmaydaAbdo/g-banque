package staport.finance.gBanque.demandesCaution.enums;

/**
 * Manière dont la demande de caution parvient à la banque, choisie pour chaque demande.
 */
public enum ModeDepotCaution {
    /** Marchés dépose la demande sur le portail des marchés publics. */
    ELECTRONIQUE,
    /** Le coursier dépose la demande papier à la banque. */
    PHYSIQUE
}
