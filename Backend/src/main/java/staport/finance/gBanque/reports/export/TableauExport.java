package staport.finance.gBanque.reports.export;

import java.util.List;
import java.util.function.Function;

/**
 * Contenu d'un export de liste : titre du document, nom de la feuille Excel, libellé d'une ligne pour
 * le décompte (« chèque(s) »…), rappel des filtres actifs et lignes, dans l'ordre d'affichage.
 *
 * <p>{@code groupe}, facultatif, regroupe les lignes : il donne le libellé du groupe d'une ligne, imprimé
 * dans un bandeau avant le groupe, et le groupe se termine par un sous-total de ses montants. Les lignes
 * d'un même groupe doivent se suivre ; {@code null} ⇒ tableau à plat.
 *
 * @param <T> type d'une ligne exportée
 */
public record TableauExport<T>(
        String titre,
        String feuille,
        String libelleLignes,
        List<String> filtres,
        List<T> lignes,
        Function<T, String> groupe) {

    /** Export à plat, sans regroupement. */
    public TableauExport(String titre, String feuille, String libelleLignes, List<String> filtres, List<T> lignes) {
        this(titre, feuille, libelleLignes, filtres, lignes, null);
    }
}
