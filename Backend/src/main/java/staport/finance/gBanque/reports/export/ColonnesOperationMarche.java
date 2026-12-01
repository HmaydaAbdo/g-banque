package staport.finance.gBanque.reports.export;

import staport.finance.gBanque.prefinancement.enums.Status;
import staport.finance.gBanque.prefinancement.enums.Type;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.function.Function;

/**
 * Colonnes et rappel des filtres communs aux opérations rattachées à un marché (décomptes,
 * préfinancements, droits constatés, factoring : statut Prévu / Payé, type Déblocage /
 * Remboursement), pour que leurs listes s'exportent pareil.
 */
public final class ColonnesOperationMarche {

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private ColonnesOperationMarche() {
    }

    /** Colonne « Statut » : Payé (vert), Prévu (orange). */
    public static <T> ColonneExport<T> statut(Function<T, Status> statut) {
        return ColonneExport.statut("statut", "Statut", 7f,
                l -> libelle(statut.apply(l)),
                l -> statut.apply(l) == null ? null
                        : statut.apply(l) == Status.PAYE ? ColonneExport.Teinte.SUCCES : ColonneExport.Teinte.ATTENTION);
    }

    /** Colonne « Type » : Déblocage ou Remboursement. */
    public static <T> ColonneExport<T> type(Function<T, Type> type) {
        return ColonneExport.centre("type", "Type", 8f, l -> libelle(type.apply(l)));
    }

    public static String libelle(Type type) {
        if (type == null) return null;
        return type == Type.DEBLOCAGE ? "Déblocage" : "Remboursement";
    }

    public static String libelle(Status statut) {
        if (statut == null) return null;
        return statut == Status.PAYE ? "Payé" : "Prévu";
    }

    /** Ajoute « libellé : jj/mm/aaaa → jj/mm/aaaa » au rappel des filtres si l'une des bornes est posée. */
    public static void plage(List<String> filtres, String libelle, LocalDate du, LocalDate au) {
        if (du != null || au != null) {
            filtres.add(libelle + " : " + (du != null ? du.format(DATE_FMT) : "…") + " → " + (au != null ? au.format(DATE_FMT) : "…"));
        }
    }
}
