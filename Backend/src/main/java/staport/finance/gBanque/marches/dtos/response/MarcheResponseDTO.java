package staport.finance.gBanque.marches.dtos.response;

import java.math.BigDecimal;
import java.time.LocalDate;

public record MarcheResponseDTO(
        Long id,
        String numero,
        String nom,
        BigDecimal montant,
        String maitreDouvrage,
        LocalDate dateDebutDesTravaux,
        LocalDate dateDAchievementDesTravaux,
        Long banqueId,
        String banqueNom,
        boolean actif,
        LocalDate createdAt,
        LocalDate modifiedAt,
        /** Dépassement total des remboursements sur les déblocages de ce marché (GBAN-40), calculé à l'affichage ; {@code null} = aucun. */
        BigDecimal depassement
) {

    /** Copie de ce DTO avec son dépassement. */
    public MarcheResponseDTO avecDepassement(BigDecimal depassement) {
        return new MarcheResponseDTO(id, numero, nom, montant, maitreDouvrage, dateDebutDesTravaux, dateDAchievementDesTravaux,
                banqueId, banqueNom, actif, createdAt, modifiedAt, depassement);
    }
}
