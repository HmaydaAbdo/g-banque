package staport.finance.gBanque.demandesCaution.enums;

/** Urgence d'une demande au regard de la date d'ouverture de l'appel d'offres (GBAN-81). Déduite, jamais enregistrée. */
public enum UrgenceOuverture {
    /** Plus de N jours ouvrés avant l'ouverture (N : délai des paramètres des cautions). */
    DANS_LES_DELAIS,
    /** N jours ouvrés ou moins avant l'ouverture, ouverture aujourd'hui comprise. */
    URGENTE,
    /** Ouverture passée. */
    DEPASSEE
}
