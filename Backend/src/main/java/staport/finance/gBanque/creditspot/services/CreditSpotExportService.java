package staport.finance.gBanque.creditspot.services;

import com.lowagie.text.Chunk;
import com.lowagie.text.Document;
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
import org.springframework.stereotype.Service;
import staport.finance.gBanque.creditspot.dtos.response.CreditSpotResponseDto;
import staport.finance.gBanque.reports.service.StaportExcelReportService;
import staport.finance.gBanque.reports.service.StaportPdfReportService;
import staport.finance.gBanque.reports.utils.MontantFormatter;

import java.awt.Color;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;

/** Mise en forme des exports PDF et Excel de la liste des crédits spot (mêmes colonnes dans les deux formats). */
@Service
public class CreditSpotExportService {

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final String TITRE = "Crédits spot";
    private static final String[] COLONNES = {"Banque", "Plafond (DH)", "Taux annuel (%)", "Début", "Fin", "Statut"};

    private final StaportPdfReportService pdfService;
    private final StaportExcelReportService excelService;

    public CreditSpotExportService(StaportPdfReportService pdfService, StaportExcelReportService excelService) {
        this.pdfService = pdfService;
        this.excelService = excelService;
    }

    public byte[] pdf(List<CreditSpotResponseDto> credits) {
        try {
            return pdfService.generateReport(TITRE, PageSize.A4.rotate(), (doc, writer) -> ecrirePdf(doc, credits));
        } catch (DocumentException e) {
            throw new IllegalStateException("Erreur lors de la génération du PDF des crédits spot.", e);
        }
    }

    private void ecrirePdf(Document doc, List<CreditSpotResponseDto> credits) {
        try {
            doc.add(Chunk.NEWLINE);
            Paragraph titre = new Paragraph(TITRE, FontFactory.getFont(FontFactory.HELVETICA_BOLD, 12, Color.BLACK));
            titre.setAlignment(Element.ALIGN_CENTER);
            doc.add(titre);
            Paragraph info = new Paragraph("Exporté le " + LocalDate.now().format(DATE_FMT) + "  •  " + credits.size()
                    + " crédit(s)", FontFactory.getFont(FontFactory.HELVETICA, 8, Color.DARK_GRAY));
            info.setAlignment(Element.ALIGN_CENTER);
            info.setSpacingAfter(8f);
            doc.add(info);

            PdfPTable table = new PdfPTable(new float[]{30f, 18f, 14f, 13f, 13f, 12f});
            table.setWidthPercentage(100f);
            table.setHeaderRows(1);
            Font entete = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 8, Color.WHITE);
            Font cellule = FontFactory.getFont(FontFactory.HELVETICA, 8, Color.BLACK);
            for (String colonne : COLONNES) {
                PdfPCell c = new PdfPCell(new Phrase(colonne, entete));
                c.setBackgroundColor(new Color(0x25, 0x63, 0xEB));
                c.setHorizontalAlignment(Element.ALIGN_CENTER);
                c.setPadding(4f);
                table.addCell(c);
            }
            for (CreditSpotResponseDto credit : credits) {
                cellule(table, credit.banqueNom(), cellule, Element.ALIGN_LEFT);
                cellule(table, MontantFormatter.format(credit.plafond()), cellule, Element.ALIGN_RIGHT);
                cellule(table, credit.tauxAnnuel().stripTrailingZeros().toPlainString(), cellule, Element.ALIGN_RIGHT);
                cellule(table, credit.dateDebut().format(DATE_FMT), cellule, Element.ALIGN_CENTER);
                cellule(table, credit.dateFin().format(DATE_FMT), cellule, Element.ALIGN_CENTER);
                cellule(table, credit.statut().name(), cellule, Element.ALIGN_CENTER);
            }
            doc.add(table);
        } catch (DocumentException e) {
            throw new IllegalStateException("Erreur lors de la génération du PDF des crédits spot.", e);
        }
    }

    private static void cellule(PdfPTable table, String texte, Font font, int alignement) {
        PdfPCell c = new PdfPCell(new Phrase(texte, font));
        c.setHorizontalAlignment(alignement);
        c.setPadding(3f);
        table.addCell(c);
    }

    public byte[] excel(List<CreditSpotResponseDto> credits) {
        return excelService.generateReport(TITRE, (workbook, sheet) -> {
            org.apache.poi.ss.usermodel.Font gras = workbook.createFont();
            gras.setBold(true);
            gras.setColor(IndexedColors.WHITE.getIndex());
            CellStyle entete = workbook.createCellStyle();
            entete.setFont(gras);
            entete.setFillForegroundColor(IndexedColors.ROYAL_BLUE.getIndex());
            entete.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            entete.setAlignment(HorizontalAlignment.CENTER);
            CellStyle montant = workbook.createCellStyle();
            montant.setDataFormat(workbook.createDataFormat().getFormat(MontantFormatter.EXCEL_FORMAT));
            montant.setAlignment(HorizontalAlignment.RIGHT);
            CellStyle centre = workbook.createCellStyle();
            centre.setAlignment(HorizontalAlignment.CENTER);

            Row ligneEntete = sheet.createRow(0);
            for (int i = 0; i < COLONNES.length; i++) {
                Cell c = ligneEntete.createCell(i);
                c.setCellValue(COLONNES[i]);
                c.setCellStyle(entete);
            }
            int index = 1;
            for (CreditSpotResponseDto credit : credits) {
                Row ligne = sheet.createRow(index++);
                ligne.createCell(0).setCellValue(credit.banqueNom());
                Cell plafond = ligne.createCell(1);
                plafond.setCellValue(credit.plafond().doubleValue());
                plafond.setCellStyle(montant);
                ligne.createCell(2).setCellValue(credit.tauxAnnuel().doubleValue());
                texteCentre(ligne, 3, credit.dateDebut().format(DATE_FMT), centre);
                texteCentre(ligne, 4, credit.dateFin().format(DATE_FMT), centre);
                texteCentre(ligne, 5, credit.statut().name(), centre);
            }
            for (int i = 0; i < COLONNES.length; i++) {
                sheet.autoSizeColumn(i);
            }
        });
    }

    private static void texteCentre(Row ligne, int colonne, String valeur, CellStyle style) {
        Cell c = ligne.createCell(colonne);
        c.setCellValue(valeur);
        c.setCellStyle(style);
    }
}
