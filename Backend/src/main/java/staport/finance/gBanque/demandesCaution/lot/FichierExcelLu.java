package staport.finance.gBanque.demandesCaution.lot;

import java.util.List;
import java.util.Map;

/**
 * Contenu brut d'un fichier d'import : colonnes lues par position, intitulés d'en-tête du fichier (dans l'ordre
 * des colonnes) et lignes de données non vides, avant toute conversion.
 */
record FichierExcelLu(Map<ColonneImportDemande, Integer> colonnes, List<String> entetes, List<LigneBrute> lignes) {

    /** Valeur d'une cellule : texte tel que saisi, et nombre lorsque la cellule est numérique. */
    record Cellule(String texte, Double nombre) {
        boolean vide() {
            return (texte == null || texte.isBlank()) && nombre == null;
        }
    }

    /** Ligne de données : numéro de la ligne dans la feuille et valeurs des colonnes reconnues. */
    record LigneBrute(int numero, Map<ColonneImportDemande, Cellule> valeurs) {
    }
}
