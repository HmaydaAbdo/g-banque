package staport.finance.gBanque.reports.export;

import java.util.List;

/**
 * Contenu d'un export de liste : titre du document, nom de la feuille Excel, libellé d'une ligne pour
 * le décompte (« chèque(s) »…), rappel des filtres actifs et lignes, dans l'ordre d'affichage.
 *
 * @param <T> type d'une ligne exportée
 */
public record TableauExport<T>(
        String titre,
        String feuille,
        String libelleLignes,
        List<String> filtres,
        List<T> lignes) {
}
