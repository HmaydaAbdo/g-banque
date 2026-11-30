package staport.finance.gBanque.demandesCaution.services;

import java.time.LocalDate;

/** Jours fériés exclus des jours ouvrés, en plus des samedis et dimanches (GBAN-82). */
@FunctionalInterface
public interface JoursFeries {

    /** Aucun jour férié : seuls les samedis et dimanches sont exclus. */
    JoursFeries AUCUN = date -> false;

    boolean estFerie(LocalDate date);
}
