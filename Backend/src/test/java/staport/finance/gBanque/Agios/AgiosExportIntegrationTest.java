package staport.finance.gBanque.Agios;

import staport.finance.gBanque.reports.export.FormatExport;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import staport.finance.gBanque.AbstractIntegrationTest;
import staport.finance.gBanque.Agios.dtos.AgiosSearchDto;
import staport.finance.gBanque.Agios.service.AgiosService;
import staport.finance.gBanque.prefinancement.enums.Status;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.sql.Statement;

import static org.assertj.core.api.Assertions.assertThat;

/** GBAN-23 : exports PDF et Excel de la liste des agios (type, période, facturé, calculé, écart, nature, totaux). */
class AgiosExportIntegrationTest extends AbstractIntegrationTest {

    private static final long BANQUE = 900501L;
    private static final long AGIOS_RECLAMATION = 900501L;
    private static final long AGIOS_SANS_FACTURE = 900502L;
    private static final long AGIOS_ACCEPTE = 900503L;

    @Autowired private AgiosService agiosService;
    @Autowired private JdbcTemplate jdbc;

    @Test
    @DisplayName("Excel : une ligne par agios avec type, période, facturé, calculé TTC, écart et nature, plus les totaux")
    void excelContientLesColonnesEtLesTotaux() throws IOException {
        preparerDonnees();

        byte[] xlsx = agiosService.exporter(new AgiosSearchDto(BANQUE, null, null, null, null, null, null, null, null, null, null, null), FormatExport.EXCEL, null);

        try (Workbook wb = new XSSFWorkbook(new ByteArrayInputStream(xlsx))) {
            Sheet sheet = wb.getSheetAt(0);
            Row entete = sheet.getRow(3);
            assertThat(entete.getCell(2).getStringCellValue()).isEqualTo("Type");
            assertThat(entete.getCell(3).getStringCellValue()).isEqualTo("Marché");
            assertThat(entete.getCell(4).getStringCellValue()).isEqualTo("Période");
            assertThat(entete.getCell(5).getStringCellValue()).isEqualTo("Facturé (MAD)");
            assertThat(entete.getCell(7).getStringCellValue()).isEqualTo("Écart (MAD)");

            // Tri par date d'émission décroissante : 900503 (31/12), 900502 (30/09), 900501 (30/06).
            Row accepte = sheet.getRow(4);
            assertThat(accepte.getCell(2).getStringCellValue()).isEqualTo("Facilité de Caisse");
            assertThat(accepte.getCell(4).getStringCellValue()).isEqualTo("T4 2026");
            assertThat(accepte.getCell(7).getNumericCellValue()).isEqualTo(0.5);
            assertThat(accepte.getCell(8).getStringCellValue()).isEqualTo("Aucun écart");

            Row sansFacture = sheet.getRow(5);
            assertThat(sansFacture.getCell(5).getStringCellValue()).as("pas de facturé : « — », pas zéro").isEqualTo("—");
            assertThat(sansFacture.getCell(6).getNumericCellValue()).isEqualTo(100d);
            assertThat(sansFacture.getCell(7).getStringCellValue()).isEqualTo("—");
            assertThat(sansFacture.getCell(8).getStringCellValue()).isEqualTo("—");

            Row reclamation = sheet.getRow(6);
            assertThat(reclamation.getCell(5).getNumericCellValue()).isEqualTo(110d);
            assertThat(reclamation.getCell(6).getNumericCellValue()).isEqualTo(100d);
            assertThat(reclamation.getCell(7).getNumericCellValue()).isEqualTo(10d);
            assertThat(reclamation.getCell(8).getStringCellValue()).isEqualTo("Réclamation");

            Row total = sheet.getRow(7);
            assertThat(total.getCell(0).getStringCellValue()).isEqualTo("TOTAL — 3 agios");
            assertThat(total.getCell(5).getNumericCellValue()).isEqualTo(210.5);
            assertThat(total.getCell(6).getNumericCellValue()).isEqualTo(300d);
            assertThat(total.getCell(7).getNumericCellValue()).isEqualTo(10.5);
        }
    }

    @Test
    @DisplayName("Excel et PDF respectent les filtres de l'écran : un statut absent ne donne aucune ligne")
    void lesFiltresSAppliquent() throws IOException {
        preparerDonnees();

        byte[] xlsx = agiosService.exporter(new AgiosSearchDto(BANQUE, null, null, null, null, null, null, null, null, null, null, null), FormatExport.EXCEL, null);
        byte[] pdf = agiosService.exporter(new AgiosSearchDto(BANQUE, null, null, null, null, null, null, null, null, null, null, null), FormatExport.PDF, null);
        byte[] xlsxAutre = agiosService.exporter(new AgiosSearchDto(BANQUE, null, null, Status.PAYE, null, null, null, null, null, null, null, null), FormatExport.EXCEL, null);

        assertThat(new String(pdf, 0, 4)).isEqualTo("%PDF");
        try (Workbook wb = new XSSFWorkbook(new ByteArrayInputStream(xlsx))) {
            assertThat(wb.getSheetAt(0).getRow(7).getCell(0).getStringCellValue()).isEqualTo("TOTAL — 3 agios");
        }
        try (Workbook wb = new XSSFWorkbook(new ByteArrayInputStream(xlsxAutre))) {
            assertThat(wb.getSheetAt(0).getRow(4).getCell(0).getStringCellValue()).isEqualTo("TOTAL — 0 agios");
        }
    }

    private void preparerDonnees() {
        jdbc.update("DELETE FROM agios WHERE banque_id = ?", BANQUE);
        jdbc.update("DELETE FROM banque WHERE id = ?", BANQUE);
        jdbc.execute((java.sql.Connection c) -> {
            try (Statement st = c.createStatement()) {
                st.execute("SET session_replication_role = replica");
                st.execute("INSERT INTO banque (id, date_creation, date_modification, numero_compte, agence, nom, address, devise, logo_data) "
                        + "VALUES (" + BANQUE + ", now(), now(), 'IT-EXPORT-" + BANQUE + "', 'AGENCE', 'BANQUE EXPORT', 'ADRESSE', 'MAD', decode('00', 'hex'))");
                agios(st, AGIOS_RECLAMATION, "2026-06-30", 2, "110.00");
                agios(st, AGIOS_SANS_FACTURE, "2026-09-30", 3, null);
                agios(st, AGIOS_ACCEPTE, "2026-12-31", 4, "100.50");
                st.execute("SET session_replication_role = origin");
            } catch (java.sql.SQLException e) {
                throw new IllegalStateException(e);
            }
            return null;
        });
    }

    private static void agios(Statement st, long id, String dateEmission, int trimestre, String facture) throws java.sql.SQLException {
        st.execute("INSERT INTO agios (id, banque_id, status, libelle, observation, date_emission, type_agios, periodicite, "
                + "periode_numero, annee, montant_calcule, montant_facture) VALUES (" + id + ", " + BANQUE + ", 'PREVU', 'Agios " + id
                + "', 'Agios " + id + "', '" + dateEmission + "', 'FACILITE_CAISSE', 'TRIMESTRIEL', " + trimestre + ", 2026, 100, "
                + (facture == null ? "NULL" : facture) + ")");
    }
}
