package staport.finance.gBanque.moyensDePaiements.export;

import staport.finance.gBanque.moyensDePaiements.synchronisation.enums.StatutMoyenPaiement;
import staport.finance.gBanque.reports.export.ColonneExport;
import staport.finance.gBanque.reports.export.ColonneExport.Teinte;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.function.Function;

/**
 * Colonnes d'export communes aux listes de moyens de paiement (chèques, LCN, virements, mises à
 * disposition, recap) et rappel des filtres de date, pour que toutes les listes s'exportent pareil.
 */
public final class ColonnesMoyenPaiement {

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private ColonnesMoyenPaiement() {
    }

    /** Colonne « Statut » : Réglé (vert), En cours (orange), Annulé (gris). */
    public static <T> ColonneExport<T> statut(Function<T, StatutMoyenPaiement> statut) {
        return ColonneExport.statut("statut", "Statut", 8f,
                l -> libelle(statut.apply(l)), l -> teinte(statut.apply(l)));
    }

    public static String libelle(StatutMoyenPaiement statut) {
        if (statut == null) return null;
        return switch (statut) {
            case ENCOURS -> "En cours";
            case REGLE -> "Réglé";
            case ANNULE -> "Annulé";
        };
    }

    private static Teinte teinte(StatutMoyenPaiement statut) {
        if (statut == null) return null;
        return switch (statut) {
            case ENCOURS -> Teinte.ATTENTION;
            case REGLE -> Teinte.SUCCES;
            case ANNULE -> Teinte.NEUTRE;
        };
    }

    /** Ajoute « libellé : jj/mm/aaaa → jj/mm/aaaa » au rappel des filtres si l'une des bornes est posée. */
    public static void plage(List<String> filtres, String libelle, LocalDate du, LocalDate au) {
        if (du != null || au != null) {
            filtres.add(libelle + " : " + (du != null ? du.format(DATE_FMT) : "…") + " → " + (au != null ? au.format(DATE_FMT) : "…"));
        }
    }

    /** Ajoute « libellé : valeur » au rappel des filtres si la valeur est renseignée. */
    public static void texte(List<String> filtres, String libelle, Object valeur) {
        if (valeur != null && !(valeur instanceof String s && s.isBlank())) {
            filtres.add(libelle + " : " + valeur);
        }
    }
}
