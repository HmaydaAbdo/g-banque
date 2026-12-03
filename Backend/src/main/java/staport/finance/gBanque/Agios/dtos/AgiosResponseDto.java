package staport.finance.gBanque.Agios.dtos;

import staport.finance.gBanque.prefinancement.enums.Status;

import java.math.BigDecimal;
import java.time.LocalDate;
import staport.finance.gBanque.Agios.enums.TypeAgios;

/**
 * DTO de réponse exposé par l'API Agios.
 */
public record AgiosResponseDto(

        Long id,
        String libelle,
        String observation,
        Long banqueId,
        String banqueNom,
        /** Marché de l'agios (GBAN-92) : préfinancement trimestriel, droits constatés, factoring ; null sinon. */
        Long marcheId,
        String marcheNumero,
        LocalDate dateEmission,
        LocalDate dateValeur,
        LocalDate dateOperation,
        Status status,
        TypeAgios typeAgios,
        String periodicite,
        Integer periodeNumero,
        Integer annee,
        BigDecimal montantFacture,
        BigDecimal montantCalcule,
        BigDecimal montantCalculeHt,
        Long lcnId,
        Long prefinancementId,
        Long remboursementCreditSpotId,
        boolean individuel,
        /** Agios principal dont cette ligne est un complément (null pour un agios principal). */
        Long agiosPrincipalId,
        /** Somme des facturés des compléments rattachés à cet agios principal (null s'il n'en a pas). */
        BigDecimal montantComplements,
        BigDecimal tauxAnnuel,
        BigDecimal tauxTvaCalcul,
        BigDecimal ecart,
        String natureEcart

) {}
