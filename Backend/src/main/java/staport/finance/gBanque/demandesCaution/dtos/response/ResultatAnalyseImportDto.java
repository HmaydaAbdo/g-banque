package staport.finance.gBanque.demandesCaution.dtos.response;

import java.util.List;

/** Résultat de l'analyse d'un fichier d'import : rien n'est enregistré à cette étape. */
public record ResultatAnalyseImportDto(
        List<LigneImportDto> lignes,
        List<String> colonnesIgnorees,
        int lignesExemplesIgnorees
) {
}
