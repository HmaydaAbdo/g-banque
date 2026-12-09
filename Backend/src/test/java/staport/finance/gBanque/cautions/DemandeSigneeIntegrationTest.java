package staport.finance.gBanque.cautions;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.Cookie;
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
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import staport.finance.gBanque.AbstractIntegrationTest;
import staport.finance.gBanque.auth.services.AuthCookieService;
import staport.finance.gBanque.user.entities.User;
import staport.finance.gBanque.user.repositories.UserRepository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Demande de caution remplie à la main puis scannée (GBAN-96), par HTTP avec de vraies sessions : pour une banque qui
 * refuse les demandes préremplies et une demande à modèle standard, Marchés ou Finance imprime le formulaire vierge,
 * joint le scan signé, et le courrier envoie ce scan à la place du modèle. Une demande à modèle spécifique, ou une banque
 * sans ce réglage, n'est pas concernée.
 */
class DemandeSigneeIntegrationTest extends AbstractIntegrationTest {

    private static final String PASSWORD = "MotDePasse-Test-1";
    private static final AtomicLong UNICITE = new AtomicLong(962_000);
    private static final byte[] VIERGE = {'%', 'P', 'D', 'F', '-', 'v', 'i', 'e', 'r', 'g', 'e'};
    private static final byte[] SCAN = {'%', 'P', 'D', 'F', '-', 's', 'c', 'a', 'n'};

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper json;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private UserRepository userRepository;
    @Autowired private PasswordEncoder passwordEncoder;

    private record Session(String username, Cookie access, Cookie xsrf) {
    }

    private Session agent;
    private Session dt;
    private Session daf;
    private Session finance;

    @BeforeEach
    void connexions() throws Exception {
        agent = session("MARCHES", "MEMBER");
        dt = session("MARCHES", "DIRECTOR");
        daf = session("Finance", "DIRECTOR");
        finance = session("Finance", "MEMBER");
    }

    private Session session(String departement, String role) throws Exception {
        String username = "signee-" + UUID.randomUUID().toString().substring(0, 8);
        long userId = userRepository.save(new User(username, passwordEncoder.encode(PASSWORD), true)).getId();
        jdbc.update("INSERT INTO department (created_at, name) VALUES (now(), ?) ON CONFLICT (name) DO NOTHING", departement);
        long departementId = jdbc.queryForObject("SELECT id FROM department WHERE name = ?", Long.class, departement);
        jdbc.update("INSERT INTO user_department_role (user_id, department_id, role_in_dept) VALUES (?, ?, ?)", userId, departementId, role);
        MvcResult login = mockMvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"" + username + "\",\"password\":\"" + PASSWORD + "\"}")).andReturn();
        Cookie access = login.getResponse().getCookie(AuthCookieService.ACCESS_COOKIE);
        assertThat(access).isNotNull();
        return new Session(username, access, login.getResponse().getCookie("XSRF-TOKEN"));
    }

    // ── Données ──────────────────────────────────────────────────────────────

    private long banque(boolean demandeManuscrite) {
        long n = UNICITE.incrementAndGet();
        long id = jdbc.queryForObject("INSERT INTO banque (date_creation, date_modification, numero_compte, agence, nom, address, devise, "
                + "logo_data, demande_manuscrite) VALUES (CURRENT_DATE, CURRENT_DATE, 'SG" + n + "', 'Agence', 'BANQUE SIGNEE" + n
                + "', 'Adresse', 'MAD', decode('00', 'hex'), " + demandeManuscrite + ") RETURNING id", Long.class);
        jdbc.update("INSERT INTO modele_standard_caution_banque (banque_id, nom_fichier, type_contenu, contenu, cree_par, created_at) "
                + "VALUES (?, 'formulaire-vierge.pdf', 'application/pdf', ?, 'test', now())", id, VIERGE);
        return id;
    }

    private Map<String, Object> demande(String modele) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("referenceContexte", "AO-SG-" + UNICITE.incrementAndGet());
        m.put("nomMarche", "Travaux de test");
        m.put("montantMarche", 44512054.80);
        m.put("fournisseur", null);
        m.put("typeCaution", "PROVISOIRE");
        m.put("montantCaution", new BigDecimal("300000"));
        m.put("maitreOuvrage", "DPETL");
        m.put("dateSouhaitee", LocalDate.now().plusDays(5).toString());
        m.put("villeExecution", "Meknès");
        m.put("dateOuverture", LocalDate.now().plusDays(7).toString());
        m.put("marcheId", null);
        m.put("modeleCaution", modele);
        m.put("modeDepot", "PHYSIQUE");
        return m;
    }

    private MockHttpServletRequestBuilder securise(Session s, MockHttpServletRequestBuilder b) {
        return b.cookie(s.access(), s.xsrf()).header("X-XSRF-TOKEN", s.xsrf().getValue());
    }

    private long creer(String modele) throws Exception {
        var b = multipart(HttpMethod.POST, "/demandes-caution");
        b.file(new MockMultipartFile("demande", "", MediaType.APPLICATION_JSON_VALUE, json.writeValueAsBytes(demande(modele))));
        if ("SPECIFIQUE".equals(modele)) {
            b.file(new MockMultipartFile("exempleModele", "exemple-beneficiaire.pdf", "application/pdf", "exemple".getBytes()));
        }
        MvcResult r = mockMvc.perform(securise(agent, b)).andExpect(status().isCreated()).andReturn();
        return json.readTree(r.getResponse().getContentAsString()).get("id").asLong();
    }

    private ResultActions poster(Session s, String chemin, Object corps) throws Exception {
        return mockMvc.perform(securise(s, post("/demandes-caution" + chemin).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(corps))));
    }

    /** Demande validée par la DT puis par la DAF avec la banque donnée : « À récupérer par secrétariat ». */
    private long validee(String modele, long banque) throws Exception {
        long id = creer(modele);
        poster(dt, "/validation-dt", Map.of("demandeIds", List.of(id))).andExpect(status().isOk());
        Map<String, Object> affectation = new LinkedHashMap<>();
        affectation.put("demandeId", id);
        affectation.put("banqueId", banque);
        poster(daf, "/validation-daf", Map.of("affectations", List.of(affectation))).andExpect(status().isOk());
        return id;
    }

    private ResultActions joindre(Session s, long id, String nom, byte[] contenu) throws Exception {
        var b = multipart(HttpMethod.POST, "/demandes-caution/" + id + "/demande-signee");
        b.file(new MockMultipartFile("fichier", nom, "application/octet-stream", contenu));
        return mockMvc.perform(securise(s, b));
    }

    private JsonNode lire(long id) throws Exception {
        return json.readTree(mockMvc.perform(get("/demandes-caution/" + id).cookie(agent.access())).andReturn()
                .getResponse().getContentAsString());
    }

    private void envoiDuCourrier(long demande, long banque) {
        jdbc.update("INSERT INTO envoi_email_banque (banque_id, destinataires, objet, envoye_par, envoye_le, demande_id) "
                + "VALUES (?, 'caution@banque.ma', 'Courrier', 'finance', now(), ?)", banque, demande);
    }

    // ── Parcours ─────────────────────────────────────────────────────────────

    @Test
    @DisplayName("Parcours : formulaire vierge imprimé par Marchés, scan joint puis remplacé par Finance, courrier avec le seul scan")
    void parcoursComplet() throws Exception {
        long banque = banque(true);
        long id = creer("STANDARD");

        // Avant la validation DAF, rien n'est proposé
        mockMvc.perform(get("/demandes-caution/" + id + "/formulaire-banque").cookie(agent.access())).andExpect(status().isBadRequest());
        poster(dt, "/validation-dt", Map.of("demandeIds", List.of(id))).andExpect(status().isOk());
        mockMvc.perform(get("/demandes-caution/" + id + "/formulaire-banque").cookie(agent.access())).andExpect(status().isBadRequest());

        Map<String, Object> affectation = new LinkedHashMap<>();
        affectation.put("demandeId", id);
        affectation.put("banqueId", banque);
        poster(daf, "/validation-daf", Map.of("affectations", List.of(affectation))).andExpect(status().isOk());
        assertThat(lire(id).get("demandeManuscrite").asBoolean()).isTrue();
        assertThat(lire(id).get("demandeSigneeNomFichier").isNull()).isTrue();

        // Formulaire vierge : le fichier du référentiel, octet pour octet, pour Marchés comme pour Finance
        byte[] telecharge = mockMvc.perform(get("/demandes-caution/" + id + "/formulaire-banque").cookie(agent.access()))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray();
        assertThat(telecharge).isEqualTo(VIERGE);
        mockMvc.perform(get("/demandes-caution/" + id + "/formulaire-banque").cookie(finance.access())).andExpect(status().isOk());

        // Le courrier est refusé tant que le scan n'est pas joint
        mockMvc.perform(get("/demandes-caution/" + id + "/courrier").cookie(finance.access()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("Joignez d'abord la demande")));

        // Marchés joint le scan : auteur et département enregistrés
        joindre(agent, id, "scan-marches.pdf", SCAN).andExpect(status().isOk())
                .andExpect(jsonPath("$.demandeSigneeNomFichier").value("scan-marches.pdf"))
                .andExpect(jsonPath("$.demandeSigneePar").value(agent.username()))
                .andExpect(jsonPath("$.demandeSigneeDepartement").value("Marchés"))
                .andExpect(jsonPath("$.courrierEnvoye").value(false));

        // Finance peut le remplacer : mêmes droits
        joindre(finance, id, "scan-finance.docx", SCAN).andExpect(status().isOk())
                .andExpect(jsonPath("$.demandeSigneeNomFichier").value("scan-finance.docx"))
                .andExpect(jsonPath("$.demandeSigneePar").value(finance.username()))
                .andExpect(jsonPath("$.demandeSigneeDepartement").value("Finance"));
        assertThat(mockMvc.perform(get("/demandes-caution/" + id + "/demande-signee").cookie(agent.access()))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray()).isEqualTo(SCAN);

        // Courrier : le scan est la seule pièce jointe, à la place du modèle vierge
        MvcResult apercu = mockMvc.perform(get("/demandes-caution/" + id + "/courrier").cookie(finance.access()))
                .andExpect(status().isOk()).andReturn();
        JsonNode corps = json.readTree(apercu.getResponse().getContentAsString());
        assertThat(corps.get("piecesJointes")).hasSize(1);
        assertThat(corps.get("piecesJointes").get(0).asText()).startsWith("Demande-BANQUE SIGNEE").endsWith("scan-finance.docx");
        assertThat(corps.get("corpsHtml").asText()).contains("remplie à la main et signée").doesNotContain("formulaire-vierge.pdf");
    }

    @Test
    @DisplayName("Fichier : un seul, PDF ou Word, 10 Mo au plus ; retrait possible avant l'envoi du courrier")
    void fichierEtRetrait() throws Exception {
        long banque = banque(true);
        long id = validee("STANDARD", banque);

        joindre(agent, id, "scan.png", SCAN).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("PDF ou Word")));
        joindre(agent, id, "scan.pdf", new byte[0]).andExpect(status().isBadRequest());
        joindre(agent, id, "scan.pdf", new byte[10 * 1024 * 1024 + 1]).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("10 Mo")));
        mockMvc.perform(securise(agent, delete("/demandes-caution/" + id + "/demande-signee"))).andExpect(status().isBadRequest());

        joindre(agent, id, "scan.pdf", SCAN).andExpect(status().isOk());
        mockMvc.perform(securise(finance, delete("/demandes-caution/" + id + "/demande-signee"))).andExpect(status().isOk())
                .andExpect(jsonPath("$.demandeSigneeNomFichier").doesNotExist());
        mockMvc.perform(get("/demandes-caution/" + id + "/demande-signee").cookie(agent.access())).andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("Après l'envoi du courrier, le scan est figé : ni remplacement ni retrait")
    void figeApresEnvoi() throws Exception {
        long banque = banque(true);
        long id = validee("STANDARD", banque);
        joindre(agent, id, "scan.pdf", SCAN).andExpect(status().isOk());
        envoiDuCourrier(id, banque);

        assertThat(lire(id).get("courrierEnvoye").asBoolean()).isTrue();
        joindre(finance, id, "autre.pdf", SCAN).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("déjà parti")));
        mockMvc.perform(securise(agent, delete("/demandes-caution/" + id + "/demande-signee"))).andExpect(status().isBadRequest());
        assertThat(lire(id).get("demandeSigneeNomFichier").asText()).isEqualTo("scan.pdf");
    }

    // ── Hors périmètre ───────────────────────────────────────────────────────

    @Test
    @DisplayName("Modèle spécifique : on garde le seul exemple du bénéficiaire, ni scan ni modèle standard")
    void modeleSpecifique() throws Exception {
        long banque = banque(true);
        long id = validee("SPECIFIQUE", banque);

        assertThat(lire(id).get("demandeManuscrite").asBoolean()).isFalse();
        mockMvc.perform(get("/demandes-caution/" + id + "/formulaire-banque").cookie(agent.access())).andExpect(status().isBadRequest());
        joindre(agent, id, "scan.pdf", SCAN).andExpect(status().isBadRequest());

        MvcResult apercu = mockMvc.perform(get("/demandes-caution/" + id + "/courrier").cookie(finance.access()))
                .andExpect(status().isOk()).andReturn();
        JsonNode corps = json.readTree(apercu.getResponse().getContentAsString());
        assertThat(corps.get("piecesJointes")).hasSize(1);
        assertThat(corps.get("piecesJointes").get(0).asText()).contains("Modele-specifique-DC-" + id);
    }

    @Test
    @DisplayName("Banque sans le réglage : comportement inchangé, le courrier joint le modèle standard")
    void banqueSansReglage() throws Exception {
        long banque = banque(false);
        long id = validee("STANDARD", banque);

        assertThat(lire(id).get("demandeManuscrite").asBoolean()).isFalse();
        joindre(agent, id, "scan.pdf", SCAN).andExpect(status().isBadRequest());
        MvcResult apercu = mockMvc.perform(get("/demandes-caution/" + id + "/courrier").cookie(finance.access()))
                .andExpect(status().isOk()).andReturn();
        assertThat(json.readTree(apercu.getResponse().getContentAsString()).get("piecesJointes").get(0).asText())
                .isEqualTo("formulaire-vierge.pdf");
    }
}
