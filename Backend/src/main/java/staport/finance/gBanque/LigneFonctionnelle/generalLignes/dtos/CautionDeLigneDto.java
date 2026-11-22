package staport.finance.gBanque.LigneFonctionnelle.generalLignes.dtos;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Caution comptée dans l'encours d'une ligne de caution à la date de consultation. */
public record CautionDeLigneDto(
        Long id,
        String numeroCaution,
        String marcheNumero,
        String designation,
        BigDecimal montant,
        LocalDate dateDePrise,
        LocalDate dateDeMainLevee
) {
}
