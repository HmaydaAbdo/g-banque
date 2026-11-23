package staport.finance.gBanque.demandesCaution.dtos.response;

/** Colonne lue par position : champ de l'application et intitulé trouvé dans l'en-tête du fichier. */
public record CorrespondanceColonneImportDto(int position, String champ, String enteteFichier) {
}
