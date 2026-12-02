package staport.finance.gBanque.reports.export;

import staport.finance.gBanque.reports.charte.Charte.Ton;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.function.Function;

/**
 * Une colonne exportable d'une liste (PDF et Excel) : sa clé (celle que le frontend envoie dans le
 * paramètre {@code colonnes}), son libellé, sa largeur relative dans le PDF, sa nature et la façon
 * d'en lire la valeur sur une ligne.
 *
 * <p>{@code totalise} : la colonne (de montants) est additionnée dans la ligne de totaux.
 *
 * <p>Chaque module déclare le catalogue ordonné de ses colonnes ; {@link TableauExportService}
 * se charge de la mise en forme, identique pour toutes les listes (charte commune).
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
        Function<T, LocalDate> date,
        Function<T, Ton> ton,
        boolean totalise) {

    static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    /** Nature d'une colonne : fixe l'alignement, le format Excel et le calcul d'un total. */
    public enum Nature {
        /** Texte aligné à gauche. */
        TEXTE,
        /** Court code centré. */
        CENTRE,
        /** Date centrée ({@code jj/mm/aaaa}), vraie date en Excel. */
        DATE,
        /** Montant aligné à droite, cellule numérique en Excel, totalisé en bas du tableau. */
        MONTANT,
        /** Statut centré, en vert ou rouge selon son {@link Ton}. */
        STATUT
    }

    public static <T> ColonneExport<T> texte(String cle, String libelle, float largeur, Function<T, String> valeur) {
        return new ColonneExport<>(cle, libelle, largeur, Nature.TEXTE, valeur, null, null, null, false);
    }

    /** Texte court centré (code, devise, type…). */
    public static <T> ColonneExport<T> centre(String cle, String libelle, float largeur, Function<T, String> valeur) {
        return new ColonneExport<>(cle, libelle, largeur, Nature.CENTRE, valeur, null, null, null, false);
    }

    /** Date au format {@code jj/mm/aaaa} ; « — » si absente. */
    public static <T> ColonneExport<T> date(String cle, String libelle, float largeur, Function<T, LocalDate> valeur) {
        return new ColonneExport<>(cle, libelle, largeur, Nature.DATE,
                ligne -> {
                    LocalDate d = valeur.apply(ligne);
                    return d != null ? d.format(DATE_FMT) : null;
                }, null, valeur, null, false);
    }

    /** Montant sans sens particulier (montant d'un marché, plafond…) : en noir, totalisé en bas du tableau. */
    public static <T> ColonneExport<T> montant(String cle, String libelle, float largeur, Function<T, BigDecimal> valeur) {
        return new ColonneExport<>(cle, libelle, largeur, Nature.MONTANT, null, valeur, null, null, true);
    }

    /**
     * Montant porteur d'un sens : vert (crédit, déblocage, reste positif) ou rouge (débit, remboursement,
     * reste négatif) selon {@code ton} ; totalisé en bas du tableau, le total restant noir.
     */
    public static <T> ColonneExport<T> montant(String cle, String libelle, float largeur, Function<T, BigDecimal> valeur,
                                               Function<T, Ton> ton) {
        return new ColonneExport<>(cle, libelle, largeur, Nature.MONTANT, null, valeur, null, ton, true);
    }

    /**
     * Montant affiché mais non additionné en bas du tableau, quand la somme n'a pas de sens (plafond d'un
     * organisme répété sur chacun de ses contrats…).
     */
    public static <T> ColonneExport<T> montantSansTotal(String cle, String libelle, float largeur, Function<T, BigDecimal> valeur) {
        return new ColonneExport<>(cle, libelle, largeur, Nature.MONTANT, null, valeur, null, null, false);
    }

    /** Statut centré : vert (réglé, payé, actif), rouge (en attente, prévu, archivé), noir sinon. */
    public static <T> ColonneExport<T> statut(String cle, String libelle, float largeur,
                                              Function<T, String> valeur, Function<T, Ton> ton) {
        return new ColonneExport<>(cle, libelle, largeur, Nature.STATUT, valeur, null, null, ton, false);
    }

    /** Couleur de la valeur de cette colonne sur une ligne ({@link Ton#NOIR} si la colonne n'en porte pas). */
    public Ton tonDe(T ligne) {
        if (ton == null) return Ton.NOIR;
        Ton t = ton.apply(ligne);
        return t != null ? t : Ton.NOIR;
    }
}
