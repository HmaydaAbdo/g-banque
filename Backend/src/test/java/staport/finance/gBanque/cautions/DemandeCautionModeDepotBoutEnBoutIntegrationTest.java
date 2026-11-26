package staport.finance.gBanque.cautions;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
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
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import staport.finance.gBanque.AbstractIntegrationTest;
import staport.finance.gBanque.auth.services.AuthCookieService;
import staport.finance.gBanque.user.entities.User;
import staport.finance.gBanque.user.repositories.UserRepository;

import java.io.ByteArrayOutputStream;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Parcours de bout en bout du mode de dépôt (GBAN-73), par HTTP avec une session réelle, comme l'écran l'enchaîne :
 * fichier Excel → analyse → contrôle (mode absent signalé ligne par ligne) → création du lot avec un mode par
 * ligne → relecture (fiche, liste, base) → modification → document PDF unitaire et groupé.
 */
class DemandeCautionModeDepotBoutEnBoutIntegrationTest extends AbstractIntegrationTest {

    private static final String PASSWORD = "MotDePasse-Test-1";
    private static final String XLSX = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
    private static final LocalDate ORIGINE_EXCEL = LocalDate.of(1899, 12, 30);

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper json;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private UserRepository userRepository;
    @Autowired private PasswordEncoder passwordEncoder;

    private Cookie access;
    private Cookie xsrf;

    @BeforeEach
    void connexion() throws Exception {
        String username = "e2e-depot-" + UUID.randomUUID().toString().substring(0, 8);
        User user = new User(username, passwordEncoder.encode(PASSWORD), true);
        user.setSystemAdmin(true);
        userRepository.save(user);
        MvcResult login = mockMvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"" + username + "\",\"password\":\"" + PASSWORD + "\"}")).andReturn();
        access = login.getResponse().getCookie(AuthCookieService.ACCESS_COOKIE);
        xsrf = login.getResponse().getCookie("XSRF-TOKEN");
        assertThat(access).isNotNull();
    }

    private MockHttpServletRequestBuilder securise(MockHttpServletRequestBuilder b) {
        return b.cookie(access, xsrf).header("X-XSRF-TOKEN", xsrf.getValue());
    }

    private JsonNode lire(MvcResult resultat) throws Exception {
        return json.readTree(resultat.getResponse().getContentAsString());
    }

    /** Fichier Excel de Finance : colonnes lues par position, dates en numéro de série comme Excel les enregistre. */
    private byte[] fichier(String prefixe) throws Exception {
        long ouverture = ChronoUnit.DAYS.between(ORIGINE_EXCEL, LocalDate.now().plusDays(20));
        Object[][] lignes = {
                {"AO N°", "Objet", "Ville d'exécution", "Montant de la Caution", "Date d'ouverture", "Maître d'Ouvrage", "Budget"},
                {prefixe + "1", "Assainissement de test", "Fès", 30000, ouverture, "ONEE Fès", 1800000},
                {prefixe + "2", "Pont de test", "Agadir", 55000, ouverture, "DPETL Agadir", 3200000}};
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

    /** Ce que l'étape « Compléter » envoie pour une ligne analysée : le fichier, la nature imposée (provisoire, GBAN-74), le modèle et le mode choisis. */
    private Map<String, Object> versDemande(JsonNode ligne, String modeDepot) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("referenceContexte", ligne.get("numeroAppelOffres").asText());
        m.put("nomMarche", ligne.get("objet").asText());
        m.put("montantMarche", ligne.get("budget").decimalValue());
        m.put("typeCaution", "PROVISOIRE");
        m.put("montantCaution", ligne.get("montantDemande").decimalValue());
        m.put("maitreOuvrage", ligne.get("maitreOuvrage").asText());
        m.put("dateSouhaitee", LocalDate.now().plusDays(10).toString());
        m.put("villeExecution", ligne.get("villeExecution").asText());
        m.put("dateOuverture", ligne.get("dateOuverture").asText());
        m.put("marcheId", null);
        m.put("modeleCaution", "STANDARD");
        m.put("modeDepot", modeDepot);
        return m;
    }

    private String textePdf(long dossier) throws Exception {
        byte[] pdf = mockMvc.perform(get("/dossiers-signature/" + dossier + "/document").cookie(access))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray();
        PdfReader lecteur = new PdfReader(pdf);
        PdfTextExtractor extracteur = new PdfTextExtractor(lecteur);
        StringBuilder texte = new StringBuilder();
        for (int page = 1; page <= lecteur.getNumberOfPages(); page++) {
            texte.append(extracteur.getTextFromPage(page)).append(' ');
        }
        lecteur.close();
        return texte.toString();
    }

    private long ouvrirDossier(Long... ids) throws Exception {
        return lire(mockMvc.perform(securise(post("/dossiers-signature").contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("demandeIds", List.of(ids))))))
                .andExpect(status().isCreated()).andReturn()).get("id").asLong();
    }

    @Test
    @DisplayName("Bout en bout : import Excel, mode exigé ligne par ligne, lot créé avec un mode par ligne, relu, modifié et imprimé dans les PDF")
    void parcoursModeDepot() throws Exception {
        String prefixe = "E2E-DEPOT-" + UUID.randomUUID().toString().substring(0, 6) + "-";

        // 1. Analyse du fichier : le mode de dépôt n'est pas une colonne du fichier, il reste à choisir.
        JsonNode analyse = lire(mockMvc.perform(securise(multipart("/demandes-caution/lot/analyse")
                        .file(new MockMultipartFile("fichier", "lot.xlsx", XLSX, fichier(prefixe)))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.lignes.length()").value(2)).andReturn());
        JsonNode ligne1 = analyse.get("lignes").get(0);
        JsonNode ligne2 = analyse.get("lignes").get(1);

        // 2. Contrôle sans mode : chaque ligne est signalée, rien n'est enregistré.
        List<Map<String, Object>> sansMode = new ArrayList<>();
        for (JsonNode ligne : List.of(ligne1, ligne2)) {
            sansMode.add(Map.of("demande", versDemande(ligne, null), "exempleJoint", false));
        }
        mockMvc.perform(securise(post("/demandes-caution/lot/controle").contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsBytes(sansMode))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].erreurs[0]").value(containsString("mode de dépôt")))
                .andExpect(jsonPath("$[1].erreurs[0]").value(containsString("mode de dépôt")));
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM demande_caution WHERE reference_contexte LIKE ?",
                Integer.class, prefixe + "%")).isZero();

        // 3. Création du lot avec un mode différent par ligne.
        List<Map<String, Object>> lot = List.of(versDemande(ligne1, "ELECTRONIQUE"), versDemande(ligne2, "PHYSIQUE"));
        JsonNode crees = lire(mockMvc.perform(securise(multipart("/demandes-caution/lot")
                        .file(new MockMultipartFile("demandes", "", MediaType.APPLICATION_JSON_VALUE, json.writeValueAsBytes(lot)))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$[0].modeDepot").value("ELECTRONIQUE"))
                .andExpect(jsonPath("$[1].modeDepot").value("PHYSIQUE"))
                .andReturn());
        long electronique = crees.get(0).get("id").asLong();
        long physique = crees.get(1).get("id").asLong();

        // 4. Relecture : fiche, liste filtrée et base portent le mode choisi.
        mockMvc.perform(get("/demandes-caution/" + electronique).cookie(access))
                .andExpect(status().isOk()).andExpect(jsonPath("$.modeDepot").value("ELECTRONIQUE"));
        mockMvc.perform(get("/demandes-caution").param("recherche", prefixe + "2").cookie(access))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].modeDepot").value("PHYSIQUE"));
        assertThat(jdbc.queryForObject("SELECT mode_depot FROM demande_caution WHERE id = ?", String.class, electronique))
                .isEqualTo("ELECTRONIQUE");

        // 5. PDF groupé : une colonne Dépôt avec le mode de chaque demande.
        assertThat(textePdf(ouvrirDossier(electronique, physique)))
                .contains("Dépôt", "Assainissement de testFèsProvisoire30 000,00", "Électronique",
                        "Pont de testAgadirProvisoire55 000,00", "Physique");

        // 6. Une demande modifiée avant regroupement change de mode, et son PDF unitaire le dit en clair.
        Map<String, Object> saisie = versDemande(ligne1, "ELECTRONIQUE");
        saisie.put("referenceContexte", prefixe + "3");
        long seule = lire(mockMvc.perform(securise(multipart(HttpMethod.POST, "/demandes-caution")
                        .file(new MockMultipartFile("demande", "", MediaType.APPLICATION_JSON_VALUE, json.writeValueAsBytes(saisie)))))
                .andExpect(status().isCreated()).andReturn()).get("id").asLong();
        saisie.put("modeDepot", "PHYSIQUE");
        mockMvc.perform(securise(multipart(HttpMethod.PUT, "/demandes-caution/" + seule)
                        .file(new MockMultipartFile("demande", "", MediaType.APPLICATION_JSON_VALUE, json.writeValueAsBytes(saisie)))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.modeDepot").value("PHYSIQUE"));
        assertThat(textePdf(ouvrirDossier(seule))).contains("Mode de dépôt", "Physique — dépôt à la banque");
    }
}
