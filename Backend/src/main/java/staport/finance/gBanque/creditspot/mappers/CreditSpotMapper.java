package staport.finance.gBanque.creditspot.mappers;

import java.math.BigDecimal;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import staport.finance.gBanque.creditspot.dtos.response.CreditSpotResponseDto;
import staport.finance.gBanque.creditspot.entities.CreditSpot;

@Mapper(componentModel = "spring")
public interface CreditSpotMapper {

    /** Le disponible se déduit de l'encours calculé : plafond − encours (négatif en cas de dépassement). */
    @Mapping(target = "banqueId", source = "entity.banque.id")
    @Mapping(target = "banqueNom", source = "entity.banque.nom")
    @Mapping(target = "encours", source = "encours")
    @Mapping(target = "disponible", expression = "java(entity.getPlafond().subtract(encours))")
    CreditSpotResponseDto toResponseDto(CreditSpot entity, BigDecimal encours);
}
