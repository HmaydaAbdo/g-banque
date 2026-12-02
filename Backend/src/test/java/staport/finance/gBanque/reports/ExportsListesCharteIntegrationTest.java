package staport.finance.gBanque.reports;

import jakarta.servlet.http.Cookie;
import org.apache.poi.xssf.usermodel.XSSFSheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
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
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Toutes les listes migrées vers le moteur d'export commun (charte noir et blanc) répondent en PDF et en Excel, avec
 * le choix des colonnes ; l'Excel a la mise en page de la charte (en-tête figée, filtres, colonnes bornées).
 */
class ExportsListesCharteIntegrationTest extends AbstractIntegrationTest {

    private static final String PASSWORD = "MotDePasse-Test-1";
    private static final String EXCEL = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";

    /** Adresse de base de chaque liste (sans « /pdf » ni « /excel ») et une colonne de son catalogue. */
    private static final Map<String, String> LISTES = Map.ofEntries(
            Map.entry("/impayees/export", "montant"),
            Map.entry("/impots-taxes/export", "montant"),
            Map.entry("/operation-errone/export", "montant"),
            Map.entry("/provision/export", "montant"),
            Map.entry("/restitutions/export", "montant"),
            Map.entry("/frais-bancaire/export", "montant"),
            Map.entry("/commissions/export", "montant"),
            Map.entry("/OrganismesLeasing/export", "nom"),
            Map.entry("/contrats-cadres/export", "plafond"),
            Map.entry("/natures-lignes-fonctionnelles/export", "code"),
            Map.entry("/agios/export", "montantFacture"),
            Map.entry("/credits-cmt/actifs/export", "nominal"),
            Map.entry("/credits-cmt/en-attente-de-main-levees/export", "nominal"),
            Map.entry("/credits-cmt/archives/export", "nominal"),
            Map.entry("/lignes-fonctionnelles/export", "plafond"),
            Map.entry("/lignes-fonctionnelles-specifiques/export", "plafond"),
            Map.entry("/contratsLeasing/actifs/export", "endettement"),
            Map.entry("/contratsLeasing/en-attente-main-levee/export", "endettement"),
            Map.entry("/contratsLeasing/inactifs/export", "endettement"),
            Map.entry("/credits-spot/export", "plafond"),
            Map.entry("/deblocages-credit-spot/export", "montant"),
            Map.entry("/remboursements-credit-spot/export", "montant"));

    @Autowired private MockMvc mockMvc;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private UserRepository userRepository;
    @Autowired private PasswordEncoder passwordEncoder;

    @Test
    @DisplayName("Chaque liste migrée répond en PDF et en Excel, colonnes choisies comprises")
    void chaqueListeRepondDansLesDeuxFormats() throws Exception {
        Cookie admin = admin();
        for (Map.Entry<String, String> liste : LISTES.entrySet()) {
            mockMvc.perform(get(liste.getKey() + "/pdf").cookie(admin).param("colonnes", liste.getValue()))
                    .andExpect(status().isOk())
                    .andExpect(header().string("Content-Type", MediaType.APPLICATION_PDF_VALUE));
            MvcResult excel = mockMvc.perform(get(liste.getKey() + "/excel").cookie(admin))
                    .andExpect(status().isOk())
                    .andExpect(header().string("Content-Type", EXCEL))
                    .andReturn();
            try (XSSFWorkbook wb = new XSSFWorkbook(new ByteArrayInputStream(excel.getResponse().getContentAsByteArray()))) {
                XSSFSheet sheet = wb.getSheetAt(0);
                assertThat(sheet.getPaneInformation()).as(liste.getKey() + " : en-tête figée").isNotNull();
                assertThat(sheet.getPaneInformation().getHorizontalSplitPosition()).as(liste.getKey()).isEqualTo((short) 4);
            }
        }
    }

    @Test
    @DisplayName("Transactions d'une banque et Excel des cautions : même moteur, mêmes garanties")
    void transactionsEtCautions() throws Exception {
        Cookie admin = admin();
        long banqueId = SqlFixtures.insererLigne(jdbc, "banque",
                Map.of("nom", "BANQUE EXPORT CHARTE " + UUID.randomUUID().toString().substring(0, 6), "devise", "MAD"));
        for (String format : List.of("pdf", "excel")) {
            mockMvc.perform(get("/transactions/" + banqueId + "/transactions/export/" + format).cookie(admin).param("colonnes", "debit", "credit"))
                    .andExpect(status().isOk());
        }
        MvcResult cautions = mockMvc.perform(get("/cautions/export/excel").cookie(admin).param("colonnes", "numeroCaution", "montant", "statut"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", EXCEL))
                .andReturn();
        try (XSSFWorkbook wb = new XSSFWorkbook(new ByteArrayInputStream(cautions.getResponse().getContentAsByteArray()))) {
            XSSFSheet sheet = wb.getSheetAt(0);
            assertThat(sheet.getRow(3).getCell(0).getStringCellValue()).isEqualTo("N° caution");
            assertThat(sheet.getRow(3).getLastCellNum()).isEqualTo((short) 3);
        }
    }

    @Test
    @DisplayName("Les exports restent réservés aux utilisateurs connectés")
    void exportsRefusesSansConnexion() throws Exception {
        for (String base : LISTES.keySet()) {
            for (String format : List.of("/pdf", "/excel")) {
                int code = mockMvc.perform(get(base + format)).andReturn().getResponse().getStatus();
                assertThat(code).as(base + format).isIn(401, 403);
            }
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
