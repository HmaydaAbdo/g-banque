package staport.finance.gBanque.demandesCaution.dtos.request;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.FutureOrPresent;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.AssertTrue;
import staport.finance.gBanque.demandesCaution.enums.ContexteDemandeCaution;
import staport.finance.gBanque.demandesCaution.enums.TypeCautionDemande;
import staport.finance.gBanque.demandesCaution.enums.ModeDepotCaution;
import staport.finance.gBanque.demandesCaution.enums.ModeleCautionDemande;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Données saisies par Marchés pour déposer une demande de caution. Le contexte (appel d'offres, marché acquis ou
 * fournisseur) n'est pas saisi : il découle du type de caution ({@link TypeCautionDemande#contexte()}).
 */
public record DemandeCautionCreateDto(
        @NotBlank(message = "La référence de l'appel d'offres ou du marché est obligatoire")
        @Size(max = 100, message = "La référence ne peut pas dépasser 100 caractères")
        String referenceContexte,

        @NotBlank(message = "Le nom du marché est obligatoire")
        @Size(max = 255, message = "Le nom du marché ne peut pas dépasser 255 caractères")
        String nomMarche,

        /* Montant du marché ou budget : obligatoire sauf pour une caution diverse (fournisseur). */
        @DecimalMin(value = "0.01", message = "Le montant du marché doit être positif")
        @Digits(integer = 17, fraction = 2, message = "Format du montant du marché invalide")
        BigDecimal montantMarche,

        /* Fournisseur : obligatoire pour une caution diverse, absent pour toute autre caution. */
        @Size(max = 255, message = "Le fournisseur ne peut pas dépasser 255 caractères")
        String fournisseur,

        @NotNull(message = "Le type de caution est obligatoire")
        TypeCautionDemande typeCaution,

        @NotNull(message = "Le montant de la caution est obligatoire")
        @DecimalMin(value = "0.01", message = "Le montant de la caution doit être positif")
        @Digits(integer = 17, fraction = 2, message = "Format du montant de la caution invalide")
        BigDecimal montantCaution,

        @NotBlank(message = "Le maître d'ouvrage est obligatoire")
        @Size(max = 255, message = "Le maître d'ouvrage ne peut pas dépasser 255 caractères")
        String maitreOuvrage,

        @NotNull(message = "La date souhaitée est obligatoire")
        @FutureOrPresent(message = "La date souhaitée ne peut pas être dans le passé")
        LocalDate dateSouhaitee,

        @NotBlank(message = "La ville d'exécution est obligatoire")
        @Size(max = 100, message = "La ville d'exécution ne peut pas dépasser 100 caractères")
        String villeExecution,

        /* Date d'ouverture : obligatoire pour un appel d'offres, absente pour un marché acquis. */
        LocalDate dateOuverture,

        Long marcheId,

        @NotNull(message = "Le choix du modèle bancaire est obligatoire")
        ModeleCautionDemande modeleCaution,

        @NotNull(message = "Le mode de dépôt (électronique ou physique) est obligatoire")
        ModeDepotCaution modeDepot
) {
    @AssertTrue(message = "Un marché G-Banque doit être sélectionné pour toute caution autre que provisoire")
    public boolean isMarcheSelectionnePourMarcheAcquis() {
        return typeCaution == null || typeCaution.contexte() != ContexteDemandeCaution.MARCHE_ACQUIS || marcheId != null;
    }

    @AssertTrue(message = "La date d'ouverture est obligatoire pour une caution provisoire (appel d'offres)")
    public boolean isDateOuverturePresentePourAppelOffres() {
        return typeCaution == null || typeCaution.contexte() != ContexteDemandeCaution.APPEL_OFFRES || dateOuverture != null;
    }

    @AssertTrue(message = "La date d'ouverture ne concerne que les appels d'offres (caution provisoire)")
    public boolean isAucuneDateOuvertureHorsAppelOffres() {
        return typeCaution == null || typeCaution.contexte() == ContexteDemandeCaution.APPEL_OFFRES || dateOuverture == null;
    }

    @AssertTrue(message = "Le montant du marché est obligatoire")
    public boolean isMontantMarchePresentHorsFournisseur() {
        return typeCaution == null || typeCaution.contexte() == ContexteDemandeCaution.FOURNISSEUR || montantMarche != null;
    }

    @AssertTrue(message = "Le fournisseur est obligatoire pour une caution diverse")
    public boolean isFournisseurPresentPourCautionDiverse() {
        return typeCaution == null || typeCaution.contexte() != ContexteDemandeCaution.FOURNISSEUR
                || (fournisseur != null && !fournisseur.isBlank());
    }

    @AssertTrue(message = "Aucun marché G-Banque ne se rattache à une caution diverse (fournisseur)")
    public boolean isAucunMarcheGbanquePourFournisseur() {
        return typeCaution == null || typeCaution.contexte() != ContexteDemandeCaution.FOURNISSEUR || marcheId == null;
    }

    @AssertTrue(message = "Aucun marché G-Banque ne doit être sélectionné pour une caution provisoire (appel d'offres)")
    public boolean isAucunMarcheGbanquePourAppelOffres() {
        return typeCaution == null || typeCaution.contexte() != ContexteDemandeCaution.APPEL_OFFRES || marcheId == null;
    }

    /** La caution doit arriver avant l'ouverture pour que le dossier puisse être soumis (GBAN-80). */
    @AssertTrue(message = "La date souhaitée doit être antérieure à la date d'ouverture")
    public boolean isDateSouhaiteeAvantOuverture() {
        return dateOuverture == null || dateSouhaitee == null || dateSouhaitee.isBefore(dateOuverture);
    }
}
