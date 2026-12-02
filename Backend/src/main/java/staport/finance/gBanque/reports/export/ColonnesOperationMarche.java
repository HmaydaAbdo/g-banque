package staport.finance.gBanque.reports.export;

import staport.finance.gBanque.reports.charte.Charte.Ton;
import staport.finance.gBanque.marches.entities.Marche;
import staport.finance.gBanque.prefinancement.enums.Status;
import staport.finance.gBanque.prefinancement.enums.Type;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;
import java.util.function.Function;

/**
 * Colonnes et rappel des filtres communs aux opérations rattachées à un marché (décomptes,
 * préfinancements, droits constatés, factoring : statut Prévu / Payé, type Déblocage /
 * Remboursement), et leur regroupement par marché, pour que leurs listes s'exportent pareil.
 */
public final class ColonnesOperationMarche {

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private ColonnesOperationMarche() {
    }

    /**
     * Lignes à exporter regroupées par marché : seules celles d'un marché actif sont gardées ; les marchés
     * se suivent par date de création (le plus ancien d'abord) et, dans un marché, les opérations par
     * date d'émission (la plus ancienne d'abord, sans date en dernier).
     */
    public static <T> TableauExport<T> parMarche(String titre, String feuille, String libelleLignes, List<String> filtres,
                                                 List<T> lignes, Function<T, Marche> marche,
                                                 Function<T, LocalDate> dateEmission, Function<T, Long> id) {
        Comparator<T> ordre = Comparator
                .comparing((T l) -> marche.apply(l).getCreatedAt(), Comparator.nullsLast(Comparator.naturalOrder()))
                .thenComparing(l -> marche.apply(l).getId())
                .thenComparing(dateEmission, Comparator.nullsLast(Comparator.naturalOrder()))
                .thenComparing(id, Comparator.nullsLast(Comparator.naturalOrder()));
        List<T> retenues = lignes.stream()
                .filter(l -> marche.apply(l) != null && marche.apply(l).isActif())
                .sorted(ordre)
                .toList();
        return new TableauExport<>(titre, feuille, libelleLignes, filtres, retenues,
                l -> "Marché " + marche.apply(l).getNumero() + " — " + marche.apply(l).getNom());
    }

    /** Colonne « Statut » : Payé (vert), Prévu (rouge). */
    public static <T> ColonneExport<T> statut(Function<T, Status> statut) {
        return ColonneExport.statut("statut", "Statut", 7f,
                l -> libelle(statut.apply(l)),
                l -> statut.apply(l) == null ? null
                        : statut.apply(l) == Status.PAYE ? Ton.VERT : Ton.ROUGE);
    }

    /** Colonne « Montant (MAD) » : vert pour un déblocage, rouge pour un remboursement. */
    public static <T> ColonneExport<T> montant(Function<T, BigDecimal> montant, Function<T, Type> type) {
        return ColonneExport.montant("montant", "Montant (MAD)", 10f, montant,
                l -> type.apply(l) == null ? Ton.NOIR : type.apply(l) == Type.DEBLOCAGE ? Ton.VERT : Ton.ROUGE);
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

    /** Ajoute « libellé : du jj/mm/aaaa au jj/mm/aaaa » au rappel des filtres si l'une des bornes est posée. */
    public static void plage(List<String> filtres, String libelle, LocalDate du, LocalDate au) {
        if (du != null || au != null) {
            filtres.add(libelle + " : " + (du != null ? "du " + du.format(DATE_FMT) : "") + (du != null && au != null ? " " : "")
                    + (au != null ? "au " + au.format(DATE_FMT) : ""));
        }
    }
}
