package staport.finance.gBanque.moyensDePaiements;

import com.lowagie.text.pdf.PdfReader;
import com.lowagie.text.pdf.parser.PdfTextExtractor;
import jakarta.servlet.http.Cookie;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import staport.finance.gBanque.AbstractIntegrationTest;
import staport.finance.gBanque.SqlFixtures;
import staport.finance.gBanque.auth.services.AuthCookieService;
import staport.finance.gBanque.user.entities.User;
import staport.finance.gBanque.user.repositories.UserRepository;

import java.io.ByteArrayInputStream;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Export PDF / Excel des moyens de paiement avec choix des colonnes : les filtres de la liste s'appliquent à toutes les
 * lignes (sans pagination), seules les colonnes demandées sont exportées, et le format suit l'adresse appelée.
 */
class ExportMoyensPaiementIntegrationTest extends AbstractIntegrationTest {

    private static final String PASSWORD = "MotDePasse-Test-1";
    private static final String EXCEL = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";

    @Autowired private MockMvc mockMvc;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private UserRepository userRepository;
    @Autowired private PasswordEncoder passwordEncoder;

    private String nomBanque;
    private long banqueId;

    @BeforeEach
    void preparerDonnees() {
        nomBanque = "BANQUE EXPORT MP " + UUID.randomUUID().toString().substring(0, 6);
        banqueId = SqlFixtures.insererLigne(jdbc, "banque", Map.of("nom", nomBanque, "devise", "MAD"));
        cheque("CHQ-A", "ENCAISSEMENT", "ENCOURS", "1000.50", "2026-11-03");
        cheque("CHQ-B", "ENCAISSEMENT", "REGLE", "200.00", "2026-11-04");
        cheque("CHQ-C", "ENCAISSEMENT", "ENCOURS", "99.50", "2026-11-05");
        cheque("CHQ-D", "DECAISSEMENT", "ENCOURS", "5000.00", "2026-11-06");
    }

    @Test
    @DisplayName("Excel des chèques d'encaissement : filtres de la liste, toutes les lignes, colonnes choisies dans l'ordre de la liste")
    void excelChequesFiltresEtColonnes() throws Exception {
        MvcResult res = mockMvc.perform(get("/cheques/encaissements/export/excel").cookie(admin())
                        .param("nomBanque", nomBanque).param("statut", "ENCOURS")
                        .param("colonnes", "statut", "montant", "numero", "inconnue"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", EXCEL))
                .andReturn();
        assertThat(res.getResponse().getHeader("Content-Disposition")).contains("cheques_encaissements_").contains(".xlsx");

        try (Workbook wb = new XSSFWorkbook(new ByteArrayInputStream(res.getResponse().getContentAsByteArray()))) {
            Sheet sheet = wb.getSheetAt(0);
            assertThat(sheet.getRow(1).getCell(0).getStringCellValue())
                    .contains("2 chèque(s)").contains("Banque : " + nomBanque).contains("Statut : En cours");
            Row entete = sheet.getRow(3);
            assertThat(entete.getLastCellNum()).isEqualTo((short) 3);
            assertThat(entete.getCell(0).getStringCellValue()).isEqualTo("N° Chèque");
            assertThat(entete.getCell(1).getStringCellValue()).isEqualTo("Montant (MAD)");
            assertThat(entete.getCell(2).getStringCellValue()).isEqualTo("Statut");

            // Tri par date d'émission décroissante : CHQ-C (05/11) puis CHQ-A (03/11) ; CHQ-B réglé est filtré.
            assertThat(sheet.getRow(4).getCell(0).getStringCellValue()).isEqualTo("CHQ-C");
            assertThat(sheet.getRow(5).getCell(0).getStringCellValue()).isEqualTo("CHQ-A");
            assertThat(sheet.getRow(5).getCell(2).getStringCellValue()).isEqualTo("En cours");
            Row total = sheet.getRow(6);
            assertThat(total.getCell(0).getStringCellValue()).isEqualTo("TOTAL — 2 chèque(s)");
            assertThat(total.getCell(1).getNumericCellValue()).isEqualTo(1100d);
        }
    }

    @Test
    @DisplayName("PDF des chèques : sans colonnes demandées, toutes les colonnes sont exportées")
    void pdfChequesToutesLesColonnes() throws Exception {
        MvcResult res = mockMvc.perform(get("/cheques/decaissements/export/pdf").cookie(admin()).param("nomBanque", nomBanque))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", MediaType.APPLICATION_PDF_VALUE))
                .andReturn();

        String texte = texte(res.getResponse().getContentAsByteArray());
        assertThat(texte).contains("État des Chèques de Décaissement", "N° Chèque", "Statut", "Observation",
                "CHQ-D", "TOTAL — 1 chèque(s)").doesNotContain("CHQ-A");
    }

    @Test
    @DisplayName("Recap Encaissement : export Excel filtré par banque, colonne « tiers » libellée Émetteur")
    void excelRecapEncaissement() throws Exception {
        MvcResult res = mockMvc.perform(get("/recap-moyens-paiement/encaissement/export/excel").cookie(admin())
                        .param("banqueId", String.valueOf(banqueId)).param("colonnes", "source", "tiers", "montant"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", EXCEL))
                .andReturn();

        try (Workbook wb = new XSSFWorkbook(new ByteArrayInputStream(res.getResponse().getContentAsByteArray()))) {
            Sheet sheet = wb.getSheetAt(0);
            assertThat(sheet.getRow(1).getCell(0).getStringCellValue()).contains("3 ligne(s)").contains("Banque : " + nomBanque);
            assertThat(sheet.getRow(3).getCell(1).getStringCellValue()).isEqualTo("Émetteur");
            assertThat(sheet.getRow(4).getCell(0).getStringCellValue()).isEqualTo("Chèque");
            assertThat(sheet.getRow(7).getCell(2).getNumericCellValue()).isEqualTo(1300d);
        }
    }

    @Test
    @DisplayName("Les exports restent réservés aux utilisateurs connectés")
    void exportsRefusesSansConnexion() throws Exception {
        for (String url : new String[]{"/cheques/encaissements/export/excel", "/lcns/escomptes/export/excel",
                "/virements/decaissements/export/excel", "/virements-internationaux/export/excel",
                "/misesADisposition/decaissements/export/excel", "/recap-moyens-paiement/decaissement/export/excel",
                "/prelevements/export/excel", "/transactions/history/export/excel",
                "/recapitulatif/banque/" + banqueId + "/export/excel"}) {
            int code = mockMvc.perform(get(url)).andReturn().getResponse().getStatus();
            assertThat(code).as(url).isIn(401, 403);
        }
    }

    @Test
    @DisplayName("Chaque liste concernée répond en PDF et en Excel")
    void chaqueListeRepondDansLesDeuxFormats() throws Exception {
        Cookie admin = admin();
        for (String base : new String[]{"/lcns/encaissements", "/lcns/escomptes", "/lcns/decaissements",
                "/virements/encaissements", "/virements/decaissements", "/virements-internationaux",
                "/misesADisposition/decaissements", "/recap-moyens-paiement/decaissement", "/prelevements",
                "/transactions/history", "/recapitulatif/banque/" + banqueId}) {
            mockMvc.perform(get(base + "/export/pdf").cookie(admin).param("colonnes", "montant"))
                    .andExpect(status().isOk())
                    .andExpect(header().string("Content-Type", MediaType.APPLICATION_PDF_VALUE));
            mockMvc.perform(get(base + "/export/excel").cookie(admin))
                    .andExpect(status().isOk())
                    .andExpect(header().string("Content-Type", EXCEL));
        }
    }

    private void cheque(String numero, String type, String statut, String montant, String dateEmission) {
        SqlFixtures.insererLigne(jdbc, "cheques", Map.of(
                "numero", numero, "type", type, "statut", statut, "montant", new java.math.BigDecimal(montant),
                "date_emission", java.sql.Date.valueOf(dateEmission), "banque_id", banqueId,
                "emetteur", "Client " + numero, "beneficiaire", "STAPORT"));
    }

    private static String texte(byte[] pdf) throws Exception {
        PdfReader reader = new PdfReader(pdf);
        try {
            StringBuilder sb = new StringBuilder();
            for (int i = 1; i <= reader.getNumberOfPages(); i++) {
                sb.append(new PdfTextExtractor(reader).getTextFromPage(i));
            }
            return sb.toString();
        } finally {
            reader.close();
        }
    }

    private Cookie admin() throws Exception {
        String username = "it-" + UUID.randomUUID().toString().substring(0, 8);
        User user = new User(username, passwordEncoder.encode(PASSWORD), true);
        user.setSystemAdmin(true);
        userRepository.save(user);
        return mockMvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"" + PASSWORD + "\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getCookie(AuthCookieService.ACCESS_COOKIE);
    }
}
