package staport.finance.gBanque.exception;

import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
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

import java.time.LocalDate;
import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Format et code HTTP des erreurs renvoyées par {@link GlobalExceptionHandler}, sur le vrai contexte Spring. */
class GlobalExceptionHandlerIntegrationTest extends AbstractIntegrationTest {

    private static final String PASSWORD = "MotDePasse-Test-1";

    @Autowired private MockMvc mockMvc;
    @Autowired private UserRepository userRepository;
    @Autowired private PasswordEncoder passwordEncoder;

    private Cookie access;
    private Cookie xsrf;

    @Test
    @DisplayName("URL d'API inexistante (utilisateur connecté) : 404 au format ErrorResponse, pas 500")
    void urlInexistante_404() throws Exception {
        loginAsAdmin();
        mockMvc.perform(get("/cette-url-nexiste-pas").cookie(access))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("Introuvable"))
                .andExpect(jsonPath("$.message").value("Ressource introuvable."))
                .andExpect(jsonPath("$.traces").doesNotExist());
    }

    // ── 400 — corps de requête illisible (GBAN-79) ──────────────────────────────

    /** Demande de caution valide, sauf la valeur glissée dans {@code modeDepot} ou {@code dateSouhaitee}. */
    private String demande(String modeDepot, String dateSouhaitee) {
        return "{\"referenceContexte\":\"AO-79\",\"nomMarche\":\"Travaux\",\"montantMarche\":1000000,"
                + "\"typeCaution\":\"PROVISOIRE\",\"montantCaution\":50000,\"maitreOuvrage\":\"DPETL\","
                + "\"dateSouhaitee\":\"" + dateSouhaitee + "\",\"villeExecution\":\"Rabat\","
                + "\"dateOuverture\":\"" + LocalDate.now().plusDays(7) + "\",\"marcheId\":null,"
                + "\"modeleCaution\":\"STANDARD\",\"modeDepot\":\"" + modeDepot + "\"}";
    }

    private ResultActions envoyerPartieJson(String contenu) throws Exception {
        MockHttpServletRequestBuilder requete = multipart(HttpMethod.POST, "/demandes-caution")
                .file(new MockMultipartFile("demande", "", MediaType.APPLICATION_JSON_VALUE, contenu.getBytes()));
        return mockMvc.perform(securise(requete));
    }

    private ResultActions envoyerCorpsJson(String contenu) throws Exception {
        return mockMvc.perform(securise(post("/demandes-caution/document").contentType(MediaType.APPLICATION_JSON).content(contenu)));
    }

    private static void sansDetailTechnique(ResultActions reponse) throws Exception {
        reponse.andExpect(jsonPath("$.traces").doesNotExist())
                .andExpect(jsonPath("$.message").value(not(containsString("java"))))
                .andExpect(jsonPath("$.message").value(not(containsString("Cannot deserialize"))))
                .andExpect(jsonPath("$.message").value(not(containsString("JSON parse error"))));
    }

    @Test
    @DisplayName("Partie JSON d'un multipart avec une valeur d'énumération inconnue : 400, le champ et les valeurs admises sont nommés")
    void enumerationInconnue_400() throws Exception {
        loginAsAdmin();
        ResultActions reponse = envoyerPartieJson(demande("COURRIER", LocalDate.now().plusDays(5).toString()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("Opération refusée"))
                .andExpect(jsonPath("$.message").value(containsString("« COURRIER »")))
                .andExpect(jsonPath("$.message").value(containsString("« modeDepot »")))
                .andExpect(jsonPath("$.message").value(containsString("ELECTRONIQUE, PHYSIQUE")));
        sansDetailTechnique(reponse);
    }

    @Test
    @DisplayName("Partie JSON d'un multipart avec une date mal écrite : 400, le champ est nommé")
    void dateMalEcrite_400() throws Exception {
        loginAsAdmin();
        ResultActions reponse = envoyerPartieJson(demande("PHYSIQUE", "31/12/2026"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Opération refusée"))
                .andExpect(jsonPath("$.message").value(containsString("« 31/12/2026 »")))
                .andExpect(jsonPath("$.message").value(containsString("« dateSouhaitee »")));
        sansDetailTechnique(reponse);
    }

    @Test
    @DisplayName("JSON mal formé, en corps de requête comme en partie de multipart : 400 avec un message lisible")
    void jsonMalForme_400() throws Exception {
        loginAsAdmin();
        for (ResultActions reponse : new ResultActions[]{envoyerCorpsJson("{\"demandeIds\": [1, 2"), envoyerPartieJson("{pas du json")}) {
            reponse.andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error").value("Opération refusée"))
                    .andExpect(jsonPath("$.message").value("Le contenu envoyé n'est pas un JSON valide."));
            sansDetailTechnique(reponse);
        }
    }

    @Test
    @DisplayName("Corps JSON avec un type incompatible dans une liste : 400, le chemin du champ est nommé")
    void typeIncompatibleDansListe_400() throws Exception {
        loginAsAdmin();
        ResultActions reponse = envoyerCorpsJson("{\"demandeIds\": [1, \"abc\"]}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("« abc »")))
                .andExpect(jsonPath("$.message").value(containsString("« demandeIds[1] »")));
        sansDetailTechnique(reponse);
    }

    private MockHttpServletRequestBuilder securise(MockHttpServletRequestBuilder b) {
        return b.cookie(access, xsrf).header("X-XSRF-TOKEN", xsrf.getValue());
    }

    private void loginAsAdmin() throws Exception {
        String username = "it-" + UUID.randomUUID().toString().substring(0, 8);
        User user = new User(username, passwordEncoder.encode(PASSWORD), true);
        user.setSystemAdmin(true);
        userRepository.save(user);
        MvcResult login = mockMvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"" + PASSWORD + "\"}"))
                .andExpect(status().isOk()).andReturn();
        access = login.getResponse().getCookie(AuthCookieService.ACCESS_COOKIE);
        xsrf = login.getResponse().getCookie("XSRF-TOKEN");
    }
}
