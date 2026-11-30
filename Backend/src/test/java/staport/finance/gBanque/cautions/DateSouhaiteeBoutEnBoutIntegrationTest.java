package staport.finance.gBanque.cautions;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.Cookie;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import staport.finance.gBanque.AbstractIntegrationTest;
import staport.finance.gBanque.auth.services.AuthCookieService;
import staport.finance.gBanque.demandesCaution.config.services.JoursNonOuvresService;
import staport.finance.gBanque.demandesCaution.services.DateSouhaiteeRegle;
import staport.finance.gBanque.user.entities.User;
import staport.finance.gBanque.user.repositories.UserRepository;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Parcours de bout en bout de la date souhaitée (GBAN-80), par HTTP avec une session réelle : l'administrateur règle
 * le délai dans « Paramètres des cautions » → le serveur propose la date (écran de saisie) → l'import Excel la propose
 * pour une ligne sans date → une date le jour de l'ouverture est refusée → la demande se crée avec la date proposée →
 * le modèle Excel montre un exemple conforme à la règle.
 */
class DateSouhaiteeBoutEnBoutIntegrationTest extends AbstractIntegrationTest {

    private static final String PASSWORD = "MotDePasse-Test-1";
    private static final String XLSX = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
    private static final LocalDate ORIGINE_EXCEL = LocalDate.of(1899, 12, 30);

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper json;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private JoursNonOuvresService joursNonOuvres;
    @Autowired private UserRepository userRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private DateSouhaiteeRegle regle;

    private Cookie access;
    private Cookie xsrf;

    @BeforeEach
    void connexion() throws Exception {
        String username = "e2e-delai-" + UUID.randomUUID().toString().substring(0, 8);
        User user = new User(username, passwordEncoder.encode(PASSWORD), true);
        user.setSystemAdmin(true);
        userRepository.save(user);
        MvcResult login = mockMvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"" + username + "\",\"password\":\"" + PASSWORD + "\"}")).andReturn();
        access = login.getResponse().getCookie(AuthCookieService.ACCESS_COOKIE);
        xsrf = login.getResponse().getCookie("XSRF-TOKEN");
        assertThat(access).isNotNull();
        // jours fériés écartés (GBAN-82) : les dates attendues ne dépendent que des week-ends
        jdbc.update("UPDATE fete_feriee SET active = false");
        joursNonOuvres.reenregistrerAnnees();
    }

    @AfterEach
    void retablir() {
        jdbc.update("UPDATE demande_caution_parametres SET delai_jours_ouvres = 3 WHERE id = 1");
        jdbc.update("UPDATE fete_feriee SET active = true");
        joursNonOuvres.reenregistrerAnnees();
    }

    private MockHttpServletRequestBuilder securise(MockHttpServletRequestBuilder b) {
        return b.cookie(access, xsrf).header("X-XSRF-TOKEN", xsrf.getValue());
    }

    private JsonNode lire(MvcResult resultat) throws Exception {
        return json.readTree(resultat.getResponse().getContentAsString());
    }

    private static LocalDate lundiLointain() {
        LocalDate date = LocalDate.now().plusWeeks(3);
        while (date.getDayOfWeek() != DayOfWeek.MONDAY) date = date.plusDays(1);
        return date;
    }

    /** Fichier Excel de 7 colonnes (sans date souhaitée), dates en numéro de série comme Excel les enregistre. */
    private byte[] fichier(String reference, LocalDate ouverture) throws Exception {
        Object[][] lignes = {
                {"AO N°", "Objet", "Ville d'exécution", "Montant de la Caution", "Date d'ouverture", "Maître d'Ouvrage", "Budget"},
                {reference, "Voirie de test", "Meknès", 42000, ChronoUnit.DAYS.between(ORIGINE_EXCEL, ouverture), "Commune de Meknès", 2400000}};
        try (Workbook wb = new XSSFWorkbook(); ByteArrayOutputStream sortie = new ByteArrayOutputStream()) {
            Sheet feuille = wb.createSheet("Demandes");
            for (int i = 0; i < lignes.length; i++) {
                Row row = feuille.createRow(i);
                for (int j = 0; j < lignes[i].length; j++) {
                    if (lignes[i][j] instanceof Number n) row.createCell(j).setCellValue(n.doubleValue());
                    else row.createCell(j).setCellValue(lignes[i][j].toString());
                }
            }
            wb.write(sortie);
            return sortie.toByteArray();
        }
    }

    private Map<String, Object> demande(String reference, LocalDate souhaitee, LocalDate ouverture) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("referenceContexte", reference);
        m.put("nomMarche", "Voirie de test");
        m.put("montantMarche", 2400000);
        m.put("typeCaution", "PROVISOIRE");
        m.put("montantCaution", 42000);
        m.put("maitreOuvrage", "Commune de Meknès");
        m.put("dateSouhaitee", souhaitee.toString());
        m.put("villeExecution", "Meknès");
        m.put("dateOuverture", ouverture.toString());
        m.put("marcheId", null);
        m.put("modeleCaution", "STANDARD");
        m.put("modeDepot", "PHYSIQUE");
        return m;
    }

    @Test
    @DisplayName("Bout en bout : délai réglé par l'administrateur, date proposée à la saisie et à l'import, date le jour de l'ouverture refusée, modèle Excel conforme")
    void parcoursDateSouhaitee() throws Exception {
        LocalDate lundi = lundiLointain();
        String reference = "E2E-DELAI-" + UUID.randomUUID().toString().substring(0, 6);

        // 1. Paramètres des cautions : délai hors bornes refusé avec un message clair, puis 4 jours ouvrés enregistrés.
        mockMvc.perform(securise(put("/demandes-caution/parametres/delai").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"delaiJoursOuvres\":31}")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("30 jours ouvrés")));
        mockMvc.perform(securise(put("/demandes-caution/parametres/delai").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"delaiJoursOuvres\":4}")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.delaiJoursOuvres").value(4));
        mockMvc.perform(get("/demandes-caution/parametres").cookie(access))
                .andExpect(status().isOk()).andExpect(jsonPath("$.delaiJoursOuvres").value(4))
                .andExpect(jsonPath("$.dateModification").exists());

        // 2. Saisie d'une demande : le serveur propose lundi − 4 jours ouvrés = mardi de la semaine précédente.
        LocalDate attendue = lundi.minusDays(6);
        mockMvc.perform(get("/demandes-caution/date-souhaitee-proposee").param("dateOuverture", lundi.toString()).cookie(access))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dateSouhaitee").value(attendue.toString()))
                .andExpect(jsonPath("$.urgente").value(false))
                .andExpect(jsonPath("$.delaiJoursOuvres").value(4));
        mockMvc.perform(get("/demandes-caution/date-souhaitee-proposee").param("dateOuverture", LocalDate.now().plusDays(1).toString())
                        .cookie(access))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dateSouhaitee").value(LocalDate.now().toString()))
                .andExpect(jsonPath("$.urgente").value(true));

        // 3. Import Excel sans date souhaitée : la même date est proposée, avec la règle en clair.
        JsonNode ligne = lire(mockMvc.perform(securise(multipart("/demandes-caution/lot/analyse")
                        .file(new MockMultipartFile("fichier", "ao.xlsx", XLSX, fichier(reference, lundi)))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lignes[0].dateSouhaitee").value(attendue.toString()))
                .andExpect(jsonPath("$.lignes[0].corrections[0]").value("Date souhaitée proposée : 4 jours ouvrés avant l'ouverture."))
                .andExpect(jsonPath("$.lignes[0].anomalies.length()").value(0))
                .andReturn()).get("lignes").get(0);

        // 4. Une date souhaitée le jour de l'ouverture est refusée, au contrôle du lot comme à la création.
        mockMvc.perform(securise(post("/demandes-caution/lot/controle").contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsBytes(List.of(Map.of("demande", demande(reference, lundi, lundi), "exempleJoint", false))))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].erreurs[0]").value("La date souhaitée doit être antérieure à la date d'ouverture"));
        mockMvc.perform(securise(multipart("/demandes-caution").file(new MockMultipartFile("demande", "",
                        MediaType.APPLICATION_JSON_VALUE, json.writeValueAsBytes(demande(reference, lundi, lundi))))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("antérieure à la date d'ouverture")));

        // 5. La demande se crée avec la date proposée par l'import.
        LocalDate proposee = LocalDate.parse(ligne.get("dateSouhaitee").asText());
        mockMvc.perform(securise(multipart("/demandes-caution/lot").file(new MockMultipartFile("demandes", "",
                        MediaType.APPLICATION_JSON_VALUE, json.writeValueAsBytes(List.of(demande(reference, proposee, lundi)))))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$[0].dateSouhaitee").value(attendue.toString()));
        assertThat(jdbc.queryForObject("SELECT date_souhaitee FROM demande_caution WHERE reference_contexte = ?",
                LocalDate.class, reference)).isEqualTo(attendue);

        // 6. Le modèle Excel montre un exemple conforme à la règle (ouverture dans 30 jours, délai en vigueur).
        byte[] modele = mockMvc.perform(get("/demandes-caution/lot/modele").cookie(access))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray();
        try (Workbook wb = WorkbookFactory.create(new ByteArrayInputStream(modele))) {
            Row exemple = wb.getSheet("Demandes").getRow(1);
            LocalDate ouvertureExemple = exemple.getCell(4).getDateCellValue().toInstant().atZone(ZoneId.systemDefault()).toLocalDate();
            LocalDate souhaiteeExemple = exemple.getCell(7).getDateCellValue().toInstant().atZone(ZoneId.systemDefault()).toLocalDate();
            assertThat(souhaiteeExemple).isEqualTo(regle.proposer(ouvertureExemple).dateSouhaitee());
            assertThat(souhaiteeExemple).isBefore(ouvertureExemple);
        }
    }
}
