package staport.finance.gBanque.cautions;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import staport.finance.gBanque.AbstractIntegrationTest;
import staport.finance.gBanque.auth.services.AuthCookieService;
import staport.finance.gBanque.demandesCaution.config.controllers.JoursFeriesController;
import staport.finance.gBanque.demandesCaution.config.dtos.JourFeriePonctuelRequestDto;
import staport.finance.gBanque.demandesCaution.config.services.JoursNonOuvresService;
import staport.finance.gBanque.user.entities.User;
import staport.finance.gBanque.user.repositories.UserRepository;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * GBAN-82 et GBAN-89 par HTTP avec une session réelle : calendrier des jours fériés, jours non ouvrés enregistrés
 * pour l'année en cours et la suivante, modification enregistrée et recalcul direct de la date souhaitée des
 * demandes « À signer DT » (même saisie à la main), droits.
 * Les fêtes sont désactivées pendant le test pour que les dates attendues ne dépendent que du jour ajouté.
 */
class JoursFeriesIntegrationTest extends AbstractIntegrationTest {

    private static final String PASSWORD = "MotDePasse-Test-1";

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper json;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private JoursNonOuvresService joursNonOuvres;
    @Autowired private UserRepository userRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JoursFeriesController controller;

    private Cookie access;
    private Cookie xsrf;

    @BeforeEach
    void connexion() throws Exception {
        String username = "e2e-feries-" + UUID.randomUUID().toString().substring(0, 8);
        User user = new User(username, passwordEncoder.encode(PASSWORD), true);
        user.setSystemAdmin(true);
        userRepository.save(user);
        MvcResult login = mockMvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"" + username + "\",\"password\":\"" + PASSWORD + "\"}")).andReturn();
        access = login.getResponse().getCookie(AuthCookieService.ACCESS_COOKIE);
        xsrf = login.getResponse().getCookie("XSRF-TOKEN");
        jdbc.update("UPDATE demande_caution_parametres SET delai_jours_ouvres = 3 WHERE id = 1");
        jdbc.update("UPDATE fete_feriee SET active = false");
        joursNonOuvres.reenregistrerAnnees();
    }

    @AfterEach
    void retablir() {
        SecurityContextHolder.clearContext();
        jdbc.update("DELETE FROM jour_ferie_ponctuel");
        jdbc.update("DELETE FROM fete_feriee_confirmation");
        jdbc.update("UPDATE fete_feriee SET active = true, nombre_jours = CASE code WHEN 'AID_AL_FITR' THEN 2 "
                + "WHEN 'AID_AL_ADHA' THEN 2 WHEN 'AID_AL_MAWLID' THEN 2 ELSE 1 END");
        joursNonOuvres.reenregistrerAnnees();
    }

    private MockHttpServletRequestBuilder securise(MockHttpServletRequestBuilder b) {
        return b.cookie(access, xsrf).header("X-XSRF-TOKEN", xsrf.getValue());
    }

    /** Lundi dans au moins cinq semaines. */
    private static LocalDate lundiLointain() {
        LocalDate date = LocalDate.now().plusWeeks(5);
        while (date.getDayOfWeek() != DayOfWeek.MONDAY) date = date.plusDays(1);
        return date;
    }

    private long creerDemande(String reference, LocalDate ouverture, LocalDate souhaitee) throws Exception {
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
        MvcResult res = mockMvc.perform(securise(multipart("/demandes-caution").file(new MockMultipartFile("demande", "",
                MediaType.APPLICATION_JSON_VALUE, json.writeValueAsBytes(m))))).andExpect(status().isCreated()).andReturn();
        return json.readTree(res.getResponse().getContentAsString()).get("id").asLong();
    }

    private LocalDate dateSouhaitee(long id) {
        return jdbc.queryForObject("SELECT date_souhaitee FROM demande_caution WHERE id = ?", LocalDate.class, id);
    }

    private JsonNode changementDe(JsonNode impact, long id) {
        for (JsonNode c : impact.get("changements")) {
            if (c.get("demandeId").asLong() == id) return c;
        }
        return null;
    }

    @Test
    @DisplayName("Jour ajouté : enregistré dans les jours non ouvrés, recalcul direct de la date saisie à la main, puis retrait")
    void ajoutRecalculDirectPuisRetrait() throws Exception {
        LocalDate lundi = lundiLointain();
        LocalDate vendredi = lundi.minusDays(3);
        long id = creerDemande("FER-" + UUID.randomUUID().toString().substring(0, 6), lundi, lundi.minusDays(10));
        String corps = json.writeValueAsString(new JourFeriePonctuelRequestDto(vendredi, "Pont de test"));

        JsonNode enregistre = json.readTree(mockMvc.perform(securise(post("/demandes-caution/jours-feries/ponctuels")
                        .contentType(MediaType.APPLICATION_JSON).content(corps)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        JsonNode change = changementDe(enregistre, id);
        assertThat(change).isNotNull();
        assertThat(change.get("ancienneDate").asText()).isEqualTo(lundi.minusDays(10).toString());
        // vendredi férié : jeudi, mercredi, mardi → mardi, enregistré sans étape d'aperçu
        assertThat(change.get("nouvelleDate").asText()).isEqualTo(lundi.minusDays(6).toString());
        assertThat(dateSouhaitee(id)).isEqualTo(lundi.minusDays(6));
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM jour_ferie_ponctuel_aud", Long.class)).isPositive();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM jour_non_ouvre WHERE date = ? AND nature = 'JOUR_FERIE' "
                + "AND statut = 'AJOUTE'", Long.class, vendredi)).isEqualTo(1);

        // le même jour ne s'ajoute pas deux fois
        mockMvc.perform(securise(post("/demandes-caution/jours-feries/ponctuels")
                .contentType(MediaType.APPLICATION_JSON).content(corps))).andExpect(status().isBadRequest());

        JsonNode annee = json.readTree(mockMvc.perform(get("/demandes-caution/jours-feries")
                        .param("annee", String.valueOf(vendredi.getYear())).cookie(access))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        JsonNode ajoute = null;
        for (JsonNode jour : annee.get("jours")) {
            if (jour.get("date").asText().equals(vendredi.toString())) ajoute = jour;
        }
        assertThat(ajoute).isNotNull();
        assertThat(ajoute.get("statut").asText()).isEqualTo("AJOUTE");
        assertThat(annee.get("fetes")).hasSize(15);

        // le compte à rebours de la liste tient compte du jour ajouté
        mockMvc.perform(get("/demandes-caution/{id}", id).cookie(access)).andExpect(status().isOk())
                .andExpect(jsonPath("$.compteARebours.urgence").value("DANS_LES_DELAIS"));

        // base partagée par toute la suite : le retrait peut aussi recalculer les demandes d'autres classes
        JsonNode retrait = json.readTree(mockMvc.perform(securise(delete("/demandes-caution/jours-feries/ponctuels/{id}",
                        ajoute.get("ponctuelId").asLong())))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        assertThat(changementDe(retrait, id)).isNotNull();
        assertThat(dateSouhaitee(id)).isEqualTo(lundi.minusDays(5));
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM jour_non_ouvre WHERE date = ? AND nature = 'JOUR_FERIE'",
                Long.class, vendredi)).isZero();
    }

    @Test
    @DisplayName("Fêtes : estimation hégirienne, confirmation d'une fête religieuse, durée d'une fête civile non modifiable")
    void fetesEtConfirmations() throws Exception {
        jdbc.update("UPDATE fete_feriee SET active = true");
        joursNonOuvres.reenregistrerAnnees();
        JsonNode annee = json.readTree(mockMvc.perform(get("/demandes-caution/jours-feries").param("annee", "2027")
                .cookie(access)).andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        JsonNode fitr = annee.get("jours").get(3);
        assertThat(fitr.get("date").asText()).isEqualTo("2027-03-09");
        assertThat(fitr.get("statut").asText()).isEqualTo("ESTIMEE");
        assertThat(annee.get("jours")).hasSize(18);

        String confirmation = "{\"feteId\":" + fitr.get("feteId").asLong() + ",\"anneeHegire\":"
                + fitr.get("anneeHegire").asInt() + ",\"premierJour\":\"2027-03-10\"}";
        mockMvc.perform(securise(put("/demandes-caution/jours-feries/confirmations").contentType(MediaType.APPLICATION_JSON)
                .content(confirmation))).andExpect(status().isOk()).andExpect(jsonPath("$.changements").isArray());
        mockMvc.perform(get("/demandes-caution/jours-feries").param("annee", "2027").cookie(access))
                .andExpect(jsonPath("$.jours[3].date").value("2027-03-10"))
                .andExpect(jsonPath("$.jours[3].statut").value("CONFIRMEE"))
                .andExpect(jsonPath("$.jours[3].premierJourEstime").value("2027-03-09"));
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM fete_feriee_confirmation_aud", Long.class)).isPositive();

        // une fête civile ne se confirme pas et sa durée ne change pas
        mockMvc.perform(securise(put("/demandes-caution/jours-feries/confirmations").contentType(MediaType.APPLICATION_JSON)
                .content("{\"feteId\":5,\"anneeHegire\":1448,\"premierJour\":\"2027-07-30\"}"))).andExpect(status().isBadRequest());
        mockMvc.perform(securise(put("/demandes-caution/jours-feries/fetes").contentType(MediaType.APPLICATION_JSON)
                .content("[{\"id\":5,\"active\":true,\"nombreJours\":2}]"))).andExpect(status().isBadRequest());

        // durée d'une fête religieuse et désactivation d'une fête
        mockMvc.perform(securise(put("/demandes-caution/jours-feries/fetes").contentType(MediaType.APPLICATION_JSON)
                .content("[{\"id\":12,\"active\":true,\"nombreJours\":3},{\"id\":5,\"active\":false,\"nombreJours\":1}]")))
                .andExpect(status().isOk());
        assertThat(jdbc.queryForObject("SELECT nombre_jours FROM fete_feriee WHERE id = 12", Integer.class)).isEqualTo(3);
        assertThat(jdbc.queryForObject("SELECT active FROM fete_feriee WHERE id = 5", Boolean.class)).isFalse();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM fete_feriee_aud", Long.class)).isPositive();
    }

    @Test
    @DisplayName("Jours non ouvrés : année en cours et suivante enregistrées (week-ends et fériés), rattrapage d'une année manquante")
    void joursNonOuvresEnregistres() throws Exception {
        int annee = LocalDate.now().getYear();
        jdbc.update("UPDATE fete_feriee SET active = true");
        joursNonOuvres.reenregistrerAnnees();
        for (int a = annee; a <= annee + 1; a++) {
            long weekEnds = LocalDate.of(a, 1, 1).datesUntil(LocalDate.of(a + 1, 1, 1))
                    .filter(d -> d.getDayOfWeek() == DayOfWeek.SATURDAY || d.getDayOfWeek() == DayOfWeek.SUNDAY).count();
            assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM jour_non_ouvre WHERE nature = 'WEEK_END' "
                    + "AND extract(year FROM date) = ?", Long.class, a)).isEqualTo(weekEnds);
            assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM jour_non_ouvre WHERE nature = 'JOUR_FERIE' "
                    + "AND extract(year FROM date) = ? AND libelle = 'Fête du Trône'", Long.class, a)).isEqualTo(1);
        }
        JsonNode lu = json.readTree(mockMvc.perform(get("/demandes-caution/jours-feries").param("annee", String.valueOf(annee))
                .cookie(access)).andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        assertThat(lu.get("enregistreeLe").isNull()).isFalse();
        assertThat(lu.get("nombreWeekEnds").asInt()).isGreaterThanOrEqualTo(104);

        // année suivante effacée (serveur arrêté le 1er janvier) : le rattrapage la réenregistre, l'année en cours reste
        jdbc.update("DELETE FROM jour_non_ouvre WHERE extract(year FROM date) = ?", annee + 1);
        jdbc.update("DELETE FROM annee_jours_non_ouvres WHERE annee = ?", annee + 1);
        assertThat(joursNonOuvres.enregistrerAnneesManquantes()).containsExactly(annee + 1);
        assertThat(joursNonOuvres.enregistrerAnneesManquantes()).isEmpty();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM jour_non_ouvre WHERE extract(year FROM date) = ?",
                Long.class, annee + 1)).isGreaterThan(100);
    }

    @Test
    @DisplayName("Droits : Finance et Marchés lisent le calendrier, seul l'administrateur le modifie")
    void droits() {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken("marches", null,
                java.util.List.of(new SimpleGrantedAuthority("DEPT_MARCHES:MEMBER"))));
        assertThat(controller.calendrier(2027).fetes()).hasSize(15);
        assertThatThrownBy(() -> controller.ajouterPonctuel(new JourFeriePonctuelRequestDto(LocalDate.now(), "x")))
                .isInstanceOf(AccessDeniedException.class);

        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken("tresorerie", null,
                java.util.List.of(new SimpleGrantedAuthority("DEPT_TRESORERIE:MEMBER"))));
        assertThatThrownBy(() -> controller.calendrier(2027)).isInstanceOf(AccessDeniedException.class);
    }
}
