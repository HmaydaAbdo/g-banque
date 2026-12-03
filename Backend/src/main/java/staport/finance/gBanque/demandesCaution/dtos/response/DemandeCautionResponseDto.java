package staport.finance.gBanque.demandesCaution.dtos.response;

import staport.finance.gBanque.demandesCaution.enums.ContexteDemandeCaution;
import staport.finance.gBanque.demandesCaution.enums.StatutDemandeCaution;
import staport.finance.gBanque.demandesCaution.enums.TypeCautionDemande;
import staport.finance.gBanque.demandesCaution.enums.ModeDepotCaution;
import staport.finance.gBanque.demandesCaution.enums.ModeleCautionDemande;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

/** Demande interne de caution, avec l'avancement de son circuit de validation. */
public record DemandeCautionResponseDto(
        Long id,
        ContexteDemandeCaution contexte,
        String referenceContexte,
        String nomMarche,
        BigDecimal montantMarche,
        /** Fournisseur d'une caution diverse ; absent pour toute autre caution. */
        String fournisseur,
        Long marcheId,
        ModeleCautionDemande modeleCaution,
        String exempleNomFichier,
        ModeDepotCaution modeDepot,
        TypeCautionDemande typeCaution,
        BigDecimal montantCaution,
        String maitreOuvrage,
        LocalDate dateSouhaitee,
        String villeExecution,
        LocalDate dateOuverture,
        /** Compte à rebours avant l'ouverture (GBAN-81) ; absent sans date d'ouverture. */
        CompteAReboursDto compteARebours,
        StatutDemandeCaution statut,
        Long banqueId,
        String banqueNom,
        String creePar,
        Instant createdAt,
        String validationDtPar,
        Instant validationDtLe,
        String validationDafPar,
        Instant validationDafLe,
        String refusPar,
        Instant refusLe,
        String motifRefus
) {
}
