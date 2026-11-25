package staport.finance.gBanque.creditspot.mappers;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import staport.finance.gBanque.creditspot.dtos.response.DeblocageCreditSpotResponseDto;
import staport.finance.gBanque.creditspot.entities.DeblocageCreditSpot;

@Mapper(componentModel = "spring")
public interface DeblocageCreditSpotMapper {

    @Mapping(target = "creditSpotId", source = "creditSpot.id")
    @Mapping(target = "banqueId", source = "creditSpot.banque.id")
    @Mapping(target = "banqueNom", source = "creditSpot.banque.nom")
    @Mapping(target = "creditPlafond", source = "creditSpot.plafond")
    @Mapping(target = "creditDateDebut", source = "creditSpot.dateDebut")
    @Mapping(target = "creditDateFin", source = "creditSpot.dateFin")
    DeblocageCreditSpotResponseDto toResponseDto(DeblocageCreditSpot entity);
}
