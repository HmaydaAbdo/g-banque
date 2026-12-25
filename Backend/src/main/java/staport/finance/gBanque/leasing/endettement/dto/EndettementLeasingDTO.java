package staport.finance.gBanque.leasing.endettement.dto;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

/** Tableau « Endettement leasing » d'une période. */
public record EndettementLeasingDTO(

        @Schema(description = "Position au 31/12 de l'année précédant la période")
        LigneEndettementDTO cumul,

        @Schema(description = "Un élément par mois de la période, dans l'ordre chronologique")
        List<LigneEndettementDTO> mois,

        @Schema(description = "Somme des mois, sans endettement")
        LigneEndettementDTO total) {
}
