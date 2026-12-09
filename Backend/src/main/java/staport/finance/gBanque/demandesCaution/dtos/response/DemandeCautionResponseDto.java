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
        String motifRefus,
        /**
         * Vrai si la banque choisie exige une demande remplie à la main et si la demande est à modèle standard (GBAN-96) :
         * le formulaire vierge est imprimé, rempli, signé, scanné puis joint, et c'est ce scan que le courrier envoie.
         */
        boolean demandeManuscrite,
        String demandeSigneeNomFichier,
        String demandeSigneePar,
        /** Département de l'auteur du scan : Marchés, Finance ou Administration. */
        String demandeSigneeDepartement,
        Instant demandeSigneeLe,
        /** Vrai quand le courrier à la banque est parti : le scan est alors figé ; calculé pour les seules demandes concernées. */
        boolean courrierEnvoye
) {
}
