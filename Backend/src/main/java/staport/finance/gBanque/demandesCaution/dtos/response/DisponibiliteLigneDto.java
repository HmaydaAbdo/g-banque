package staport.finance.gBanque.demandesCaution.dtos.response;

import java.math.BigDecimal;

/**
 * Situation de la ligne de caution qu'une demande consommerait si la banque choisie était retenue. Le disponible
 * « avant » tient compte des autres demandes de la même validation DAF déjà examinées sur la même ligne.
 */
public record DisponibiliteLigneDto(
        Long demandeId,
        Long banqueId,
        String banqueNom,
        boolean ligneTrouvee,
        String typeLigne,
        String natureLibelle,
        BigDecimal plafond,
        BigDecimal encoursActuel,
        BigDecimal disponibleAvant,
        BigDecimal montantDemande,
        BigDecimal disponibleApres,
        boolean depassement,
        String message
) {
}
