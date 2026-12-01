package staport.finance.gBanque.reports.export;

import com.lowagie.text.Chunk;
import com.lowagie.text.DocumentException;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.FontFactory;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.HorizontalAlignment;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.ss.util.WorkbookUtil;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import staport.finance.gBanque.reports.service.StaportExcelReportService;
import staport.finance.gBanque.reports.service.StaportPdfReportService;
import staport.finance.gBanque.reports.utils.MontantFormatter;

import java.awt.Color;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Export PDF et Excel d'une liste avec choix des colonnes : une seule mise en forme pour toutes les
 * listes qui l'utilisent (titre, rappel des filtres, tableau, ligne de totaux des montants).
 *
 * <p>Le module fournit les lignes déjà filtrées et triées et le catalogue de ses colonnes ;
 * {@link #selectionner} ne retient que les colonnes demandées par l'utilisateur. Un export regroupé
 * ({@link TableauExport#groupe()}) imprime chaque groupe sous un bandeau et le clôt par un sous-total.
 */
@Service
public class TableauExportService {

    public static final MediaType EXCEL = MediaType.parseMediaType(
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");

    private static final String ABSENT = "—";
    private static final Color BLEU = Color.decode("#2563eb");
    private static final Color BLEU_CLAIR = Color.decode("#dbeafe");
    private static final Color BLEU_FONCE = Color.decode("#1e3a8a");
    private static final Color SOUS_TOTAL = Color.decode("#93c5fd");
    private static final Color LIGNE_ALTERNEE = Color.decode("#f8fafc");
    private static final Color BORDURE = Color.decode("#e5e7eb");
    private static final Map<ColonneExport.Teinte, Color> COULEURS_PDF = new EnumMap<>(Map.of(
            ColonneExport.Teinte.SUCCES, Color.decode("#16a34a"),
            ColonneExport.Teinte.ATTENTION, Color.decode("#ea580c"),
            ColonneExport.Teinte.NEUTRE, Color.GRAY,
            ColonneExport.Teinte.DANGER, Color.decode("#dc2626")));
    private static final Map<ColonneExport.Teinte, IndexedColors> COULEURS_EXCEL = new EnumMap<>(Map.of(
            ColonneExport.Teinte.SUCCES, IndexedColors.GREEN,
            ColonneExport.Teinte.ATTENTION, IndexedColors.ORANGE,
            ColonneExport.Teinte.NEUTRE, IndexedColors.GREY_50_PERCENT,
            ColonneExport.Teinte.DANGER, IndexedColors.RED));

    private final StaportPdfReportService pdfReportService;
    private final StaportExcelReportService excelReportService;

    public TableauExportService(StaportPdfReportService pdfReportService, StaportExcelReportService excelReportService) {
        this.pdfReportService = pdfReportService;
        this.excelReportService = excelReportService;
    }

    /**
     * Colonnes à exporter : celles du catalogue dont la clé est demandée, dans l'ordre du catalogue.
     * Une clé inconnue est ignorée ; aucune demande, ou aucune clé reconnue ⇒ toutes les colonnes.
     */
    public static <T> List<ColonneExport<T>> selectionner(List<ColonneExport<T>> catalogue, List<String> demandees) {
        if (demandees == null || demandees.isEmpty()) {
            return catalogue;
        }
        List<ColonneExport<T>> retenues = catalogue.stream().filter(c -> demandees.contains(c.cle())).toList();
        return retenues.isEmpty() ? catalogue : retenues;
    }

    public <T> byte[] exporter(FormatExport format, TableauExport<T> export, List<ColonneExport<T>> colonnes) {
        return format == FormatExport.EXCEL ? excel(export, colonnes) : pdf(export, colonnes);
    }

    /** Réponse HTTP du fichier exporté dans le format demandé ({@code prefixe_aaaa-mm-jj.pdf|xlsx}). */
    public static ResponseEntity<byte[]> reponse(FormatExport format, byte[] contenu, String prefixe) {
        return format == FormatExport.EXCEL ? reponseExcel(contenu, prefixe) : reponsePdf(contenu, prefixe);
    }

    public <T> byte[] pdf(TableauExport<T> export, List<ColonneExport<T>> colonnes) {
        Map<ColonneExport<T>, BigDecimal> totaux = totaux(export.lignes(), colonnes);
        float taille = colonnes.size() > 8 ? 7f : 8f;
        try {
            return pdfReportService.generateReport(export.titre(), PageSize.A4.rotate(), (doc, writer) -> {
                Font titreFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 12, Color.BLACK);
                Font sousTitreFont = FontFactory.getFont(FontFactory.HELVETICA, 8, Color.decode("#374151"));
                Font enteteFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, taille, Color.WHITE);
                Font celluleFont = FontFactory.getFont(FontFactory.HELVETICA, taille, Color.BLACK);
                Font statutFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, taille, Color.WHITE);
                Font totalFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 9, BLEU_FONCE);
                Font bandeauFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, taille + 1, BLEU_FONCE);
                Font sousTotalFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, taille, BLEU_FONCE);
                try {
                    doc.add(Chunk.NEWLINE);
                    doc.add(Chunk.NEWLINE);
                    Paragraph titre = new Paragraph(export.titre(), titreFont);
                    titre.setAlignment(Element.ALIGN_CENTER);
                    doc.add(titre);
                    Paragraph sousTitre = new Paragraph(ligneInfo(export), sousTitreFont);
                    sousTitre.setAlignment(Element.ALIGN_CENTER);
                    sousTitre.setSpacingAfter(8f);
                    doc.add(sousTitre);

                    float[] largeurs = new float[colonnes.size()];
                    for (int i = 0; i < colonnes.size(); i++) {
                        largeurs[i] = colonnes.get(i).largeur();
                    }
                    PdfPTable table = new PdfPTable(largeurs);
                    table.setWidthPercentage(100f);
                    table.setSpacingBefore(8f);
                    table.setHeaderRows(1);

                    for (ColonneExport<T> colonne : colonnes) {
                        PdfPCell c = new PdfPCell(new Phrase(colonne.libelle(), enteteFont));
                        c.setBackgroundColor(BLEU);
                        c.setPadding(5f);
                        c.setHorizontalAlignment(Element.ALIGN_CENTER);
                        c.setBorderColor(Color.WHITE);
                        c.setBorderWidth(0.5f);
                        table.addCell(c);
                    }

                    for (Groupe<T> groupe : groupes(export)) {
                        if (groupe.libelle() != null) {
                            PdfPCell bandeau = new PdfPCell(new Phrase(groupe.libelle(), bandeauFont));
                            bandeau.setColspan(colonnes.size());
                            bandeau.setBackgroundColor(BLEU_CLAIR);
                            bandeau.setPadding(5f);
                            bandeau.setBorderColor(BLEU);
                            table.addCell(bandeau);
                        }
                        for (int i = 0; i < groupe.lignes().size(); i++) {
                            T ligne = groupe.lignes().get(i);
                            Color fond = i % 2 == 0 ? Color.WHITE : LIGNE_ALTERNEE;
                            for (ColonneExport<T> colonne : colonnes) {
                                ColonneExport.Teinte teinte = colonne.nature() == ColonneExport.Nature.STATUT
                                        ? colonne.teinte().apply(ligne) : null;
                                PdfPCell c = new PdfPCell(new Phrase(texte(colonne, ligne), teinte != null ? statutFont : celluleFont));
                                c.setBackgroundColor(teinte != null ? COULEURS_PDF.get(teinte) : fond);
                                c.setPadding(4f);
                                c.setHorizontalAlignment(alignementPdf(colonne.nature()));
                                c.setBorderColor(BORDURE);
                                c.setBorderWidth(0.5f);
                                table.addCell(c);
                            }
                        }
                        if (groupe.libelle() != null && !totaux.isEmpty()) {
                            ajouterTotauxPdf(table, colonnes, totaux(groupe.lignes(), colonnes),
                                    libelleSousTotal(export, groupe), sousTotalFont, SOUS_TOTAL, Color.WHITE);
                        }
                    }

                    if (!totaux.isEmpty()) {
                        ajouterTotauxPdf(table, colonnes, totaux, libelleTotal(export), totalFont, BLEU, BLEU_CLAIR);
                    }
                    doc.add(table);
                } catch (DocumentException e) {
                    throw new IllegalStateException("Erreur lors de la génération du contenu du PDF « " + export.titre() + " ».", e);
                }
            });
        } catch (DocumentException e) {
            throw new IllegalStateException("Erreur lors de la génération du PDF « " + export.titre() + " ».", e);
        }
    }

    public <T> byte[] excel(TableauExport<T> export, List<ColonneExport<T>> colonnes) {
        Map<ColonneExport<T>, BigDecimal> totaux = totaux(export.lignes(), colonnes);
        return excelReportService.generateReport(WorkbookUtil.createSafeSheetName(export.feuille()), (workbook, sheet) -> {
            Styles styles = new Styles(workbook);
            int derniere = colonnes.size() - 1;
            int r = 0;

            r = ligneFusionnee(sheet, r, derniere, export.titre(), styles.titre);
            r = ligneFusionnee(sheet, r, derniere, ligneInfo(export), styles.sousTitre);
            r++; // ligne vide de séparation

            Row entete = sheet.createRow(r++);
            for (int i = 0; i < colonnes.size(); i++) {
                Cell c = entete.createCell(i);
                c.setCellValue(colonnes.get(i).libelle());
                c.setCellStyle(styles.entete);
            }

            for (Groupe<T> groupe : groupes(export)) {
                if (groupe.libelle() != null) {
                    r = ligneFusionnee(sheet, r, derniere, groupe.libelle(), styles.bandeau);
                }
                for (T ligne : groupe.lignes()) {
                    Row row = sheet.createRow(r++);
                    for (int i = 0; i < colonnes.size(); i++) {
                        ColonneExport<T> colonne = colonnes.get(i);
                        Cell c = row.createCell(i);
                        if (colonne.nature() == ColonneExport.Nature.MONTANT) {
                            BigDecimal montant = colonne.montant().apply(ligne);
                            if (montant != null) {
                                c.setCellValue(montant.doubleValue());
                                c.setCellStyle(styles.montant);
                            } else {
                                c.setCellValue(ABSENT);
                                c.setCellStyle(styles.droite);
                            }
                        } else {
                            c.setCellValue(texte(colonne, ligne));
                            c.setCellStyle(styleExcel(styles, colonne, ligne));
                        }
                    }
                }
                if (groupe.libelle() != null && !totaux.isEmpty()) {
                    r = ajouterTotauxExcel(sheet, r, colonnes, totaux(groupe.lignes(), colonnes),
                            libelleSousTotal(export, groupe), styles.sousTotalLibelle, styles.sousTotalMontant);
                }
            }

            if (!totaux.isEmpty()) {
                ajouterTotauxExcel(sheet, r, colonnes, totaux, libelleTotal(export), styles.totalLibelle, styles.totalMontant);
            }
            for (int i = 0; i < colonnes.size(); i++) {
                sheet.autoSizeColumn(i);
            }
        });
    }

    /** Réponse HTTP d'un export PDF ({@code prefixe_aaaa-mm-jj.pdf}). */
    public static ResponseEntity<byte[]> reponsePdf(byte[] contenu, String prefixe) {
        return reponse(contenu, prefixe + "_" + LocalDate.now() + ".pdf", MediaType.APPLICATION_PDF);
    }

    /** Réponse HTTP d'un export Excel ({@code prefixe_aaaa-mm-jj.xlsx}). */
    public static ResponseEntity<byte[]> reponseExcel(byte[] contenu, String prefixe) {
        return reponse(contenu, prefixe + "_" + LocalDate.now() + ".xlsx", EXCEL);
    }

    private static ResponseEntity<byte[]> reponse(byte[] contenu, String fichier, MediaType type) {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + fichier + "\"")
                .contentType(type)
                .body(contenu);
    }

    // ── Commun PDF / Excel ───────────────────────────────────────────────────

    private static <T> String texte(ColonneExport<T> colonne, T ligne) {
        if (colonne.nature() == ColonneExport.Nature.MONTANT) {
            return MontantFormatter.format(colonne.montant().apply(ligne));
        }
        String valeur = colonne.texte().apply(ligne);
        return valeur == null || valeur.isBlank() ? ABSENT : valeur;
    }

    private static <T> Map<ColonneExport<T>, BigDecimal> totaux(List<T> lignes, List<ColonneExport<T>> colonnes) {
        Map<ColonneExport<T>, BigDecimal> totaux = new LinkedHashMap<>();
        for (ColonneExport<T> colonne : colonnes) {
            if (colonne.nature() == ColonneExport.Nature.MONTANT) {
                totaux.put(colonne, lignes.stream()
                        .map(colonne.montant())
                        .filter(Objects::nonNull)
                        .reduce(BigDecimal.ZERO, BigDecimal::add)
                        .setScale(2, RoundingMode.HALF_UP));
            }
        }
        return totaux;
    }

    private static String ligneInfo(TableauExport<?> export) {
        String info = "Exporté le " + LocalDate.now().format(ColonneExport.DATE_FMT)
                + "  •  " + export.lignes().size() + " " + export.libelleLignes();
        if (export.filtres() != null && !export.filtres().isEmpty()) {
            info += "  •  Filtres : " + String.join("  |  ", export.filtres());
        }
        return info;
    }

    private static String libelleTotal(TableauExport<?> export) {
        return "TOTAL — " + export.lignes().size() + " " + export.libelleLignes();
    }

    private static String libelleSousTotal(TableauExport<?> export, Groupe<?> groupe) {
        return "Sous-total — " + groupe.lignes().size() + " " + export.libelleLignes();
    }

    /** Lignes consécutives d'un même groupe ; {@code libelle} vaut {@code null} pour un export à plat. */
    private record Groupe<T>(String libelle, List<T> lignes) {
    }

    /** Découpe les lignes en groupes consécutifs, ou un seul groupe sans libellé si l'export n'est pas regroupé. */
    private static <T> List<Groupe<T>> groupes(TableauExport<T> export) {
        if (export.groupe() == null) {
            return List.of(new Groupe<>(null, export.lignes()));
        }
        List<Groupe<T>> groupes = new ArrayList<>();
        for (T ligne : export.lignes()) {
            String libelle = export.groupe().apply(ligne);
            if (groupes.isEmpty() || !Objects.equals(groupes.get(groupes.size() - 1).libelle(), libelle)) {
                groupes.add(new Groupe<>(libelle, new ArrayList<>()));
            }
            groupes.get(groupes.size() - 1).lignes().add(ligne);
        }
        return groupes;
    }

    // ── PDF ──────────────────────────────────────────────────────────────────

    private static int alignementPdf(ColonneExport.Nature nature) {
        return switch (nature) {
            case MONTANT -> Element.ALIGN_RIGHT;
            case CENTRE, STATUT -> Element.ALIGN_CENTER;
            case TEXTE -> Element.ALIGN_LEFT;
        };
    }

    /**
     * Ligne de totaux (total général ou sous-total d'un groupe) : libellé sur les colonnes précédant le
     * premier montant, puis un total sous chaque montant.
     */
    private static <T> void ajouterTotauxPdf(PdfPTable table, List<ColonneExport<T>> colonnes,
                                             Map<ColonneExport<T>, BigDecimal> totaux, String libelle, Font font,
                                             Color bordure, Color fond) {
        int premier = colonnes.indexOf(totaux.keySet().iterator().next());
        if (premier > 0) {
            table.addCell(celluleTotal(libelle, font, premier, bordure, fond));
        }
        for (int i = premier; i < colonnes.size(); i++) {
            BigDecimal total = totaux.get(colonnes.get(i));
            String texte = total != null ? MontantFormatter.format(total) : "";
            if (premier == 0 && i == 0) {
                texte = libelle + " : " + texte;
            }
            table.addCell(celluleTotal(texte, font, 1, bordure, fond));
        }
    }

    private static PdfPCell celluleTotal(String texte, Font font, int colspan, Color bordure, Color fond) {
        PdfPCell c = new PdfPCell(new Phrase(texte, font));
        c.setColspan(colspan);
        c.setBackgroundColor(fond);
        c.setPadding(5f);
        c.setHorizontalAlignment(Element.ALIGN_RIGHT);
        c.setBorderColor(bordure);
        return c;
    }

    // ── Excel ────────────────────────────────────────────────────────────────

    private static int ligneFusionnee(Sheet sheet, int r, int derniere, String texte, CellStyle style) {
        Row row = sheet.createRow(r);
        Cell c = row.createCell(0);
        c.setCellValue(texte);
        c.setCellStyle(style);
        if (derniere > 0) {
            sheet.addMergedRegion(new CellRangeAddress(r, r, 0, derniere));
        }
        return r + 1;
    }

    private static <T> CellStyle styleExcel(Styles styles, ColonneExport<T> colonne, T ligne) {
        return switch (colonne.nature()) {
            case STATUT -> {
                ColonneExport.Teinte teinte = colonne.teinte().apply(ligne);
                yield teinte != null ? styles.statuts.get(teinte) : styles.centre;
            }
            case CENTRE -> styles.centre;
            default -> styles.texte;
        };
    }

    /** Ligne de totaux (total général ou sous-total d'un groupe) ; renvoie la ligne suivante. */
    private static <T> int ajouterTotauxExcel(Sheet sheet, int r, List<ColonneExport<T>> colonnes,
                                              Map<ColonneExport<T>, BigDecimal> totaux, String libelle,
                                              CellStyle styleLibelle, CellStyle styleMontant) {
        int premier = colonnes.indexOf(totaux.keySet().iterator().next());
        if (premier == 0) {
            // Le premier total occupe la colonne 0 : le libellé est porté par une ligne dédiée au-dessus.
            Cell c = sheet.createRow(r++).createCell(0);
            c.setCellValue(libelle);
            c.setCellStyle(styleLibelle);
        }
        Row row = sheet.createRow(r);
        for (int i = 0; i < colonnes.size(); i++) {
            Cell c = row.createCell(i);
            BigDecimal total = totaux.get(colonnes.get(i));
            if (total != null) {
                c.setCellValue(total.doubleValue());
                c.setCellStyle(styleMontant);
            } else {
                c.setCellStyle(styleLibelle);
            }
        }
        if (premier > 0) {
            row.getCell(0).setCellValue(libelle);
            if (premier > 1) {
                sheet.addMergedRegion(new CellRangeAddress(r, r, 0, premier - 1));
            }
        }
        return r + 1;
    }

    /** Styles Excel d'un classeur (un style POI appartient à son classeur). */
    private static final class Styles {
        final CellStyle titre;
        final CellStyle sousTitre;
        final CellStyle entete;
        final CellStyle texte;
        final CellStyle centre;
        final CellStyle droite;
        final CellStyle montant;
        final CellStyle totalLibelle;
        final CellStyle totalMontant;
        final CellStyle bandeau;
        final CellStyle sousTotalLibelle;
        final CellStyle sousTotalMontant;
        final Map<ColonneExport.Teinte, CellStyle> statuts = new EnumMap<>(ColonneExport.Teinte.class);

        Styles(Workbook wb) {
            short formatMontant = wb.createDataFormat().getFormat(MontantFormatter.EXCEL_FORMAT);

            org.apache.poi.ss.usermodel.Font titreFont = wb.createFont();
            titreFont.setBold(true);
            titreFont.setFontHeightInPoints((short) 14);
            titre = wb.createCellStyle();
            titre.setFont(titreFont);
            titre.setAlignment(HorizontalAlignment.CENTER);

            org.apache.poi.ss.usermodel.Font sousTitreFont = wb.createFont();
            sousTitreFont.setFontHeightInPoints((short) 9);
            sousTitreFont.setColor(IndexedColors.GREY_50_PERCENT.getIndex());
            sousTitre = wb.createCellStyle();
            sousTitre.setFont(sousTitreFont);
            sousTitre.setAlignment(HorizontalAlignment.CENTER);

            org.apache.poi.ss.usermodel.Font blanc = wb.createFont();
            blanc.setBold(true);
            blanc.setColor(IndexedColors.WHITE.getIndex());
            entete = rempli(wb, blanc, IndexedColors.ROYAL_BLUE, HorizontalAlignment.CENTER);

            texte = wb.createCellStyle();
            centre = wb.createCellStyle();
            centre.setAlignment(HorizontalAlignment.CENTER);
            droite = wb.createCellStyle();
            droite.setAlignment(HorizontalAlignment.RIGHT);
            montant = wb.createCellStyle();
            montant.setDataFormat(formatMontant);
            montant.setAlignment(HorizontalAlignment.RIGHT);

            for (ColonneExport.Teinte t : ColonneExport.Teinte.values()) {
                statuts.put(t, rempli(wb, blanc, COULEURS_EXCEL.get(t), HorizontalAlignment.CENTER));
            }

            org.apache.poi.ss.usermodel.Font gras = wb.createFont();
            gras.setBold(true);
            totalLibelle = rempli(wb, gras, IndexedColors.PALE_BLUE, HorizontalAlignment.RIGHT);
            totalMontant = rempli(wb, gras, IndexedColors.PALE_BLUE, HorizontalAlignment.RIGHT);
            totalMontant.setDataFormat(formatMontant);

            bandeau = rempli(wb, gras, IndexedColors.PALE_BLUE, HorizontalAlignment.LEFT);
            sousTotalLibelle = rempli(wb, gras, IndexedColors.LIGHT_TURQUOISE, HorizontalAlignment.RIGHT);
            sousTotalMontant = rempli(wb, gras, IndexedColors.LIGHT_TURQUOISE, HorizontalAlignment.RIGHT);
            sousTotalMontant.setDataFormat(formatMontant);
        }

        private static CellStyle rempli(Workbook wb, org.apache.poi.ss.usermodel.Font font,
                                        IndexedColors couleur, HorizontalAlignment alignement) {
            CellStyle s = wb.createCellStyle();
            s.setFont(font);
            s.setFillForegroundColor(couleur.getIndex());
            s.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            s.setAlignment(alignement);
            return s;
        }
    }
}
