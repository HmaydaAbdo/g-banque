package staport.finance.gBanque.creditspot.mappers;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import staport.finance.gBanque.creditspot.dtos.response.CreditSpotResponseDto;
import staport.finance.gBanque.creditspot.entities.CreditSpot;

@Mapper(componentModel = "spring")
public interface CreditSpotMapper {

    @Mapping(target = "banqueId", source = "banque.id")
    @Mapping(target = "banqueNom", source = "banque.nom")
    CreditSpotResponseDto toResponseDto(CreditSpot entity);
}
