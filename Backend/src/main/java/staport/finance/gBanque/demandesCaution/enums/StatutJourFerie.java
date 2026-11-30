package staport.finance.gBanque.demandesCaution.enums;

/** Origine de la date d'un jour férié d'une année donnée (GBAN-82). */
public enum StatutJourFerie {
    /** Fête civile : date fixe, connue d'office. */
    AUTOMATIQUE,
    /** Fête religieuse dont la date est estimée par le calendrier hégirien, pas encore confirmée. */
    ESTIMEE,
    /** Fête religieuse dont l'administrateur a saisi la date annoncée. */
    CONFIRMEE,
    /** Jour férié ponctuel ajouté par l'administrateur. */
    AJOUTE
}
