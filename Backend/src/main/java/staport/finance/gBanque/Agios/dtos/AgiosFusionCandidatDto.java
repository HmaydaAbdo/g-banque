package staport.finance.gBanque.Agios.dtos;

import staport.finance.gBanque.Agios.enums.TypeAgios;

import java.math.BigDecimal;
import java.util.List;

/**
 * Groupe d'agios de marché fusionnables (décision HMAYDA du 04/12/2026) : agios à payer d'une même banque, d'un même
 * type et d'une même période, au moins deux, proposés par la fenêtre « Fusionner des agios ».
 */
public record AgiosFusionCandidatDto(
        Long banqueId,
        String banqueNom,
        TypeAgios typeAgios,
        String periodicite,
        Integer periodeNumero,
        Integer annee,
        /** Somme des calculés des agios du groupe. */
        BigDecimal totalCalcule,
        /** Agios de marché du groupe, par numéro de marché. */
        List<AgiosResponseDto> agios
) {}
