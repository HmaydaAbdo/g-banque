package staport.finance.gBanque.demandesCaution.mappers;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;
import org.mapstruct.ObjectFactory;
import org.springframework.beans.factory.annotation.Autowired;
import staport.finance.gBanque.demandesCaution.dtos.request.DemandeCautionCreateDto;
import staport.finance.gBanque.demandesCaution.dtos.response.DemandeCautionResponseDto;
import staport.finance.gBanque.demandesCaution.entities.DemandeCaution;
import staport.finance.gBanque.demandesCaution.repositories.EnvoiEmailBanqueRepository;
import staport.finance.gBanque.demandesCaution.services.DateSouhaiteeRegle;

/** Classe abstraite (et non interface) pour injecter la règle des jours ouvrés qui calcule le compte à rebours (GBAN-81). */
@Mapper(componentModel = "spring")
public abstract class DemandeCautionMapper {

    @Autowired
    protected DateSouhaiteeRegle dateSouhaiteeRegle;

    @Autowired
    protected EnvoiEmailBanqueRepository envois;

    @ObjectFactory
    public DemandeCaution nouvelleDemande() {
        return DemandeCaution.nouvelleDemande();
    }

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "statut", ignore = true)
    @Mapping(target = "creePar", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "marche", ignore = true)
    @Mapping(target = "contexte", ignore = true)
    @Mapping(target = "validationDtPar", ignore = true)
    @Mapping(target = "validationDtLe", ignore = true)
    @Mapping(target = "validationDafPar", ignore = true)
    @Mapping(target = "validationDafLe", ignore = true)
    @Mapping(target = "refusPar", ignore = true)
    @Mapping(target = "refusLe", ignore = true)
    @Mapping(target = "motifRefus", ignore = true)
    @Mapping(target = "banque", ignore = true)
    @Mapping(target = "exempleNomFichier", ignore = true)
    @Mapping(target = "exempleTypeContenu", ignore = true)
    @Mapping(target = "exempleContenu", ignore = true)
    @Mapping(target = "demandeSigneeNomFichier", ignore = true)
    @Mapping(target = "demandeSigneeTypeContenu", ignore = true)
    @Mapping(target = "demandeSigneeContenu", ignore = true)
    @Mapping(target = "demandeSigneePar", ignore = true)
    @Mapping(target = "demandeSigneeDepartement", ignore = true)
    @Mapping(target = "demandeSigneeLe", ignore = true)
    public abstract DemandeCaution toEntity(DemandeCautionCreateDto dto);

    /** Report des champs saisis sur une demande existante (statut, auteur et exemple gérés par le service). */
    @Mapping(target = "id", ignore = true)
    @Mapping(target = "statut", ignore = true)
    @Mapping(target = "creePar", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "marche", ignore = true)
    @Mapping(target = "contexte", ignore = true)
    @Mapping(target = "validationDtPar", ignore = true)
    @Mapping(target = "validationDtLe", ignore = true)
    @Mapping(target = "validationDafPar", ignore = true)
    @Mapping(target = "validationDafLe", ignore = true)
    @Mapping(target = "refusPar", ignore = true)
    @Mapping(target = "refusLe", ignore = true)
    @Mapping(target = "motifRefus", ignore = true)
    @Mapping(target = "banque", ignore = true)
    @Mapping(target = "exempleNomFichier", ignore = true)
    @Mapping(target = "exempleTypeContenu", ignore = true)
    @Mapping(target = "exempleContenu", ignore = true)
    @Mapping(target = "demandeSigneeNomFichier", ignore = true)
    @Mapping(target = "demandeSigneeTypeContenu", ignore = true)
    @Mapping(target = "demandeSigneeContenu", ignore = true)
    @Mapping(target = "demandeSigneePar", ignore = true)
    @Mapping(target = "demandeSigneeDepartement", ignore = true)
    @Mapping(target = "demandeSigneeLe", ignore = true)
    public abstract void updateEntity(DemandeCautionCreateDto dto, @MappingTarget DemandeCaution demande);

    @Mapping(source = "marche.id", target = "marcheId")
    @Mapping(source = "banque.id", target = "banqueId")
    @Mapping(source = "banque.nom", target = "banqueNom")
    @Mapping(target = "compteARebours", expression = "java(dateSouhaiteeRegle.compteARebours(demande.getDateOuverture()))")
    @Mapping(target = "demandeManuscrite", expression = "java(demande.exigeDemandeSignee())")
    @Mapping(target = "courrierEnvoye", expression = "java(demande.exigeDemandeSignee() && envois.existsByDemandeId(demande.getId()))")
    public abstract DemandeCautionResponseDto toDto(DemandeCaution demande);
}
