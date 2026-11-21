package staport.finance.gBanque.fraisBancaires.arreteCompte.mapper;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;
import staport.finance.gBanque.fraisBancaires.arreteCompte.dtos.FraisArreteCompteConfigRequestDto;
import staport.finance.gBanque.fraisBancaires.arreteCompte.dtos.FraisArreteCompteConfigResponseDto;
import staport.finance.gBanque.fraisBancaires.arreteCompte.entities.FraisArreteCompteConfig;

@Mapper(componentModel = "spring")
public interface FraisArreteCompteConfigMapper {

    /** L'association banque est résolue par le service (IBanqueService.findOrThrow). */
    @Mapping(target = "banque", ignore = true)
    FraisArreteCompteConfig toEntity(FraisArreteCompteConfigRequestDto dto);

    @Mapping(source = "banque.id", target = "banqueId")
    @Mapping(source = "banque.nom", target = "banqueNom")
    FraisArreteCompteConfigResponseDto toResponseDto(FraisArreteCompteConfig entity);

    @Mapping(target = "banque", ignore = true)
    void updateEntity(FraisArreteCompteConfigRequestDto dto, @MappingTarget FraisArreteCompteConfig entity);
}
