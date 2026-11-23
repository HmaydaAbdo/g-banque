package staport.finance.gBanque.demandesCaution.mappers;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;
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
    @Mapping(target = "contexte", ignore = true)
    @Mapping(target = "dossier", ignore = true)
    @Mapping(target = "banque", ignore = true)
    @Mapping(target = "exempleNomFichier", ignore = true)
    @Mapping(target = "exempleTypeContenu", ignore = true)
    @Mapping(target = "exempleContenu", ignore = true)
    DemandeCaution toEntity(DemandeCautionCreateDto dto);

    /** Report des champs saisis sur une demande existante (statut, auteur et exemple gérés par le service). */
    @Mapping(target = "id", ignore = true)
    @Mapping(target = "statut", ignore = true)
    @Mapping(target = "creePar", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "marche", ignore = true)
    @Mapping(target = "contexte", ignore = true)
    @Mapping(target = "dossier", ignore = true)
    @Mapping(target = "banque", ignore = true)
    @Mapping(target = "exempleNomFichier", ignore = true)
    @Mapping(target = "exempleTypeContenu", ignore = true)
    @Mapping(target = "exempleContenu", ignore = true)
    void updateEntity(DemandeCautionCreateDto dto, @MappingTarget DemandeCaution demande);

    @Mapping(source = "marche.id", target = "marcheId")
    @Mapping(source = "dossier.id", target = "dossierId")
    @Mapping(source = "banque.id", target = "banqueId")
    @Mapping(source = "banque.nom", target = "banqueNom")
    DemandeCautionResponseDto toDto(DemandeCaution demande);
}
