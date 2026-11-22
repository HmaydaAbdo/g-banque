package staport.finance.gBanque.LigneFonctionnelle.generalLignes.dtos;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Détail d'une ligne de caution à une date : plafond, encours et disponible, et les cautions qui composent
 * l'encours (leur somme est l'encours).
 *
 * @param dateReference date de consultation (aujourd'hui par défaut)
 * @param marcheNumero  numéro du marché d'une ligne spécifique ; {@code null} pour une ligne générale
 */
public record LigneCautionsResponse(
        LocalDate dateReference,
        String banqueNom,
        String natureLabel,
        String marcheNumero,
        BigDecimal plafond,
        BigDecimal encours,
        BigDecimal solde,
        List<CautionDeLigneDto> cautions
) {
}
