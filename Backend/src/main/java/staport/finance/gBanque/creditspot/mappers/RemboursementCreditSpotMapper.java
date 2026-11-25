package staport.finance.gBanque.creditspot.mappers;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import staport.finance.gBanque.Agios.service.AgiosCreditSpotService.AgiosRemboursement;
import staport.finance.gBanque.creditspot.dtos.response.RemboursementCreditSpotResponseDto;
import staport.finance.gBanque.creditspot.entities.RemboursementCreditSpot;

@Mapper(componentModel = "spring")
public interface RemboursementCreditSpotMapper {

    @Mapping(target = "creditSpotId", source = "creditSpot.id")
    @Mapping(target = "banqueId", source = "creditSpot.banque.id")
    @Mapping(target = "banqueNom", source = "creditSpot.banque.nom")
    @Mapping(target = "creditPlafond", source = "creditSpot.plafond")
    @Mapping(target = "creditDateDebut", source = "creditSpot.dateDebut")
    @Mapping(target = "creditDateFin", source = "creditSpot.dateFin")
    @Mapping(target = "agiosId", ignore = true)
    @Mapping(target = "agiosTtc", ignore = true)
    @Mapping(target = "agiosRapproche", ignore = true)
    RemboursementCreditSpotResponseDto toResponseDto(RemboursementCreditSpot entity);

    /** {@code agios} : agios du remboursement, null s'il n'en a pas. */
    @Mapping(target = "id", source = "entity.id")
    @Mapping(target = "creditSpotId", source = "entity.creditSpot.id")
    @Mapping(target = "banqueId", source = "entity.creditSpot.banque.id")
    @Mapping(target = "banqueNom", source = "entity.creditSpot.banque.nom")
    @Mapping(target = "creditPlafond", source = "entity.creditSpot.plafond")
    @Mapping(target = "creditDateDebut", source = "entity.creditSpot.dateDebut")
    @Mapping(target = "creditDateFin", source = "entity.creditSpot.dateFin")
    @Mapping(target = "agiosId", source = "agios.agiosId")
    @Mapping(target = "agiosTtc", source = "agios.montantTtc")
    @Mapping(target = "agiosRapproche", source = "agios.rapproche")
    RemboursementCreditSpotResponseDto toResponseDto(RemboursementCreditSpot entity, AgiosRemboursement agios);
}
