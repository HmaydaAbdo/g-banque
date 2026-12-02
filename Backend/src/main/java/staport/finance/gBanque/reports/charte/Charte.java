package staport.finance.gBanque.reports.charte;

import com.lowagie.text.Document;
import com.lowagie.text.DocumentException;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.FontFactory;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.Rectangle;
import com.lowagie.text.pdf.PdfContentByte;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPCellEvent;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;

import java.awt.Color;
import java.math.BigDecimal;

/**
 * Charte graphique commune à tous les documents PDF de G-Banque : fond blanc, texte noir, filets noirs et
 * gris, aucun aplat de couleur. Le vert et le rouge ne servent qu'au texte d'un montant porteur d'un sens
 * (crédit / débit, reste positif / négatif) ou d'un statut (réglé / en attente) — voir {@link Ton}.
 *
 * <p>Les styles Excel équivalents sont dans {@link CharteExcel}.
 */
public final class Charte {

    /** Couleur du texte d'une valeur : noire par défaut, verte ou rouge quand elle porte un sens. */
    public enum Ton {
        NOIR, VERT, ROUGE;

        /** Vert si positif, rouge si négatif, noir si nul ou absent. */
        public static Ton duSigne(BigDecimal montant) {
            if (montant == null || montant.signum() == 0) return NOIR;
            return montant.signum() > 0 ? VERT : ROUGE;
        }
    }

    public static final Color NOIR = Color.BLACK;
    public static final Color GRIS_TEXTE = Color.decode("#4b5563");
    public static final Color GRIS_FILET = Color.decode("#d1d5db");
    public static final Color VERT = Color.decode("#15803d");
    public static final Color ROUGE = Color.decode("#b91c1c");

    /** Absence de valeur. */
    public static final String ABSENT = "—";

    private static final float FILET_FIN = 0.4f;
    private static final float FILET = 0.8f;

    private Charte() {
    }

    /**
     * Texte imprimable avec les polices standard du PDF (jeu WinAnsi) : les rares caractères absents de ce
     * jeu, qui disparaîtraient à l'impression, sont remplacés par un équivalent (« → » devient « à »,
     * le signe moins « − » devient « - »).
     */
    public static String lisible(String texte) {
        if (texte == null) return null;
        return texte.replace(" → ", " à ").replace("→", "à").replace('−', '-').replace(' ', ' ').replace('·', '•');
    }

    public static Color couleur(Ton ton) {
        if (ton == null) return NOIR;
        return switch (ton) {
            case VERT -> VERT;
            case ROUGE -> ROUGE;
            case NOIR -> NOIR;
        };
    }

    public static Font police(float taille) {
        return FontFactory.getFont(FontFactory.HELVETICA, taille, NOIR);
    }

    public static Font gras(float taille) {
        return FontFactory.getFont(FontFactory.HELVETICA_BOLD, taille, NOIR);
    }

    public static Font police(float taille, boolean gras, Ton ton) {
        return FontFactory.getFont(gras ? FontFactory.HELVETICA_BOLD : FontFactory.HELVETICA, taille, couleur(ton));
    }

    public static Font discrete(float taille) {
        return FontFactory.getFont(FontFactory.HELVETICA, taille, GRIS_TEXTE);
    }

    // ── Titres ───────────────────────────────────────────────────────────────

    /** Titre d'un document, centré. */
    public static Paragraph titre(String texte) {
        Paragraph p = new Paragraph(lisible(texte), gras(13));
        p.setAlignment(Element.ALIGN_CENTER);
        return p;
    }

    /** Ligne d'information sous le titre (date d'export, nombre de lignes, filtres), centrée, en gris. */
    public static Paragraph sousTitre(String texte) {
        Paragraph p = new Paragraph(lisible(texte), discrete(8));
        p.setAlignment(Element.ALIGN_CENTER);
        p.setSpacingAfter(8f);
        return p;
    }

    /** Intertitre d'une section, aligné à gauche. */
    public static Paragraph section(String texte) {
        Paragraph p = new Paragraph(lisible(texte), gras(11));
        p.setSpacingBefore(10f);
        p.setSpacingAfter(4f);
        return p;
    }

    // ── Cellules de tableau ──────────────────────────────────────────────────

    /** Tableau pleine largeur. */
    public static PdfPTable tableau(float[] largeurs) {
        PdfPTable table = new PdfPTable(largeurs);
        table.setWidthPercentage(100f);
        table.setSpacingBefore(4f);
        return table;
    }

    /** En-tête de colonne : gras noir, souligné d'un filet noir. */
    public static PdfPCell entete(String texte, float taille, int alignement) {
        PdfPCell c = cellule(new Phrase(lisible(texte), gras(taille)), alignement);
        c.setBorder(Rectangle.BOTTOM);
        c.setBorderColorBottom(NOIR);
        c.setBorderWidthBottom(FILET);
        c.setPaddingBottom(5f);
        return c;
    }

    /** Cellule de données, séparée de la suivante par un filet gris fin. */
    public static PdfPCell donnee(String texte, Font police, int alignement) {
        return cellule(new Phrase(texte == null || texte.isBlank() ? ABSENT : lisible(texte), police), alignement);
    }

    /** Bandeau d'un groupe de lignes, sur toute la largeur : gras noir, filet noir dessous. */
    public static PdfPCell bandeau(String texte, float taille, int colspan) {
        PdfPCell c = cellule(new Phrase(lisible(texte), gras(taille + 1)), Element.ALIGN_LEFT);
        c.setColspan(colspan);
        c.setPaddingTop(9f);
        c.setBorder(Rectangle.BOTTOM);
        c.setBorderColorBottom(NOIR);
        c.setBorderWidthBottom(FILET_FIN);
        return c;
    }

    /** Cellule d'une ligne de sous-total : gras, filet noir fin au-dessus. */
    public static PdfPCell sousTotal(String texte, Font police, int alignement, int colspan) {
        PdfPCell c = cellule(new Phrase(lisible(texte), police), alignement);
        c.setColspan(colspan);
        c.setBorder(Rectangle.TOP);
        c.setBorderWidthBottom(0f);
        c.setBorderColorTop(NOIR);
        c.setBorderWidthTop(FILET_FIN);
        return c;
    }

    /** Cellule d'une ligne de total général : gras, sous un double filet noir. */
    public static PdfPCell total(String texte, Font police, int alignement, int colspan) {
        PdfPCell c = cellule(new Phrase(lisible(texte), police), alignement);
        c.setColspan(colspan);
        c.setBorder(Rectangle.NO_BORDER);
        c.setBorderWidthBottom(0f);
        c.setPaddingTop(7f);
        c.setCellEvent(DOUBLE_FILET);
        return c;
    }

    /**
     * Ajoute un tableau terminé par une ligne de total sans que ce total soit jamais imprimé seul en haut
     * d'une page : les {@code lignesFin} dernières lignes (la dernière ligne de données et le total) sont
     * imprimées ensemble, à la suite du tableau si elles tiennent, sinon en haut de la page suivante sous
     * les en-têtes répétés.
     */
    public static void ajouterAvecTotal(Document doc, PdfWriter writer, PdfPTable table, int lignesFin) throws DocumentException {
        int entetes = table.getHeaderRows();
        int total = table.getRows().size();
        if (total - entetes <= lignesFin) {
            doc.add(table);
            return;
        }
        int debutFin = total - lignesFin;
        // Calcule les largeurs absolues des colonnes : les copies reprennent leurs proportions.
        table.setTotalWidth(doc.right() - doc.left());
        PdfPTable corps = copie(table, 0, debutFin, entetes);
        corps.setSpacingBefore(table.spacingBefore());
        doc.add(corps);

        PdfPTable finSeule = copie(table, debutFin, total, 0);
        finSeule.setTotalWidth(doc.right() - doc.left());
        finSeule.setLockedWidth(true);
        float disponible = writer.getVerticalPosition(true) - doc.bottom();
        // Le corps a pu remplir exactement sa page : on est alors déjà en haut d'une nouvelle page, où la fin
        // doit être précédée des en-têtes. Sinon, la fin suit le corps si elle tient (marge de sécurité pour
        // les filets et arrondis de mise en page), ou passe en haut de la page suivante avec les en-têtes.
        boolean enHautDePage = writer.getVerticalPosition(true) >= doc.top() - 1f;
        if (!enHautDePage && finSeule.getTotalHeight() + 12f <= disponible) {
            doc.add(finSeule);
        } else {
            if (!enHautDePage) {
                doc.newPage();
            }
            PdfPTable finAvecEntetes = copie(table, 0, entetes, entetes);
            for (int i = debutFin; i < total; i++) {
                copierLigne(table, i, finAvecEntetes);
            }
            doc.add(finAvecEntetes);
        }
    }

    /** Nouveau tableau, de mêmes largeurs, contenant les lignes [debut, fin[ de {@code source}. */
    private static PdfPTable copie(PdfPTable source, int debut, int fin, int entetes) {
        PdfPTable t = new PdfPTable(source.getAbsoluteWidths().length);
        try {
            t.setWidths(source.getAbsoluteWidths());
        } catch (DocumentException e) {
            throw new IllegalStateException(e);
        }
        t.setWidthPercentage(source.getWidthPercentage());
        t.setHeaderRows(entetes);
        t.setSplitLate(source.isSplitLate());
        for (int i = debut; i < fin; i++) {
            copierLigne(source, i, t);
        }
        return t;
    }

    private static void copierLigne(PdfPTable source, int ligne, PdfPTable cible) {
        for (PdfPCell cellule : source.getRow(ligne).getCells()) {
            if (cellule != null) {
                cible.addCell(new PdfPCell(cellule));
            }
        }
    }

    /** Met une cellule existante au style d'en-tête : sans fond, filet noir dessous. */
    public static PdfPCell styleEntete(PdfPCell c) {
        c.setBackgroundColor(null);
        c.setBorder(Rectangle.BOTTOM);
        c.setBorderColorBottom(NOIR);
        c.setBorderWidthBottom(FILET);
        return c;
    }

    /** Met une cellule existante au style de donnée : sans fond, filet gris fin dessous. */
    public static PdfPCell styleDonnee(PdfPCell c) {
        c.setBackgroundColor(null);
        c.setBorder(Rectangle.BOTTOM);
        c.setBorderColorBottom(GRIS_FILET);
        c.setBorderWidthBottom(FILET_FIN);
        return c;
    }

    /** Met une cellule existante au style de sous-total : sans fond, filet noir fin au-dessus. */
    public static PdfPCell styleSousTotal(PdfPCell c) {
        c.setBackgroundColor(null);
        c.setBorder(Rectangle.TOP);
        c.setBorderWidthBottom(0f);
        c.setBorderColorTop(NOIR);
        c.setBorderWidthTop(FILET_FIN);
        return c;
    }

    /** Ligne libellé / valeur d'une fiche (deux colonnes), séparée par un filet gris fin. */
    public static void ligneFiche(PdfPTable table, String libelle, String valeur, float taille) {
        table.addCell(donnee(libelle, discrete(taille), Element.ALIGN_LEFT));
        table.addCell(donnee(valeur, police(taille), Element.ALIGN_LEFT));
    }

    private static PdfPCell cellule(Phrase phrase, int alignement) {
        PdfPCell c = new PdfPCell(phrase);
        c.setHorizontalAlignment(alignement);
        c.setVerticalAlignment(Element.ALIGN_MIDDLE);
        c.setPadding(4f);
        c.setBorder(Rectangle.BOTTOM);
        c.setBorderColorBottom(GRIS_FILET);
        c.setBorderWidthBottom(FILET_FIN);
        return c;
    }

    /** Double filet noir tracé en haut de la cellule. */
    private static final PdfPCellEvent DOUBLE_FILET = (cell, position, canvases) -> {
        PdfContentByte cb = canvases[PdfPTable.LINECANVAS];
        cb.saveState();
        cb.setColorStroke(NOIR);
        cb.setLineWidth(0.6f);
        float haut = position.getTop();
        cb.moveTo(position.getLeft(), haut);
        cb.lineTo(position.getRight(), haut);
        cb.moveTo(position.getLeft(), haut - 2f);
        cb.lineTo(position.getRight(), haut - 2f);
        cb.stroke();
        cb.restoreState();
    };
}
