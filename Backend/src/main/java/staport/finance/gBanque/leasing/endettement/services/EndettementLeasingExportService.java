package staport.finance.gBanque.leasing.endettement.services;

import com.lowagie.text.DocumentException;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.PageSize;
import com.lowagie.text.pdf.PdfPTable;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.springframework.stereotype.Service;
import staport.finance.gBanque.leasing.endettement.dto.EndettementLeasingDTO;
import staport.finance.gBanque.leasing.endettement.dto.LigneEndettementDTO;
import staport.finance.gBanque.reports.charte.Charte;
import staport.finance.gBanque.reports.charte.Charte.Ton;
import staport.finance.gBanque.reports.charte.CharteExcel;
import staport.finance.gBanque.reports.export.ColonneExport;
import staport.finance.gBanque.reports.export.FormatExport;
import staport.finance.gBanque.reports.export.TableauExportService;
import staport.finance.gBanque.reports.service.StaportExcelReportService;
import staport.finance.gBanque.reports.service.StaportPdfReportService;
import staport.finance.gBanque.reports.utils.MontantFormatter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Export PDF et Excel de l'endettement leasing, à la charte commune. Ce n'est pas une liste mais un récapitulatif : la
 * ligne de cumul n'entre pas dans le total et l'endettement ne s'additionne pas, d'où une mise en page propre plutôt que
 * {@link TableauExportService}, qui totalise toutes les lignes.
 */
@Service
public class EndettementLeasingExportService {

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final String TITRE = "Endettement leasing";
    private static final float TAILLE = 9f;
    private static final float LARGEUR_MOIS = 16f;

    /**
     * Colonnes de montants exportables, clés alignées sur {@code ENDETTEMENT_LEASING_COLONNES_EXPORT} du frontend. La
     * colonne des mois, qui porte l'intitulé des lignes, est toujours exportée.
     */
    static final List<ColonneExport<LigneEndettementDTO>> COLONNES_EXPORT = List.of(
            ColonneExport.montant("prelevement", "Prélèvement mensuel leasing (DH)", 20f, LigneEndettementDTO::prelevement),
            ColonneExport.montant("investissement", "Investissement leasing (DH)", 20f, LigneEndettementDTO::investissement),
            ColonneExport.montantSansTotal("endettement", "Endettement leasing (DH)", 20f, LigneEndettementDTO::endettement));

    private final StaportPdfReportService pdfReportService;
    private final StaportExcelReportService excelReportService;

    public EndettementLeasingExportService(StaportPdfReportService pdfReportService,
                                           StaportExcelReportService excelReportService) {
        this.pdfReportService = pdfReportService;
        this.excelReportService = excelReportService;
    }

    public byte[] exporter(EndettementLeasingDTO tableau, String periode, FormatExport format, List<String> demandees) {
        List<ColonneExport<LigneEndettementDTO>> colonnes = TableauExportService.selectionner(COLONNES_EXPORT, demandees);
        String info = "Exporté le " + LocalDate.now().format(DATE_FMT) + "  •  Période : " + periode + "  •  Montants en DH TTC";
        return format == FormatExport.EXCEL ? excel(tableau, info, colonnes) : pdf(tableau, info, colonnes);
    }

    // ── PDF ──────────────────────────────────────────────────────────────────

    private byte[] pdf(EndettementLeasingDTO tableau, String info, List<ColonneExport<LigneEndettementDTO>> colonnes) {
        try {
            return pdfReportService.generateReport(TITRE, PageSize.A4, (doc, writer) -> {
                try {
                    doc.add(Charte.titre(TITRE));
                    doc.add(Charte.sousTitre(info));
                    Charte.ajouterAvecTotal(doc, writer, tableauPdf(tableau, colonnes), 2);
                } catch (DocumentException e) {
                    throw new IllegalStateException("Erreur lors de la génération du contenu du PDF « " + TITRE + " ».", e);
                }
            });
        } catch (DocumentException e) {
            throw new IllegalStateException("Erreur lors de la génération du PDF « " + TITRE + " ».", e);
        }
    }

    private static PdfPTable tableauPdf(EndettementLeasingDTO tableau, List<ColonneExport<LigneEndettementDTO>> colonnes) {
        float[] largeurs = new float[colonnes.size() + 1];
        largeurs[0] = LARGEUR_MOIS;
        for (int i = 0; i < colonnes.size(); i++) {
            largeurs[i + 1] = colonnes.get(i).largeur();
        }
        PdfPTable table = Charte.tableau(largeurs);
        table.setHeaderRows(1);
        table.addCell(Charte.entete("Mois", TAILLE, Element.ALIGN_LEFT));
        for (ColonneExport<LigneEndettementDTO> colonne : colonnes) {
            table.addCell(Charte.entete(colonne.libelle(), TAILLE, Element.ALIGN_RIGHT));
        }
        lignePdf(table, tableau.cumul(), colonnes, Charte.gras(TAILLE));
        for (LigneEndettementDTO mois : tableau.mois()) {
            lignePdf(table, mois, colonnes, Charte.police(TAILLE));
        }
        table.addCell(Charte.total(tableau.total().libelle(), Charte.gras(TAILLE), Element.ALIGN_LEFT, 1));
        for (ColonneExport<LigneEndettementDTO> colonne : colonnes) {
            String montant = colonne.totalise() ? MontantFormatter.format(colonne.montant().apply(tableau.total())) : "";
            table.addCell(Charte.total(montant, Charte.gras(TAILLE), Element.ALIGN_RIGHT, 1));
        }
        return table;
    }

    private static void lignePdf(PdfPTable table, LigneEndettementDTO ligne,
                                 List<ColonneExport<LigneEndettementDTO>> colonnes, Font police) {
        table.addCell(Charte.donnee(ligne.libelle(), police, Element.ALIGN_LEFT));
        for (ColonneExport<LigneEndettementDTO> colonne : colonnes) {
            table.addCell(Charte.donnee(MontantFormatter.format(colonne.montant().apply(ligne)), police, Element.ALIGN_RIGHT));
        }
    }

    // ── Excel ────────────────────────────────────────────────────────────────

    private byte[] excel(EndettementLeasingDTO tableau, String info, List<ColonneExport<LigneEndettementDTO>> colonnes) {
        return excelReportService.generateReport(TITRE, (workbook, sheet) -> {
            CharteExcel styles = new CharteExcel(workbook);
            int r = 0;
            cellule(sheet.createRow(r++), 0, TITRE, styles.titre);
            cellule(sheet.createRow(r++), 0, info, styles.sousTitre);
            r++; // ligne vide de séparation

            int ligneEntete = r;
            Row entete = sheet.createRow(r++);
            cellule(entete, 0, "Mois", styles.entete);
            for (int i = 0; i < colonnes.size(); i++) {
                cellule(entete, i + 1, colonnes.get(i).libelle(), styles.enteteDroite);
            }
            ligneExcel(sheet, r++, tableau.cumul(), colonnes, styles.texte, styles.montant(Ton.NOIR));
            for (LigneEndettementDTO mois : tableau.mois()) {
                ligneExcel(sheet, r++, mois, colonnes, styles.texte, styles.montant(Ton.NOIR));
            }
            ligneExcel(sheet, r, tableau.total(), colonnes, styles.total(false), styles.total(true));
            CharteExcel.finaliser(sheet, ligneEntete, r - 1, colonnes.size() + 1);
        });
    }

    /** Un montant absent (endettement de la ligne de total) laisse la cellule vide. */
    private static void ligneExcel(Sheet sheet, int r, LigneEndettementDTO ligne,
                                   List<ColonneExport<LigneEndettementDTO>> colonnes, CellStyle libelle, CellStyle montants) {
        Row row = sheet.createRow(r);
        cellule(row, 0, ligne.libelle(), libelle);
        for (int i = 0; i < colonnes.size(); i++) {
            Cell c = row.createCell(i + 1);
            BigDecimal montant = colonnes.get(i).montant().apply(ligne);
            if (montant != null) {
                c.setCellValue(montant.doubleValue());
            }
            c.setCellStyle(montants);
        }
    }

    private static void cellule(Row row, int colonne, String texte, CellStyle style) {
        Cell c = row.createCell(colonne);
        c.setCellValue(texte);
        c.setCellStyle(style);
    }
}
