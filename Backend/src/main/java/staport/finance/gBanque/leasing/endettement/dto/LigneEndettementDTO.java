package staport.finance.gBanque.leasing.endettement.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;

/** Une ligne du tableau : le cumul de départ, un mois ou le total. Montants en DH TTC. */
public record LigneEndettementDTO(

        @Schema(description = "Intitulé de la ligne", example = "Janvier 2026")
        String libelle,

        BigDecimal prelevement,

        BigDecimal investissement,

        @Schema(description = "Endettement à la fin de la période de la ligne ; absent sur la ligne de total", nullable = true)
        BigDecimal endettement) {
}
