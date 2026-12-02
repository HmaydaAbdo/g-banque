package staport.finance.gBanque.reports;

import staport.finance.gBanque.reports.charte.Charte.Ton;
import com.lowagie.text.pdf.PdfReader;
import com.lowagie.text.pdf.parser.PdfTextExtractor;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;
import staport.finance.gBanque.reports.export.ColonneExport;
import staport.finance.gBanque.reports.export.TableauExport;
import staport.finance.gBanque.reports.export.TableauExportService;
import staport.finance.gBanque.reports.service.StaportExcelReportService;
import staport.finance.gBanque.reports.service.StaportPdfReportService;

import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Export de liste commun (PDF/Excel) : sélection des colonnes, mise en forme et ligne de totaux. */
class TableauExportServiceTest {

    record Ligne(String numero, BigDecimal montant, LocalDate date, String statut) {}

    private static final List<ColonneExport<Ligne>> CATALOGUE = List.of(
            ColonneExport.texte("numero", "N°", 10f, Ligne::numero),
            ColonneExport.date("date", "Date", 10f, Ligne::date),
            ColonneExport.montant("montant", "Montant (MAD)", 10f, Ligne::montant),
            ColonneExport.statut("statut", "Statut", 8f, Ligne::statut,
                    l -> "Réglé".equals(l.statut()) ? Ton.VERT : Ton.ROUGE));

    private static final TableauExport<Ligne> EXPORT = new TableauExport<>(
            "État des essais", "Essais", "ligne(s)", List.of("Banque : BMCE"),
            List.of(new Ligne("A1", new BigDecimal("1000.50"), LocalDate.of(2026, 11, 3), "Réglé"),
                    new Ligne("A2", null, null, "En cours"),
                    new Ligne("A3", new BigDecimal("99.50"), LocalDate.of(2026, 11, 30), "En cours")));

    private final TableauExportService service =
            new TableauExportService(new StaportPdfReportService(), new StaportExcelReportService());

    @Test
    void selectionGardeLOrdreDuCatalogueEtIgnoreLesClesInconnues() {
        assertThat(TableauExportService.selectionner(CATALOGUE, List.of("statut", "inconnue", "numero")))
                .extracting(ColonneExport::cle).containsExactly("numero", "statut");
    }

    @Test
    void sansDemandeOuSansCleReconnueToutesLesColonnes() {
        assertThat(TableauExportService.selectionner(CATALOGUE, null)).hasSize(4);
        assertThat(TableauExportService.selectionner(CATALOGUE, List.of())).hasSize(4);
        assertThat(TableauExportService.selectionner(CATALOGUE, List.of("inconnue"))).hasSize(4);
    }

    @Test
    void excelContientLesColonnesChoisiesLesLignesEtLeTotal() throws Exception {
        byte[] xlsx = service.excel(EXPORT, TableauExportService.selectionner(CATALOGUE, List.of("numero", "montant")));

        try (XSSFWorkbook wb = new XSSFWorkbook(new ByteArrayInputStream(xlsx))) {
            org.apache.poi.xssf.usermodel.XSSFSheet sheet = wb.getSheetAt(0);
            assertThat(sheet.getSheetName()).isEqualTo("Essais");
            assertThat(sheet.getRow(0).getCell(0).getStringCellValue()).isEqualTo("État des essais");
            assertThat(sheet.getRow(1).getCell(0).getStringCellValue()).contains("3 ligne(s)").contains("Banque : BMCE");

            Row entete = sheet.getRow(3);
            assertThat(entete.getLastCellNum()).isEqualTo((short) 2);
            assertThat(entete.getCell(0).getStringCellValue()).isEqualTo("N°");
            assertThat(entete.getCell(1).getStringCellValue()).isEqualTo("Montant (MAD)");

            assertThat(sheet.getRow(4).getCell(1).getNumericCellValue()).isEqualTo(1000.5);
            assertThat(sheet.getRow(5).getCell(1).getStringCellValue()).as("montant absent").isEqualTo("—");

            assertThat(sheet.getPaneInformation().getHorizontalSplitPosition()).as("en-tête figée").isEqualTo((short) 4);
            assertThat(sheet.getCTWorksheet().getAutoFilter().getRef()).as("filtres").isEqualTo("A4:B7");

            Row total = sheet.getRow(7);
            assertThat(total.getCell(0).getStringCellValue()).isEqualTo("TOTAL — 3 ligne(s)");
            assertThat(total.getCell(1).getCellType()).isEqualTo(CellType.NUMERIC);
            assertThat(total.getCell(1).getNumericCellValue()).isEqualTo(1100d);
        }
    }

    @Test
    void excelSansColonneDeMontantNaPasDeLigneDeTotal() throws Exception {
        byte[] xlsx = service.excel(EXPORT, TableauExportService.selectionner(CATALOGUE, List.of("numero", "date")));

        try (Workbook wb = new XSSFWorkbook(new ByteArrayInputStream(xlsx))) {
            Sheet sheet = wb.getSheetAt(0);
            assertThat(sheet.getRow(5).getCell(1).getStringCellValue()).as("date absente").isEqualTo("—");
            assertThat(sheet.getRow(6).getCell(1).getLocalDateTimeCellValue().toLocalDate()).as("vraie date Excel")
                    .isEqualTo(LocalDate.of(2026, 11, 30));
            assertThat(sheet.getRow(6).getCell(1).getCellStyle().getDataFormatString()).isEqualTo("dd/mm/yyyy");
            assertThat(sheet.getRow(7)).isNull();
        }
    }

    @Test
    void pdfContientLeTitreLesEntetesChoisisEtLeTotal() throws Exception {
        byte[] pdf = service.pdf(EXPORT, TableauExportService.selectionner(CATALOGUE, List.of("numero", "montant", "statut")));

        PdfReader reader = new PdfReader(pdf);
        String texte = new PdfTextExtractor(reader).getTextFromPage(1);
        reader.close();
        assertThat(texte).contains("État des essais", "N°", "Montant (MAD)", "Statut", "A3", "TOTAL — 3 ligne(s)", "1 100,00")
                .doesNotContain("Date");
    }

    /**
     * Aperçu de la charte : écrit un PDF et un Excel regroupés, avec montants porteurs d'un sens, dans
     * {@code target/apercu} pour un contrôle visuel.
     */
    @Test
    void apercuDeLaCharte() throws Exception {
        record Op(String marche, String banque, BigDecimal montant, boolean deblocage, LocalDate date, boolean paye) {}
        List<ColonneExport<Op>> colonnes = List.of(
                ColonneExport.texte("banque", "Banque", 10f, Op::banque),
                ColonneExport.centre("type", "Type", 9f, o -> o.deblocage() ? "Déblocage" : "Remboursement"),
                ColonneExport.montant("montant", "Montant (MAD)", 10f, Op::montant, o -> o.deblocage() ? Ton.VERT : Ton.ROUGE),
                ColonneExport.date("date", "Date d'émission", 8f, Op::date),
                ColonneExport.statut("statut", "Statut", 7f, o -> o.paye() ? "Payé" : "Prévu", o -> o.paye() ? Ton.VERT : Ton.ROUGE));
        List<Op> ops = List.of(
                new Op("Marché 04/2023/DRETLO — GUERCIF-NADOR", "BMCI", new BigDecimal("15000000"), true, LocalDate.of(2024, 3, 29), true),
                new Op("Marché 04/2023/DRETLO — GUERCIF-NADOR", "BMCI", new BigDecimal("833016"), false, LocalDate.of(2024, 7, 26), true),
                new Op("Marché 04/2023/DRETLO — GUERCIF-NADOR", "BMCI", new BigDecimal("1662861"), false, LocalDate.of(2024, 9, 23), false),
                new Op("Marché 20/2025/AREPGON — ASSAZAG", "CDM", new BigDecimal("4470000"), true, LocalDate.of(2025, 12, 3), true),
                new Op("Marché 20/2025/AREPGON — ASSAZAG", "CDM", null, false, null, false));
        TableauExport<Op> export = new TableauExport<>("État des Préfinancements", "Préfinancements", "préfinancement(s)",
                List.of("Statut : Payé", "Émission : 01/01/2024 → 31/12/2025"), ops, Op::marche);
        java.nio.file.Path dossier = java.nio.file.Files.createDirectories(java.nio.file.Path.of("target", "apercu"));
        java.nio.file.Files.write(dossier.resolve("tableau.pdf"), service.pdf(export, colonnes));
        java.nio.file.Files.write(dossier.resolve("tableau.xlsx"), service.excel(export, colonnes));
        assertThat(dossier.resolve("tableau.pdf")).exists();
    }
}
