package staport.finance.gBanque.demandesCaution.enums;

/** Raison pour laquelle un jour n'est pas ouvré (GBAN-89). */
public enum NatureJourNonOuvre {
    /** Samedi ou dimanche. */
    WEEK_END,
    /** Jour férié : fête civile, fête religieuse ou jour ajouté par l'administrateur. */
    JOUR_FERIE
}
