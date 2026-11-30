package staport.finance.gBanque.demandesCaution.config.dtos;

import staport.finance.gBanque.demandesCaution.enums.StatutJourFerie;
import staport.finance.gBanque.demandesCaution.enums.TypeFeteFeriee;

import java.time.LocalDate;

/**
 * Un jour férié d'une année (GBAN-82). Pour une fête religieuse, {@code feteId}, {@code anneeHegire},
 * {@code premierJour} et {@code premierJourEstime} identifient l'occurrence à confirmer ou corriger ; pour un jour
 * ajouté, {@code ponctuelId} permet de le retirer.
 */
public record JourFerieDto(
        LocalDate date,
        String libelle,
        TypeFeteFeriee type,
        StatutJourFerie statut,
        Long feteId,
        Integer anneeHegire,
        LocalDate premierJour,
        LocalDate premierJourEstime,
        int nombreJours,
        Long ponctuelId
) {
}
