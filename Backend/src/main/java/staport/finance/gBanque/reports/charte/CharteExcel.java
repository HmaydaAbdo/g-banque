package staport.finance.gBanque.reports.charte;

import org.apache.poi.ss.usermodel.BorderStyle;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.HorizontalAlignment;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.VerticalAlignment;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.util.CellRangeAddress;
import staport.finance.gBanque.reports.charte.Charte.Ton;
import staport.finance.gBanque.reports.utils.MontantFormatter;

import java.util.EnumMap;
import java.util.Map;

/**
 * Styles Excel de la charte commune ({@link Charte}) pour un classeur : texte noir sans aplat, en-tête gras
 * souligné, total gras sous un double filet, vert / rouge réservés au texte des montants et statuts.
 *
 * <p>Un style POI appartient à son classeur : créer une instance par classeur. {@link #finaliser} fige la
 * ligne d'en-tête, pose les filtres et borne la largeur des colonnes.
 */
public final class CharteExcel {

    /** Largeur minimale et maximale d'une colonne, en caractères. */
    private static final int LARGEUR_MIN = 8;
    private static final int LARGEUR_MAX = 45;

    public final CellStyle titre;
    public final CellStyle sousTitre;
    public final CellStyle entete;
    public final CellStyle enteteDroite;
    public final CellStyle texte;
    public final CellStyle centre;
    public final CellStyle date;
    public final CellStyle droite;
    public final CellStyle bandeau;
    public final CellStyle sousTotalLibelle;
    public final CellStyle totalLibelle;

    private final Map<Ton, CellStyle> montants = new EnumMap<>(Ton.class);
    private final Map<Ton, CellStyle> statuts = new EnumMap<>(Ton.class);
    private final CellStyle sousTotalMontant;
    private final CellStyle totalMontant;

    public CharteExcel(Workbook wb) {
        short formatMontant = wb.createDataFormat().getFormat(MontantFormatter.EXCEL_FORMAT);
        short formatDate = wb.createDataFormat().getFormat("dd/mm/yyyy");

        Font normale = police(wb, false, IndexedColors.BLACK, (short) 10);
        Font grasse = police(wb, true, IndexedColors.BLACK, (short) 10);

        titre = style(wb, police(wb, true, IndexedColors.BLACK, (short) 14), HorizontalAlignment.LEFT);
        sousTitre = style(wb, police(wb, false, IndexedColors.GREY_50_PERCENT, (short) 9), HorizontalAlignment.LEFT);

        entete = style(wb, grasse, HorizontalAlignment.LEFT);
        souligner(entete, BorderStyle.MEDIUM);
        entete.setWrapText(true);
        enteteDroite = style(wb, grasse, HorizontalAlignment.RIGHT);
        souligner(enteteDroite, BorderStyle.MEDIUM);
        enteteDroite.setWrapText(true);

        texte = style(wb, normale, HorizontalAlignment.LEFT);
        texte.setWrapText(true);
        centre = style(wb, normale, HorizontalAlignment.CENTER);
        date = style(wb, normale, HorizontalAlignment.CENTER);
        date.setDataFormat(formatDate);
        droite = style(wb, normale, HorizontalAlignment.RIGHT);

        for (Ton ton : Ton.values()) {
            CellStyle m = style(wb, police(wb, false, indexe(ton), (short) 10), HorizontalAlignment.RIGHT);
            m.setDataFormat(formatMontant);
            montants.put(ton, m);
            statuts.put(ton, style(wb, police(wb, ton != Ton.NOIR, indexe(ton), (short) 10), HorizontalAlignment.CENTER));
        }

        bandeau = style(wb, police(wb, true, IndexedColors.BLACK, (short) 11), HorizontalAlignment.LEFT);
        souligner(bandeau, BorderStyle.THIN);

        sousTotalLibelle = style(wb, grasse, HorizontalAlignment.RIGHT);
        sousTotalLibelle.setBorderTop(BorderStyle.THIN);
        sousTotalMontant = style(wb, grasse, HorizontalAlignment.RIGHT);
        sousTotalMontant.setBorderTop(BorderStyle.THIN);
        sousTotalMontant.setDataFormat(formatMontant);

        totalLibelle = style(wb, grasse, HorizontalAlignment.RIGHT);
        totalLibelle.setBorderTop(BorderStyle.DOUBLE);
        totalMontant = style(wb, grasse, HorizontalAlignment.RIGHT);
        totalMontant.setBorderTop(BorderStyle.DOUBLE);
        totalMontant.setDataFormat(formatMontant);
    }

    /** Montant (format numérique Excel) dans la couleur de son sens. */
    public CellStyle montant(Ton ton) {
        return montants.get(ton == null ? Ton.NOIR : ton);
    }

    /** Statut centré : vert ou rouge en gras, noir sinon. */
    public CellStyle statut(Ton ton) {
        return statuts.get(ton == null ? Ton.NOIR : ton);
    }

    public CellStyle sousTotal(boolean montant) {
        return montant ? sousTotalMontant : sousTotalLibelle;
    }

    public CellStyle total(boolean montant) {
        return montant ? totalMontant : totalLibelle;
    }

    /**
     * Mise en page finale d'un tableau : ligne d'en-tête figée, filtres de l'en-tête à la dernière ligne de
     * données, largeur de chaque colonne ajustée au contenu puis bornée (le texte long passe à la ligne).
     *
     * @param ligneEntete     index de la ligne d'en-tête
     * @param derniereDonnee  index de la dernière ligne de données (avant les totaux)
     * @param nbColonnes      nombre de colonnes du tableau
     */
    public static void finaliser(Sheet sheet, int ligneEntete, int derniereDonnee, int nbColonnes) {
        sheet.createFreezePane(0, ligneEntete + 1);
        if (derniereDonnee > ligneEntete && nbColonnes > 0) {
            sheet.setAutoFilter(new CellRangeAddress(ligneEntete, derniereDonnee, 0, nbColonnes - 1));
        }
        for (int i = 0; i < nbColonnes; i++) {
            sheet.autoSizeColumn(i);
            int largeur = sheet.getColumnWidth(i) / 256 + 2; // marge pour la flèche du filtre
            sheet.setColumnWidth(i, Math.max(LARGEUR_MIN, Math.min(LARGEUR_MAX, largeur)) * 256);
        }
        sheet.getPrintSetup().setLandscape(true);
        sheet.setFitToPage(true);
        sheet.getPrintSetup().setFitWidth((short) 1);
        sheet.getPrintSetup().setFitHeight((short) 0);
        sheet.setRepeatingRows(new CellRangeAddress(ligneEntete, ligneEntete, -1, -1));
    }

    private static IndexedColors indexe(Ton ton) {
        return switch (ton) {
            case VERT -> IndexedColors.GREEN;
            case ROUGE -> IndexedColors.RED;
            case NOIR -> IndexedColors.BLACK;
        };
    }

    private static Font police(Workbook wb, boolean gras, IndexedColors couleur, short taille) {
        Font f = wb.createFont();
        f.setFontName("Calibri");
        f.setBold(gras);
        f.setColor(couleur.getIndex());
        f.setFontHeightInPoints(taille);
        return f;
    }

    private static CellStyle style(Workbook wb, Font font, HorizontalAlignment alignement) {
        CellStyle s = wb.createCellStyle();
        s.setFont(font);
        s.setAlignment(alignement);
        s.setVerticalAlignment(VerticalAlignment.TOP);
        return s;
    }

    private static void souligner(CellStyle s, BorderStyle bordure) {
        s.setBorderBottom(bordure);
        s.setBottomBorderColor(IndexedColors.BLACK.getIndex());
    }
}
