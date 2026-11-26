package staport.finance.gBanque.demandesCaution.dtos.response;

import java.util.List;

/**
 * Résultat de l'analyse d'un fichier d'import : rien n'est enregistré à cette étape. {@code delaiJoursOuvres} est le
 * délai avant l'ouverture en vigueur (paramètres des cautions), utilisé pour proposer les dates souhaitées.
 */
public record ResultatAnalyseImportDto(
        List<LigneImportDto> lignes,
        int lignesExemplesIgnorees,
        int delaiJoursOuvres
) {
}
