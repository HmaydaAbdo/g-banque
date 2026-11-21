package staport.finance.gBanque.demandesCaution.dtos.response;

import java.util.List;

/**
 * Ce qui existe déjà pour la référence d'une ligne : demandes et cautions enregistrées, et autres
 * lignes du même fichier (numéros de ligne). L'utilisateur décide de garder ou d'exclure la ligne.
 */
public record DoublonImportDto(
        List<DemandeExistanteDto> demandes,
        List<CautionExistanteDto> cautions,
        List<Integer> autresLignes
) {
    public boolean vide() {
        return demandes.isEmpty() && cautions.isEmpty() && autresLignes.isEmpty();
    }
}
