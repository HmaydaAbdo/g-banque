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
import java.awt.Color;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.HorizontalAlignment;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.usermodel.Row;
import org.springframework.stereotype.Service;
import staport.finance.gBanque.creditspot.dtos.response.RemboursementCreditSpotResponseDto;
import staport.finance.gBanque.reports.service.StaportExcelReportService;
import staport.finance.gBanque.reports.service.StaportPdfReportService;
import staport.finance.gBanque.reports.utils.MontantFormatter;

/** Mise en forme des exports PDF et Excel de la liste des remboursements (mêmes colonnes dans les deux formats). */
@Service
public class RemboursementCreditSpotExportService {

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final String TITRE = "Remboursements de crédit spot";
    private static final String[] COLONNES = {"Banque", "Crédit", "Libellé", "Montant (DH)", "Agios TTC (DH)", "Date d'émission",
            "Statut", "Date d'opération", "Date de valeur", "Observation"};

    private final StaportPdfReportService pdfService;
    private final StaportExcelReportService excelService;

    public RemboursementCreditSpotExportService(StaportPdfReportService pdfService, StaportExcelReportService excelService) {
        this.pdfService = pdfService;
        this.excelService = excelService;
    }

    public byte[] pdf(List<RemboursementCreditSpotResponseDto> remboursements) {
        try {
            return pdfService.generateReport(TITRE, PageSize.A4.rotate(), (doc, writer) -> ecrirePdf(doc, remboursements));
        } catch (DocumentException e) {
            throw new IllegalStateException("Erreur lors de la génération du PDF des remboursements de crédit spot.", e);
        }
    }

    private void ecrirePdf(Document doc, List<RemboursementCreditSpotResponseDto> remboursements) {
        try {
            doc.add(Chunk.NEWLINE);
            Paragraph titre = new Paragraph(TITRE, FontFactory.getFont(FontFactory.HELVETICA_BOLD, 12, Color.BLACK));
            titre.setAlignment(Element.ALIGN_CENTER);
            doc.add(titre);
            Paragraph info = new Paragraph("Exporté le " + LocalDate.now().format(DATE_FMT) + "  •  " + remboursements.size()
                    + " remboursement(s)", FontFactory.getFont(FontFactory.HELVETICA, 8, Color.DARK_GRAY));
            info.setAlignment(Element.ALIGN_CENTER);
            info.setSpacingAfter(8f);
            doc.add(info);

            PdfPTable table = new PdfPTable(new float[]{10f, 14f, 14f, 10f, 9f, 9f, 6f, 8f, 8f, 12f});
            table.setWidthPercentage(100f);
            table.setHeaderRows(1);
            Font entete = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 7, Color.WHITE);
            Font cellule = FontFactory.getFont(FontFactory.HELVETICA, 7, Color.BLACK);
            for (String colonne : COLONNES) {
                PdfPCell c = new PdfPCell(new Phrase(colonne, entete));
                c.setBackgroundColor(new Color(0x25, 0x63, 0xEB));
                c.setHorizontalAlignment(Element.ALIGN_CENTER);
                c.setPadding(4f);
                table.addCell(c);
            }
            for (RemboursementCreditSpotResponseDto d : remboursements) {
                cellule(table, d.banqueNom(), cellule, Element.ALIGN_LEFT);
                cellule(table, libelleCredit(d), cellule, Element.ALIGN_LEFT);
                cellule(table, d.libelle(), cellule, Element.ALIGN_LEFT);
                cellule(table, MontantFormatter.format(d.montant()), cellule, Element.ALIGN_RIGHT);
                cellule(table, MontantFormatter.format(d.agiosTtc()), cellule, Element.ALIGN_RIGHT);
                cellule(table, date(d.dateEmission()), cellule, Element.ALIGN_CENTER);
                cellule(table, d.statut().name(), cellule, Element.ALIGN_CENTER);
                cellule(table, date(d.dateOperation()), cellule, Element.ALIGN_CENTER);
                cellule(table, date(d.dateValeur()), cellule, Element.ALIGN_CENTER);
                cellule(table, d.observation(), cellule, Element.ALIGN_LEFT);
            }
            doc.add(table);
        } catch (DocumentException e) {
            throw new IllegalStateException("Erreur lors de la génération du PDF des remboursements de crédit spot.", e);
        }
    }

    private static void cellule(PdfPTable table, String texte, Font font, int alignement) {
        PdfPCell c = new PdfPCell(new Phrase(texte, font));
        c.setHorizontalAlignment(alignement);
        c.setPadding(3f);
        table.addCell(c);
    }

    public byte[] excel(List<RemboursementCreditSpotResponseDto> remboursements) {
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
            for (RemboursementCreditSpotResponseDto d : remboursements) {
                Row ligne = sheet.createRow(index++);
                ligne.createCell(0).setCellValue(d.banqueNom());
                ligne.createCell(1).setCellValue(libelleCredit(d));
                ligne.createCell(2).setCellValue(d.libelle());
                Cell cellMontant = ligne.createCell(3);
                cellMontant.setCellValue(d.montant().doubleValue());
                cellMontant.setCellStyle(montant);
                Cell cellAgios = ligne.createCell(4);
                if (d.agiosTtc() != null) {
                    cellAgios.setCellValue(d.agiosTtc().doubleValue());
                }
                cellAgios.setCellStyle(montant);
                texteCentre(ligne, 5, date(d.dateEmission()), centre);
                texteCentre(ligne, 6, d.statut().name(), centre);
                texteCentre(ligne, 7, date(d.dateOperation()), centre);
                texteCentre(ligne, 8, date(d.dateValeur()), centre);
                ligne.createCell(9).setCellValue(d.observation());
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

    /** Un crédit n'a pas de nom propre : il se reconnaît à son plafond et à sa période. */
    private static String libelleCredit(RemboursementCreditSpotResponseDto d) {
        return MontantFormatter.format(d.creditPlafond()) + " DH · " + date(d.creditDateDebut()) + " → " + date(d.creditDateFin());
    }

    private static String date(LocalDate date) {
        return date == null ? MontantFormatter.MONTANT_ABSENT : date.format(DATE_FMT);
    }
}
