package staport.finance.gBanque.marches;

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
import java.math.BigDecimal;
import java.sql.Date;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Export PDF / Excel avec choix des colonnes des listes des marchés, décomptes, préfinancements, droits constatés et
 * factoring : filtres de la liste sur toutes les lignes, colonnes demandées seulement, format selon l'adresse appelée ;
 * les opérations rattachées à un marché sont regroupées par marché actif (bandeau, sous-total), et seul l'export
 * global des dossiers des marchés reste à côté.
 */
class ExportOperationsMarcheIntegrationTest extends AbstractIntegrationTest {

    private static final String PASSWORD = "MotDePasse-Test-1";
    private static final String EXCEL = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";

    @Autowired private MockMvc mockMvc;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private UserRepository userRepository;
    @Autowired private PasswordEncoder passwordEncoder;

    private String numeroMarche;
    private String nomMarche;
    private long banqueId;
    private long marcheId;

    @BeforeEach
    void preparerDonnees() {
        String suffixe = UUID.randomUUID().toString().substring(0, 6);
        banqueId = SqlFixtures.insererLigne(jdbc, "banque", Map.of("nom", "BANQUE EXPORT MARCHE " + suffixe, "devise", "MAD"));
        numeroMarche = "EXP-" + suffixe;
        nomMarche = "Marché export " + suffixe;
        marcheId = SqlFixtures.insererLigne(jdbc, "marches", Map.of("numero", numeroMarche, "nom", nomMarche,
                "maitre_douvrage", "Commune test", "montant", new BigDecimal("900000.00"), "banque_id", banqueId, "actif", true,
                "created_at", Date.valueOf("2026-06-01")));
        operation("prefinancement", "DEBLOCAGE", "PAYE", "1000.50", "2026-11-03", null);
        operation("prefinancement", "REMBOURSEMENT", "PREVU", "200.00", "2026-11-04", null);
        operation("prefinancement", "DEBLOCAGE", "PAYE", "99.50", "2026-11-05", null);
        operation("droit_constate", "DEBLOCAGE", "PREVU", "300.00", "2026-11-03", banqueId);
        operation("factoring", "REMBOURSEMENT", "PREVU", "400.00", "2026-11-03", null);
        SqlFixtures.insererLigne(jdbc, "decompte", Map.of("marche_id", marcheId, "banque_encaissement_id", banqueId,
                "status", "PREVU", "montant", new BigDecimal("5000.00"), "observation", "Décompte n°1",
                "libelle", "Décompte n°1", "date_emission", Date.valueOf("2026-11-06")));
    }

    @Test
    @DisplayName("Excel des préfinancements : filtres de la liste, toutes les lignes, colonnes choisies dans l'ordre de la liste")
    void excelPrefinancementsFiltresEtColonnes() throws Exception {
        MvcResult res = mockMvc.perform(get("/prefinancements/export/excel").cookie(admin())
                        .param("marcheId", String.valueOf(marcheId)).param("status", "PAYE")
                        .param("colonnes", "statut", "type", "montant", "marche", "inconnue"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", EXCEL))
                .andReturn();
        assertThat(res.getResponse().getHeader("Content-Disposition")).contains("prefinancements_").contains(".xlsx");

        try (Workbook wb = new XSSFWorkbook(new ByteArrayInputStream(res.getResponse().getContentAsByteArray()))) {
            // Une feuille par marché, nommée d'après son numéro.
            assertThat(wb.getNumberOfSheets()).isEqualTo(1);
            Sheet sheet = wb.getSheetAt(0);
            assertThat(sheet.getSheetName()).isEqualTo(org.apache.poi.ss.util.WorkbookUtil.createSafeSheetName(numeroMarche, '-'));
            assertThat(sheet.getRow(1).getCell(0).getStringCellValue())
                    .contains("2 préfinancement(s)").contains("Marché : " + numeroMarche).contains("Statut : Payé");
            assertThat(sheet.getRow(2).getCell(0).getStringCellValue()).isEqualTo("Marché " + numeroMarche + " — " + nomMarche);
            Row entete = sheet.getRow(4);
            assertThat(entete.getLastCellNum()).isEqualTo((short) 4);
            assertThat(entete.getCell(0).getStringCellValue()).isEqualTo("Marché");
            assertThat(entete.getCell(1).getStringCellValue()).isEqualTo("Montant (MAD)");
            assertThat(entete.getCell(2).getStringCellValue()).isEqualTo("Type");
            assertThat(entete.getCell(3).getStringCellValue()).isEqualTo("Statut");

            // Date d'émission croissante (03/11 puis 05/11) ; le remboursement prévu est filtré.
            assertThat(sheet.getRow(5).getCell(1).getNumericCellValue()).isEqualTo(1000.5d);
            assertThat(sheet.getRow(5).getCell(2).getStringCellValue()).isEqualTo("Déblocage");
            assertThat(sheet.getRow(5).getCell(3).getStringCellValue()).isEqualTo("Payé");
            assertThat(sheet.getRow(6).getCell(1).getNumericCellValue()).isEqualTo(99.5d);
            Row total = sheet.getRow(7);
            assertThat(total.getCell(0).getStringCellValue()).isEqualTo("Total — 2 préfinancement(s)");
            assertThat(total.getCell(1).getNumericCellValue()).isEqualTo(1100d);
            assertThat(sheet.getRow(8)).as("pas de total général").isNull();
        }
    }

    @Test
    @DisplayName("PDF des décomptes : sans colonnes demandées, toutes les colonnes sont exportées")
    void pdfDecomptesToutesLesColonnes() throws Exception {
        MvcResult res = mockMvc.perform(get("/decomptes/export/pdf").cookie(admin()).param("marcheId", String.valueOf(marcheId)))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", MediaType.APPLICATION_PDF_VALUE))
                .andReturn();

        String texte = texte(res.getResponse().getContentAsByteArray());
        assertThat(texte).contains("État des Décomptes", "Banque d'encaissement", "Observation", "Statut",
                numeroMarche, "Décompte n°1", "Prévu", "Total — 1 décompte(s)");
        assertThat(texte).doesNotContain("TOTAL —").doesNotContain("Sous-total");
    }

    @Test
    @DisplayName("Regroupement par marché : marchés actifs seulement, du plus ancien créé au plus récent")
    void regroupementParMarcheActifDuPlusAncien() throws Exception {
        String suffixe = UUID.randomUUID().toString().substring(0, 6);
        long ancien = marche("ANC-" + suffixe, true, "2025-01-15");
        long inactif = marche("INA-" + suffixe, false, "2024-01-15");
        operationSur(ancien, "factoring", "DEBLOCAGE", "PREVU", "777.00", "2026-11-03");
        operationSur(inactif, "factoring", "DEBLOCAGE", "PREVU", "888.00", "2026-11-03");

        MvcResult res = mockMvc.perform(get("/factoring/export/pdf").cookie(admin()).param("banqueId", String.valueOf(banqueId)))
                .andExpect(status().isOk())
                .andReturn();

        String texte = texte(res.getResponse().getContentAsByteArray());
        assertThat(texte).doesNotContain("INA-" + suffixe).doesNotContain("888,00");
        assertThat(texte.indexOf("Marché ANC-" + suffixe)).isGreaterThanOrEqualTo(0)
                .isLessThan(texte.indexOf("Marché " + numeroMarche));
        assertThat(texte).contains("Total — 1 factoring(s)").doesNotContain("TOTAL —").doesNotContain("Sous-total");
        assertThat(texte.indexOf("Total — 1 factoring(s)")).as("un total par marché")
                .isLessThan(texte.lastIndexOf("Total — 1 factoring(s)"));
    }

    @Test
    @DisplayName("Excel des marchés filtré par numéro, statut Actif")
    void excelMarchesFiltreParNumero() throws Exception {
        MvcResult res = mockMvc.perform(get("/marches/export/excel").cookie(admin())
                        .param("numero", numeroMarche).param("colonnes", "numero", "maitreDouvrage", "statut"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", EXCEL))
                .andReturn();

        try (Workbook wb = new XSSFWorkbook(new ByteArrayInputStream(res.getResponse().getContentAsByteArray()))) {
            Sheet sheet = wb.getSheetAt(0);
            assertThat(sheet.getRow(1).getCell(0).getStringCellValue()).contains("1 marché(s)");
            assertThat(sheet.getRow(3).getCell(1).getStringCellValue()).isEqualTo("Maître d'ouvrage");
            assertThat(sheet.getRow(4).getCell(0).getStringCellValue()).isEqualTo(numeroMarche);
            assertThat(sheet.getRow(4).getCell(2).getStringCellValue()).isEqualTo("Actif");
        }
    }

    @Test
    @DisplayName("Chaque liste répond en PDF et en Excel ; seul l'export global des marchés reste")
    void chaqueListeRepondDansLesDeuxFormats() throws Exception {
        Cookie admin = admin();
        for (String base : new String[]{"/marches", "/decomptes", "/prefinancements", "/droitsConstate", "/factoring"}) {
            mockMvc.perform(get(base + "/export/pdf").cookie(admin).param("colonnes", "montant"))
                    .andExpect(status().isOk())
                    .andExpect(header().string("Content-Type", MediaType.APPLICATION_PDF_VALUE));
            mockMvc.perform(get(base + "/export/excel").cookie(admin))
                    .andExpect(status().isOk())
                    .andExpect(header().string("Content-Type", EXCEL));
        }
        mockMvc.perform(get("/marches/export/pdf/global").cookie(admin))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", MediaType.APPLICATION_PDF_VALUE));
        for (String retire : new String[]{"/prefinancements/export/pdf/global", "/droitsConstate/export/pdf/global",
                "/factoring/export/pdf/global"}) {
            int code = mockMvc.perform(get(retire).cookie(admin)).andReturn().getResponse().getStatus();
            assertThat(code).as(retire).isNotEqualTo(200);
        }
    }

    @Test
    @DisplayName("Les exports restent réservés aux utilisateurs connectés")
    void exportsRefusesSansConnexion() throws Exception {
        for (String base : new String[]{"/marches", "/decomptes", "/prefinancements", "/droitsConstate", "/factoring"}) {
            for (String format : new String[]{"/export/pdf", "/export/excel"}) {
                int code = mockMvc.perform(get(base + format)).andReturn().getResponse().getStatus();
                assertThat(code).as(base + format).isIn(401, 403);
            }
        }
    }

    private long marche(String numero, boolean actif, String creeLe) {
        return SqlFixtures.insererLigne(jdbc, "marches", Map.of("numero", numero, "nom", "Marché " + numero,
                "maitre_douvrage", "Commune test", "montant", new BigDecimal("1000.00"), "banque_id", banqueId,
                "actif", actif, "created_at", Date.valueOf(creeLe)));
    }

    private void operationSur(long marche, String table, String type, String statut, String montant, String dateEmission) {
        SqlFixtures.insererLigne(jdbc, table, Map.of("marche_id", marche, "type", type, "status", statut,
                "montant", new BigDecimal(montant), "date_emission", Date.valueOf(dateEmission), "libelle", table));
    }

    private void operation(String table, String type, String statut, String montant, String dateEmission, Long banqueId) {
        Map<String, Object> valeurs = new java.util.HashMap<>(Map.of("marche_id", marcheId, "type", type, "status", statut,
                "montant", new BigDecimal(montant), "date_emission", Date.valueOf(dateEmission),
                "observation", "Obs " + table, "libelle", table));
        if (banqueId != null) valeurs.put("banque_id", banqueId);
        SqlFixtures.insererLigne(jdbc, table, valeurs);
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
