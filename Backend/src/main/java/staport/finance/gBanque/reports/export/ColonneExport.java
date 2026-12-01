package staport.finance.gBanque.reports.export;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.function.Function;

/**
 * Une colonne exportable d'une liste (PDF et Excel) : sa clé (celle que le frontend envoie dans le
 * paramètre {@code colonnes}), son libellé, sa largeur relative dans le PDF, sa nature et la façon
 * d'en lire la valeur sur une ligne.
 *
 * <p>Chaque module déclare le catalogue ordonné de ses colonnes ; {@link TableauExportService}
 * se charge de la mise en forme, identique pour toutes les listes.
 *
 * @param <T> type d'une ligne exportée (entité ou DTO)
 */
public record ColonneExport<T>(
        String cle,
        String libelle,
        float largeur,
        Nature nature,
        Function<T, String> texte,
        Function<T, BigDecimal> montant,
        Function<T, Teinte> teinte) {

    static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    /** Nature d'une colonne : fixe l'alignement, le format Excel et le calcul d'un total. */
    public enum Nature {
        /** Texte aligné à gauche. */
        TEXTE,
        /** Date ou court code centré. */
        CENTRE,
        /** Montant aligné à droite, cellule numérique en Excel, totalisé en bas du tableau. */
        MONTANT,
        /** Statut centré, sur fond coloré selon sa {@link Teinte}. */
        STATUT
    }

    /** Couleur de fond d'une cellule de statut. */
    public enum Teinte { SUCCES, ATTENTION, NEUTRE, DANGER }

    public static <T> ColonneExport<T> texte(String cle, String libelle, float largeur, Function<T, String> valeur) {
        return new ColonneExport<>(cle, libelle, largeur, Nature.TEXTE, valeur, null, null);
    }

    /** Texte court centré (code, devise, type…). */
    public static <T> ColonneExport<T> centre(String cle, String libelle, float largeur, Function<T, String> valeur) {
        return new ColonneExport<>(cle, libelle, largeur, Nature.CENTRE, valeur, null, null);
    }

    /** Date au format {@code jj/mm/aaaa} ; « — » si absente. */
    public static <T> ColonneExport<T> date(String cle, String libelle, float largeur, Function<T, LocalDate> valeur) {
        return new ColonneExport<>(cle, libelle, largeur, Nature.CENTRE,
                ligne -> {
                    LocalDate d = valeur.apply(ligne);
                    return d != null ? d.format(DATE_FMT) : null;
                }, null, null);
    }

    /** Montant totalisé en bas du tableau. */
    public static <T> ColonneExport<T> montant(String cle, String libelle, float largeur, Function<T, BigDecimal> valeur) {
        return new ColonneExport<>(cle, libelle, largeur, Nature.MONTANT, null, valeur, null);
    }

    public static <T> ColonneExport<T> statut(String cle, String libelle, float largeur,
                                              Function<T, String> valeur, Function<T, Teinte> teinte) {
        return new ColonneExport<>(cle, libelle, largeur, Nature.STATUT, valeur, null, teinte);
    }
}
