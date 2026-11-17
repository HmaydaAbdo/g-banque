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
        BigDecimal montant,
        Long banqueId,
        String banqueNom,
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
        boolean individuel,
        BigDecimal tauxAnnuel,
        BigDecimal tauxTvaCalcul,
        BigDecimal ecart,
        String natureEcart

) {}
