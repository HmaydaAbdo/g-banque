package staport.finance.gBanque.demandesCaution.config.dtos;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Jours fériés d'une année et fêtes appliquées chaque année (GBAN-82). {@code enregistreeLe} : date du dernier
 * enregistrement des jours non ouvrés de l'année, nulle si l'année n'est pas enregistrée (ses jours fériés sont alors
 * calculés) ; {@code nombreWeekEnds} : samedis et dimanches enregistrés (GBAN-89).
 */
public record CalendrierJoursFeriesDto(
        int annee,
        LocalDateTime enregistreeLe,
        int nombreWeekEnds,
        List<JourFerieDto> jours,
        List<FeteFerieeDto> fetes
) {
}
