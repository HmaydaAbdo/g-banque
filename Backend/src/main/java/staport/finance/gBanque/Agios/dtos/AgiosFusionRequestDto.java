package staport.finance.gBanque.Agios.dtos;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

/** Agios de marché à fusionner (GBAN-93) : au moins deux, de la même banque, du même type et de la même période. */
public record AgiosFusionRequestDto(
        @NotNull(message = "Choisissez les agios à fusionner")
        @Size(min = 2, message = "Choisissez au moins deux agios de marché à fusionner")
        List<Long> agiosIds
) {}
