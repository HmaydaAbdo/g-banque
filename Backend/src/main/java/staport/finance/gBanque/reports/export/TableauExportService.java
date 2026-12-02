package staport.finance.gBanque.reports.export;

import com.lowagie.text.DocumentException;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.PageSize;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.ss.util.WorkbookUtil;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import staport.finance.gBanque.reports.charte.Charte;
import staport.finance.gBanque.reports.charte.Charte.Ton;
import staport.finance.gBanque.reports.charte.CharteExcel;
import staport.finance.gBanque.reports.service.StaportExcelReportService;
import staport.finance.gBanque.reports.service.StaportPdfReportService;
import staport.finance.gBanque.reports.utils.MontantFormatter;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Export PDF et Excel d'une liste avec choix des colonnes : une seule mise en forme, celle de la charte
 * commune ({@link Charte}), pour toutes les listes (titre, rappel des filtres, tableau, ligne de totaux des
 * montants).
 *
 * <p>Le module fournit les lignes déjà filtrées et triées et le catalogue de ses colonnes ;
 * {@link #selectionner} ne retient que les colonnes demandées par l'utilisateur. Un export regroupé
 * ({@link TableauExport#groupe()}) imprime chaque groupe sous un bandeau et le clôt par un sous-total.
 */
@Service
public class TableauExportService {

    public static final MediaType EXCEL = MediaType.parseMediaType(
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");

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

    // ── PDF ──────────────────────────────────────────────────────────────────

    public <T> byte[] pdf(TableauExport<T> export, List<ColonneExport<T>> colonnes) {
        Map<ColonneExport<T>, BigDecimal> totaux = totaux(export.lignes(), colonnes);
        float taille = colonnes.size() > 8 ? 7f : 8f;
        Font gras = Charte.gras(taille);
        try {
            return pdfReportService.generateReport(export.titre(), PageSize.A4.rotate(), (doc, writer) -> {
                try {
                    doc.add(Charte.titre(export.titre()));
                    doc.add(Charte.sousTitre(ligneInfo(export)));

                    float[] largeurs = new float[colonnes.size()];
                    for (int i = 0; i < colonnes.size(); i++) {
                        largeurs[i] = colonnes.get(i).largeur();
                    }
                    PdfPTable table = Charte.tableau(largeurs);
                    table.setHeaderRows(1);
                    for (ColonneExport<T> colonne : colonnes) {
                        table.addCell(Charte.entete(colonne.libelle(), taille, alignementPdf(colonne.nature())));
                    }

                    for (Groupe<T> groupe : groupes(export)) {
                        if (groupe.libelle() != null) {
                            table.addCell(Charte.bandeau(groupe.libelle(), taille, colonnes.size()));
                        }
                        for (T ligne : groupe.lignes()) {
                            for (ColonneExport<T> colonne : colonnes) {
                                Ton ton = colonne.tonDe(ligne);
                                boolean statut = colonne.nature() == ColonneExport.Nature.STATUT;
                                String texte = texte(colonne, ligne);
                                table.addCell(Charte.donnee(texte, Charte.ABSENT.equals(texte) ? Charte.discrete(taille)
                                                : Charte.police(taille, statut && ton != Ton.NOIR, ton),
                                        alignementPdf(colonne.nature())));
                            }
                        }
                        if (groupe.libelle() != null && !totaux.isEmpty()) {
                            lignePdf(table, colonnes, totaux(groupe.lignes(), colonnes),
                                    libelleSousTotal(export, groupe), gras, false);
                        }
                    }
                    if (!totaux.isEmpty()) {
                        lignePdf(table, colonnes, totaux, libelleTotal(export), gras, true);
                        Charte.ajouterAvecTotal(doc, writer, table, 2);
                    } else {
                        doc.add(table);
                    }
                } catch (DocumentException e) {
                    throw new IllegalStateException("Erreur lors de la génération du contenu du PDF « " + export.titre() + " ».", e);
                }
            });
        } catch (DocumentException e) {
            throw new IllegalStateException("Erreur lors de la génération du PDF « " + export.titre() + " ».", e);
        }
    }

    /**
     * Ligne de totaux (total général ou sous-total d'un groupe) : libellé sur les colonnes précédant le
     * premier montant, puis un total sous chaque montant.
     */
    private static <T> void lignePdf(PdfPTable table, List<ColonneExport<T>> colonnes,
                                     Map<ColonneExport<T>, BigDecimal> totaux, String libelle, Font font,
                                     boolean general) {
        int premier = colonnes.indexOf(totaux.keySet().iterator().next());
        if (premier > 0) {
            table.addCell(celluleTotal(libelle, font, Element.ALIGN_LEFT, premier, general));
        }
        for (int i = premier; i < colonnes.size(); i++) {
            BigDecimal total = totaux.get(colonnes.get(i));
            String texte = total != null ? MontantFormatter.format(total) : "";
            if (premier == 0 && i == 0) {
                texte = libelle + " : " + texte;
            }
            table.addCell(celluleTotal(texte, font, Element.ALIGN_RIGHT, 1, general));
        }
    }

    private static PdfPCell celluleTotal(String texte, Font font, int alignement, int colspan, boolean general) {
        return general ? Charte.total(texte, font, alignement, colspan) : Charte.sousTotal(texte, font, alignement, colspan);
    }

    private static int alignementPdf(ColonneExport.Nature nature) {
        return switch (nature) {
            case MONTANT -> Element.ALIGN_RIGHT;
            case CENTRE, DATE, STATUT -> Element.ALIGN_CENTER;
            case TEXTE -> Element.ALIGN_LEFT;
        };
    }

    // ── Excel ────────────────────────────────────────────────────────────────

    public <T> byte[] excel(TableauExport<T> export, List<ColonneExport<T>> colonnes) {
        Map<ColonneExport<T>, BigDecimal> totaux = totaux(export.lignes(), colonnes);
        return excelReportService.generateReport(WorkbookUtil.createSafeSheetName(export.feuille()), (workbook, sheet) -> {
            CharteExcel styles = new CharteExcel(workbook);
            int derniere = colonnes.size() - 1;
            int r = 0;

            r = ligneFusionnee(sheet, r, derniere, export.titre(), styles.titre);
            r = ligneFusionnee(sheet, r, derniere, ligneInfo(export), styles.sousTitre);
            r++; // ligne vide de séparation

            int ligneEntete = r;
            Row entete = sheet.createRow(r++);
            for (int i = 0; i < colonnes.size(); i++) {
                Cell c = entete.createCell(i);
                c.setCellValue(colonnes.get(i).libelle());
                c.setCellStyle(colonnes.get(i).nature() == ColonneExport.Nature.MONTANT ? styles.enteteDroite : styles.entete);
            }

            for (Groupe<T> groupe : groupes(export)) {
                if (groupe.libelle() != null) {
                    r = ligneFusionnee(sheet, r, derniere, groupe.libelle(), styles.bandeau);
                }
                for (T ligne : groupe.lignes()) {
                    Row row = sheet.createRow(r++);
                    for (int i = 0; i < colonnes.size(); i++) {
                        celluleExcel(row.createCell(i), colonnes.get(i), ligne, styles);
                    }
                }
                if (groupe.libelle() != null && !totaux.isEmpty()) {
                    r = ligneTotauxExcel(sheet, r, colonnes, totaux(groupe.lignes(), colonnes),
                            libelleSousTotal(export, groupe), styles, false);
                }
            }
            int derniereDonnee = r - 1;

            if (!totaux.isEmpty()) {
                ligneTotauxExcel(sheet, r, colonnes, totaux, libelleTotal(export), styles, true);
            }
            CharteExcel.finaliser(sheet, ligneEntete, derniereDonnee, colonnes.size());
        });
    }

    private static <T> void celluleExcel(Cell c, ColonneExport<T> colonne, T ligne, CharteExcel styles) {
        switch (colonne.nature()) {
            case MONTANT -> {
                BigDecimal montant = colonne.montant().apply(ligne);
                if (montant != null) {
                    c.setCellValue(montant.doubleValue());
                    c.setCellStyle(styles.montant(colonne.tonDe(ligne)));
                } else {
                    c.setCellValue(Charte.ABSENT);
                    c.setCellStyle(styles.droite);
                }
            }
            case DATE -> {
                LocalDate d = colonne.date().apply(ligne);
                if (d != null) {
                    c.setCellValue(d);
                } else {
                    c.setCellValue(Charte.ABSENT);
                }
                c.setCellStyle(styles.date);
            }
            case STATUT -> {
                c.setCellValue(texte(colonne, ligne));
                c.setCellStyle(styles.statut(colonne.tonDe(ligne)));
            }
            case CENTRE -> {
                c.setCellValue(texte(colonne, ligne));
                c.setCellStyle(styles.centre);
            }
            case TEXTE -> {
                c.setCellValue(texte(colonne, ligne));
                c.setCellStyle(styles.texte);
            }
        }
    }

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

    /** Ligne de totaux (total général ou sous-total d'un groupe) ; renvoie la ligne suivante. */
    private static <T> int ligneTotauxExcel(Sheet sheet, int r, List<ColonneExport<T>> colonnes,
                                            Map<ColonneExport<T>, BigDecimal> totaux, String libelle,
                                            CharteExcel styles, boolean general) {
        int premier = colonnes.indexOf(totaux.keySet().iterator().next());
        if (premier == 0) {
            // Le premier total occupe la colonne 0 : le libellé est porté par une ligne dédiée au-dessus.
            Cell c = sheet.createRow(r++).createCell(0);
            c.setCellValue(libelle);
            c.setCellStyle(general ? styles.total(false) : styles.sousTotal(false));
        }
        Row row = sheet.createRow(r);
        for (int i = 0; i < colonnes.size(); i++) {
            Cell c = row.createCell(i);
            BigDecimal total = totaux.get(colonnes.get(i));
            if (total != null) {
                c.setCellValue(total.doubleValue());
            }
            c.setCellStyle(general ? styles.total(total != null) : styles.sousTotal(total != null));
        }
        if (premier > 0) {
            row.getCell(0).setCellValue(libelle);
            if (premier > 1) {
                sheet.addMergedRegion(new CellRangeAddress(r, r, 0, premier - 1));
            }
        }
        return r + 1;
    }

    // ── Réponses HTTP ────────────────────────────────────────────────────────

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
        return valeur == null || valeur.isBlank() ? Charte.ABSENT : valeur;
    }

    private static <T> Map<ColonneExport<T>, BigDecimal> totaux(List<T> lignes, List<ColonneExport<T>> colonnes) {
        Map<ColonneExport<T>, BigDecimal> totaux = new LinkedHashMap<>();
        for (ColonneExport<T> colonne : colonnes) {
            if (colonne.totalise()) {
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
}
