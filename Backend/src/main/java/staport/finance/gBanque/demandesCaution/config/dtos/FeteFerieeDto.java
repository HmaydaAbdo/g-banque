package staport.finance.gBanque.demandesCaution.config.dtos;

import staport.finance.gBanque.demandesCaution.enums.TypeFeteFeriee;

/** Fête appliquée chaque année, avec son repère de date lisible (« 30 juillet », « 1er Chawwal »). */
public record FeteFerieeDto(
        Long id,
        String libelle,
        TypeFeteFeriee type,
        String repere,
        int nombreJours,
        boolean active
) {
}
