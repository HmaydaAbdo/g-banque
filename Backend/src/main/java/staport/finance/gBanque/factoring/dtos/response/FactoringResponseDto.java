package staport.finance.gBanque.factoring.dtos.response;

import staport.finance.gBanque.prefinancement.enums.Status;
import staport.finance.gBanque.prefinancement.enums.Type;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Représentation exposée au client d'un factoring.
 */
public record FactoringResponseDto(
        Long id,
        Long marcheId,
        String marcheName,
        String marcheNumero,
        Long banqueId,
        String banqueName,
        LocalDate dateEmission,
        BigDecimal montant,
        String observation,
        Type type,
        LocalDate dateOperation,
        LocalDate dateValeur,
        Status status,
        String libelle,
        /** Part de dépassement du cumul des remboursements sur cette ligne payée (GBAN-40) ; {@code null} = aucun. */
        BigDecimal depassement
) {

    /** Copie de ce DTO avec son dépassement, calculé à l'affichage. */
    public FactoringResponseDto avecDepassement(BigDecimal depassement) {
        return new FactoringResponseDto(id, marcheId, marcheName, marcheNumero, banqueId, banqueName, dateEmission, montant, observation,
                type, dateOperation, dateValeur, status, libelle, depassement);
    }
}
