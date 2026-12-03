package staport.finance.gBanque.Agios.mapper;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import staport.finance.gBanque.Agios.dtos.AgiosResponseDto;
import staport.finance.gBanque.Agios.entities.Agios;
import java.math.BigDecimal;

/**
 * Mapper MapStruct pour le module Agios.
 * Conversion uniquement — aucune logique métier.
 */
@Mapper(componentModel = "spring")
public interface AgiosMapper {

    default AgiosResponseDto toResponseDto(Agios entity) {
        return toResponseDto(entity, null);
    }

    /** {@code montantComplements} : somme des facturés des compléments de l'agios (null s'il n'en a pas). */
    @Mapping(target = "banqueId",  source = "entity.banque.id")
    @Mapping(target = "banqueNom", source = "entity.banque.nom")
    @Mapping(target = "marcheId", source = "entity.marche.id")
    @Mapping(target = "marcheNumero", source = "entity.marche.numero")
    @Mapping(target = "individuel", expression = "java(entity.estIndividuel())")
    @Mapping(target = "montantComplements", source = "montantComplements")
    @Mapping(target = "ecart", expression = "java(ecart(entity, montantComplements))")
    @Mapping(target = "natureEcart", expression = "java(natureEcart(entity, montantComplements))")
    AgiosResponseDto toResponseDto(Agios entity, BigDecimal montantComplements);

    /** Écart facturé − calculé, compléments inclus dans le facturé ; null sans facturé ou sans calculé. */
    default BigDecimal ecart(Agios entity, BigDecimal montantComplements) {
        if (entity.getMontantFacture() == null || entity.getMontantCalcule() == null) return null;
        BigDecimal facture = montantComplements == null
                ? entity.getMontantFacture()
                : entity.getMontantFacture().add(montantComplements);
        return facture.subtract(entity.getMontantCalcule());
    }

    /** Écart (en DH, valeur absolue) en deçà duquel — borne incluse — l'écart est accepté et considéré comme nul (décision Finance). */
    BigDecimal SEUIL_ECART_ACCEPTE = BigDecimal.ONE;

    default String natureEcart(Agios entity, BigDecimal montantComplements) {
        BigDecimal ecart = ecart(entity, montantComplements);
        if (ecart == null) return null;
        if (ecart.abs().compareTo(SEUIL_ECART_ACCEPTE) <= 0) return "AUCUN_ECART";
        return ecart.signum() > 0 ? "RECLAMATION" : "BENEFIQUE";
    }
}
