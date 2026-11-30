package staport.finance.gBanque.cautions;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.Cookie;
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
import staport.finance.gBanque.user.entities.User;
import staport.finance.gBanque.user.repositories.UserRepository;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * GBAN-81 par HTTP avec une session réelle : la liste des demandes est triée par date d'ouverture (la plus proche en
 * premier) et chaque demande porte son compte à rebours calculé par le serveur (jours calendaires et urgence).
 */
class CompteAReboursIntegrationTest extends AbstractIntegrationTest {

    private static final String PASSWORD = "MotDePasse-Test-1";

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper json;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private UserRepository userRepository;
    @Autowired private PasswordEncoder passwordEncoder;

    private Cookie access;
    private Cookie xsrf;

    @BeforeEach
    void connexion() throws Exception {
        String username = "e2e-rebours-" + UUID.randomUUID().toString().substring(0, 8);
        User user = new User(username, passwordEncoder.encode(PASSWORD), true);
        user.setSystemAdmin(true);
        userRepository.save(user);
        MvcResult login = mockMvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"" + username + "\",\"password\":\"" + PASSWORD + "\"}")).andReturn();
        access = login.getResponse().getCookie(AuthCookieService.ACCESS_COOKIE);
        xsrf = login.getResponse().getCookie("XSRF-TOKEN");
        assertThat(access).isNotNull();
        jdbc.update("UPDATE demande_caution_parametres SET delai_jours_ouvres = 3 WHERE id = 1");
    }

    private MockHttpServletRequestBuilder securise(MockHttpServletRequestBuilder b) {
        return b.cookie(access, xsrf).header("X-XSRF-TOKEN", xsrf.getValue());
    }

    private long creer(String reference, LocalDate ouverture) throws Exception {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("referenceContexte", reference);
        m.put("nomMarche", "Voirie de test");
        m.put("montantMarche", 2400000);
        m.put("typeCaution", "PROVISOIRE");
        m.put("montantCaution", 42000);
        m.put("maitreOuvrage", "Commune de Meknès");
        m.put("dateSouhaitee", LocalDate.now().toString());
        m.put("villeExecution", "Meknès");
        m.put("dateOuverture", ouverture.toString());
        m.put("marcheId", null);
        m.put("modeleCaution", "STANDARD");
        m.put("modeDepot", "PHYSIQUE");
        MvcResult res = mockMvc.perform(securise(multipart("/demandes-caution").file(new MockMultipartFile("demande", "",
                MediaType.APPLICATION_JSON_VALUE, json.writeValueAsBytes(m))))).andExpect(status().isCreated()).andReturn();
        return json.readTree(res.getResponse().getContentAsString()).get("id").asLong();
    }

    @Test
    @DisplayName("GBAN-81 : liste triée par ouverture la plus proche, compte à rebours dépassé / urgent / dans les délais")
    void listeTrieeAvecCompteARebours() throws Exception {
        String lot = "REB-" + UUID.randomUUID().toString().substring(0, 6);
        LocalDate lointaine = LocalDate.now().plusDays(40);
        LocalDate demain = LocalDate.now().plusDays(1);
        creer(lot + "-LOIN", lointaine);
        creer(lot + "-DEMAIN", demain);
        long passee = creer(lot + "-PASSEE", LocalDate.now().plusDays(20));
        // une ouverture passée ne peut pas se saisir (date souhaitée antérieure) : on la recule directement en base
        jdbc.update("UPDATE demande_caution SET date_ouverture = ? WHERE id = ?", LocalDate.now().minusDays(2), passee);

        JsonNode page = json.readTree(mockMvc.perform(get("/demandes-caution").param("recherche", lot).cookie(access))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        JsonNode contenu = page.get("content");
        assertThat(contenu).hasSize(3);
        assertThat(contenu.get(0).get("referenceContexte").asText()).isEqualTo(lot + "-PASSEE");
        assertThat(contenu.get(0).get("compteARebours").get("jours").asLong()).isEqualTo(-2);
        assertThat(contenu.get(0).get("compteARebours").get("urgence").asText()).isEqualTo("DEPASSEE");
        assertThat(contenu.get(1).get("referenceContexte").asText()).isEqualTo(lot + "-DEMAIN");
        assertThat(contenu.get(1).get("compteARebours").get("jours").asLong()).isEqualTo(1);
        assertThat(contenu.get(1).get("compteARebours").get("urgence").asText()).isEqualTo("URGENTE");
        assertThat(contenu.get(2).get("referenceContexte").asText()).isEqualTo(lot + "-LOIN");
        assertThat(contenu.get(2).get("compteARebours").get("jours").asLong()).isEqualTo(40);
        assertThat(contenu.get(2).get("compteARebours").get("urgence").asText()).isEqualTo("DANS_LES_DELAIS");

        // la proposition de date souhaitée (formulaire, import) porte le même compte à rebours
        mockMvc.perform(get("/demandes-caution/date-souhaitee-proposee").param("dateOuverture", demain.toString()).cookie(access))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.compteARebours.jours").value(1))
                .andExpect(jsonPath("$.compteARebours.urgence").value("URGENTE"));
    }
}
