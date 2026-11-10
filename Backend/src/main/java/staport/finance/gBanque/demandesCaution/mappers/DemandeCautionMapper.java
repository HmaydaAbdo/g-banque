package staport.finance.gBanque.demandesCaution.mappers;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.ObjectFactory;
import staport.finance.gBanque.demandesCaution.dtos.request.DemandeCautionCreateDto;
import staport.finance.gBanque.demandesCaution.dtos.response.DemandeCautionResponseDto;
import staport.finance.gBanque.demandesCaution.entities.DemandeCaution;

@Mapper(componentModel = "spring")
public interface DemandeCautionMapper {

    @ObjectFactory
    default DemandeCaution nouvelleDemande() {
        return DemandeCaution.nouvelleDemande();
    }

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "statut", ignore = true)
    @Mapping(target = "creePar", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "marche", ignore = true)
    @Mapping(target = "exempleNomFichier", ignore = true)
    @Mapping(target = "exempleTypeContenu", ignore = true)
    @Mapping(target = "exempleContenu", ignore = true)
    DemandeCaution toEntity(DemandeCautionCreateDto dto);

    @Mapping(source = "marche.id", target = "marcheId")
    DemandeCautionResponseDto toDto(DemandeCaution demande);
}
