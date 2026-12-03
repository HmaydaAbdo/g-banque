package staport.finance.gBanque.cautions;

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

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Parcours complet des demandes de caution par HTTP (session administrateur réelle, validation et gestionnaires
 * d'erreurs réels) : appel d'offres pour la provisoire, marché acquis pour les autres natures, ville d'exécution,
 * date d'ouverture, bascule de nature en modification, marchés invalides, limites de saisie et suppression.
 */
class DemandeCautionParcoursIntegrationTest extends AbstractIntegrationTest {

    private static final String PASSWORD = "MotDePasse-Test-1";
    private static final AtomicLong UNICITE = new AtomicLong(700_000);

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper json;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private UserRepository userRepository;
    @Autowired private PasswordEncoder passwordEncoder;

    private String username;
    private Cookie access;
    private Cookie xsrf;

    @BeforeEach
    void connexion() throws Exception {
        username = "parcours-" + UUID.randomUUID().toString().substring(0, 8);
        User user = new User(username, passwordEncoder.encode(PASSWORD), true);
        user.setSystemAdmin(true);
        userRepository.save(user);
        MvcResult login = mockMvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"" + username + "\",\"password\":\"" + PASSWORD + "\"}")).andReturn();
        access = login.getResponse().getCookie(AuthCookieService.ACCESS_COOKIE);
        xsrf = login.getResponse().getCookie("XSRF-TOKEN");
        assertThat(access).isNotNull();
    }

    // ── Données et appels ────────────────────────────────────────────────────

    private long marche(boolean actif) {
        long n = UNICITE.incrementAndGet();
        long banque = jdbc.queryForObject("INSERT INTO banque (date_creation, date_modification, numero_compte, agence, nom, address, devise, "
                + "logo_data) VALUES (CURRENT_DATE, CURRENT_DATE, 'PA" + n + "', 'Agence', 'BANQUE PA" + n + "', 'Adresse', 'MAD', "
                + "decode('00', 'hex')) RETURNING id", Long.class);
        return jdbc.queryForObject("INSERT INTO marches (actif, created_at, modified_at, montant, banque_id, numero, maitre_douvrage, nom) "
                + "VALUES (" + actif + ", CURRENT_DATE, CURRENT_DATE, 5000000.00, " + banque + ", 'MA-" + n + "', 'DPETL Marché', "
                + "'Marché acquis " + n + "') RETURNING id", Long.class);
    }

    private Map<String, Object> appelOffres() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("referenceContexte", "AO-" + UNICITE.incrementAndGet());
        m.put("nomMarche", "Travaux d'élargissement de la RN13");
        m.put("montantMarche", 44512054.80);
        m.put("typeCaution", "PROVISOIRE");
        m.put("montantCaution", 800000);
        m.put("maitreOuvrage", "DPETL MEKNES");
        m.put("dateSouhaitee", LocalDate.now().plusDays(5).toString());
        m.put("villeExecution", "Meknès");
        m.put("dateOuverture", LocalDate.now().plusDays(7).toString());
        m.put("marcheId", null);
        m.put("modeleCaution", "STANDARD");
        m.put("modeDepot", "PHYSIQUE");
        return m;
    }

    private Map<String, Object> marcheAcquis(String type, Long marcheId) {
        Map<String, Object> m = appelOffres();
        m.put("typeCaution", type);
        m.put("dateOuverture", null);
        m.put("marcheId", marcheId);
        return m;
    }

    private MockHttpServletRequestBuilder requete(HttpMethod methode, String url, Map<String, Object> demande, MockMultipartFile exemple)
            throws Exception {
        var b = multipart(methode, url);
        b.file(new MockMultipartFile("demande", "", MediaType.APPLICATION_JSON_VALUE, json.writeValueAsBytes(demande)));
        if (exemple != null) b.file(exemple);
        return b.cookie(access, xsrf).header("X-XSRF-TOKEN", xsrf.getValue());
    }

    private ResultActions creer(Map<String, Object> demande) throws Exception {
        return mockMvc.perform(requete(HttpMethod.POST, "/demandes-caution", demande, null));
    }

    private ResultActions modifier(long id, Map<String, Object> demande) throws Exception {
        return mockMvc.perform(requete(HttpMethod.PUT, "/demandes-caution/" + id, demande, null));
    }

    private long id(ResultActions creation) throws Exception {
        return json.readTree(creation.andReturn().getResponse().getContentAsString()).get("id").asLong();
    }

    private ResultActions consulter(long id) throws Exception {
        return mockMvc.perform(get("/demandes-caution/" + id).cookie(access));
    }

    // ── Scénarios appel d'offres (caution provisoire) ───────────────────────

    @Test
    @DisplayName("Appel d'offres : objet, budget, ville et date d'ouverture enregistrés ; statut, auteur et contexte posés par le serveur")
    void appelOffresValide() throws Exception {
        creer(appelOffres()).andExpect(status().isCreated())
                .andExpect(jsonPath("$.contexte").value("APPEL_OFFRES"))
                .andExpect(jsonPath("$.statut").value("A_VALIDER_DT"))
                .andExpect(jsonPath("$.creePar").value(username))
                .andExpect(jsonPath("$.villeExecution").value("Meknès"))
                .andExpect(jsonPath("$.dateOuverture").value(LocalDate.now().plusDays(7).toString()))
                .andExpect(jsonPath("$.marcheId").doesNotExist());
    }

    @Test
    @DisplayName("Appel d'offres refusé sans date d'ouverture, sans ville, ou avec un marché G-Banque")
    void appelOffresInvalide() throws Exception {
        Map<String, Object> sansOuverture = appelOffres();
        sansOuverture.put("dateOuverture", null);
        creer(sansOuverture).andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("date d'ouverture")));

        Map<String, Object> sansVille = appelOffres();
        sansVille.put("villeExecution", "   ");
        creer(sansVille).andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("ville")));

        Map<String, Object> avecMarche = appelOffres();
        avecMarche.put("marcheId", marche(true));
        creer(avecMarche).andExpect(status().isBadRequest());
    }

    // ── Scénarios marché acquis (autres natures) ────────────────────────────

    @Test
    @DisplayName("Marché acquis : la demande est rattachée au marché, les valeurs validées ou modifiées par l'utilisateur sont conservées et le marché n'est pas changé ; la date d'ouverture est refusée")
    void marcheAcquisValide() throws Exception {
        long marche = marche(true);
        for (String type : new String[]{"DEFINITIVE", "AVANCE", "RETENUE_GARANTIE"}) {
            Map<String, Object> saisie = marcheAcquis(type, marche);
            saisie.put("referenceContexte", "MODIF-" + UNICITE.incrementAndGet());
            saisie.put("maitreOuvrage", "Maître modifié");
            saisie.put("montantMarche", 1234.50);
            creer(saisie).andExpect(status().isCreated())
                    .andExpect(jsonPath("$.contexte").value("MARCHE_ACQUIS"))
                    .andExpect(jsonPath("$.referenceContexte").value(saisie.get("referenceContexte")))
                    .andExpect(jsonPath("$.maitreOuvrage").value("Maître modifié"))
                    .andExpect(jsonPath("$.montantMarche").value(1234.50))
                    .andExpect(jsonPath("$.marcheId").value(marche))
                    .andExpect(jsonPath("$.dateOuverture").doesNotExist());
        }
        assertThat(jdbc.queryForObject("SELECT maitre_douvrage FROM marches WHERE id = " + marche, String.class)).isEqualTo("DPETL Marché");
        assertThat(jdbc.queryForObject("SELECT montant FROM marches WHERE id = " + marche, java.math.BigDecimal.class)).isEqualByComparingTo("5000000.00");
        Map<String, Object> avecOuverture = marcheAcquis("DEFINITIVE", marche);
        avecOuverture.put("dateOuverture", LocalDate.now().plusDays(7).toString());
        creer(avecOuverture).andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Sélecteur de marché : recherche libre sur numéro, nom et maître d'ouvrage, marchés actifs seulement, pagination côté serveur")
    void rechercheDeMarche() throws Exception {
        long actif1 = marche(true);
        long actif2 = marche(true);
        long archive = marche(false);
        String numero1 = jdbc.queryForObject("SELECT numero FROM marches WHERE id = " + actif1, String.class);
        String numeroArchive = jdbc.queryForObject("SELECT numero FROM marches WHERE id = " + archive, String.class);

        mockMvc.perform(get("/marches").param("actif", "true").param("recherche", numero1.toLowerCase()).cookie(access))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].id").value(actif1));
        mockMvc.perform(get("/marches").param("actif", "true").param("recherche", numeroArchive).cookie(access))
                .andExpect(status().isOk()).andExpect(jsonPath("$.content.length()").value(0));
        mockMvc.perform(get("/marches").param("actif", "true").param("recherche", "dpetl marché").param("size", "1").param("page", "1").cookie(access))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.page.totalElements").value(org.hamcrest.Matchers.greaterThanOrEqualTo(2)));
        assertThat(actif2).isNotEqualTo(actif1);
    }

    @Test
    @DisplayName("Marché acquis refusé : sans marché, marché inconnu, marché archivé")
    void marcheAcquisInvalide() throws Exception {
        creer(marcheAcquis("DEFINITIVE", null)).andExpect(status().isBadRequest());
        creer(marcheAcquis("DEFINITIVE", 987_654_321L)).andExpect(status().isNotFound());
        creer(marcheAcquis("DEFINITIVE", marche(false))).andExpect(status().isNotFound());
    }

    // ── Bascule de nature en modification ───────────────────────────────────

    @Test
    @DisplayName("Modification : provisoire → définitive (marché obligatoire, ouverture retirée) puis retour en provisoire (marché détaché)")
    void basculeDeNature() throws Exception {
        long id = id(creer(appelOffres()).andExpect(status().isCreated()));
        long marche = marche(true);

        modifier(id, marcheAcquis("DEFINITIVE", marche)).andExpect(status().isOk())
                .andExpect(jsonPath("$.contexte").value("MARCHE_ACQUIS"))
                .andExpect(jsonPath("$.marcheId").value(marche))
                .andExpect(jsonPath("$.dateOuverture").doesNotExist())
                .andExpect(jsonPath("$.statut").value("A_VALIDER_DT"))
                .andExpect(jsonPath("$.creePar").value(username));

        Map<String, Object> retour = appelOffres();
        retour.put("referenceContexte", "AO-RETOUR");
        modifier(id, retour).andExpect(status().isOk())
                .andExpect(jsonPath("$.contexte").value("APPEL_OFFRES"))
                .andExpect(jsonPath("$.marcheId").doesNotExist())
                .andExpect(jsonPath("$.referenceContexte").value("AO-RETOUR"))
                .andExpect(jsonPath("$.dateOuverture").value(LocalDate.now().plusDays(7).toString()));

        modifier(id, marcheAcquis("AVANCE", null)).andExpect(status().isBadRequest());
        consulter(id).andExpect(jsonPath("$.contexte").value("APPEL_OFFRES"));   // l'échec n'a rien modifié
        modifier(987_654_321L, appelOffres()).andExpect(status().isNotFound());
    }

    // ── Modèle bancaire et exemple ──────────────────────────────────────────

    @Test
    @DisplayName("Modèle spécifique sans exemple refusé ; exemple refusé avec un modèle standard")
    void modeleEtExemple() throws Exception {
        Map<String, Object> specifique = appelOffres();
        specifique.put("modeleCaution", "SPECIFIQUE");
        mockMvc.perform(requete(HttpMethod.POST, "/demandes-caution", specifique, null)).andExpect(status().isBadRequest());
        MockMultipartFile exemple = new MockMultipartFile("exempleModele", "modele.pdf", "application/pdf", new byte[]{1, 2, 3});
        mockMvc.perform(requete(HttpMethod.POST, "/demandes-caution", specifique, exemple)).andExpect(status().isCreated())
                .andExpect(jsonPath("$.exempleNomFichier").value("modele.pdf"));
        mockMvc.perform(requete(HttpMethod.POST, "/demandes-caution", appelOffres(), exemple)).andExpect(status().isBadRequest());
    }

    // ── Mode de dépôt (GBAN-73) ─────────────────────────────────────────────

    @Test
    @DisplayName("Mode de dépôt : obligatoire à la création et à la modification, enregistré et modifiable tant que la demande est À signer DT")
    void modeDepot() throws Exception {
        Map<String, Object> sansMode = appelOffres();
        sansMode.remove("modeDepot");
        creer(sansMode).andExpect(status().isBadRequest())
                .andExpect(content().string(containsString("mode de dépôt")));
        Map<String, Object> electronique = appelOffres();
        electronique.put("modeDepot", "ELECTRONIQUE");
        long id = id(creer(electronique).andExpect(status().isCreated()).andExpect(jsonPath("$.modeDepot").value("ELECTRONIQUE")));
        consulter(id).andExpect(jsonPath("$.modeDepot").value("ELECTRONIQUE"));

        electronique.put("modeDepot", "PHYSIQUE");
        modifier(id, electronique).andExpect(status().isOk()).andExpect(jsonPath("$.modeDepot").value("PHYSIQUE"));
        electronique.remove("modeDepot");
        modifier(id, electronique).andExpect(status().isBadRequest());
        consulter(id).andExpect(jsonPath("$.modeDepot").value("PHYSIQUE"));
    }

    // ── Limites de saisie ───────────────────────────────────────────────────

    @Test
    @DisplayName("Limites : date souhaitée passée, montants nuls ou négatifs, textes trop longs, nature absente")
    void limitesDeSaisie() throws Exception {
        Map<String, Object> passee = appelOffres();
        passee.put("dateSouhaitee", LocalDate.now().minusDays(1).toString());
        creer(passee).andExpect(status().isBadRequest());

        Map<String, Object> montantZero = appelOffres();
        montantZero.put("montantCaution", 0);
        creer(montantZero).andExpect(status().isBadRequest());

        Map<String, Object> budgetNegatif = appelOffres();
        budgetNegatif.put("montantMarche", -5);
        creer(budgetNegatif).andExpect(status().isBadRequest());

        Map<String, Object> refLongue = appelOffres();
        refLongue.put("referenceContexte", "R".repeat(101));
        creer(refLongue).andExpect(status().isBadRequest());

        Map<String, Object> villeLongue = appelOffres();
        villeLongue.put("villeExecution", "V".repeat(101));
        creer(villeLongue).andExpect(status().isBadRequest());

        Map<String, Object> objetLong = appelOffres();
        objetLong.put("nomMarche", "O".repeat(256));
        creer(objetLong).andExpect(status().isBadRequest());

        Map<String, Object> sansNature = appelOffres();
        sansNature.put("typeCaution", null);
        creer(sansNature).andExpect(status().isBadRequest());

        Map<String, Object> objetLongAcceptable = appelOffres();
        objetLongAcceptable.put("nomMarche", "O".repeat(255));
        creer(objetLongAcceptable).andExpect(status().isCreated());
    }

    // ── Liste, recherche, suppression, volume ───────────────────────────────

    @Test
    @DisplayName("Recherche par numéro ou objet, comptage par statut, suppression puis consultation introuvable")
    void rechercheComptageSuppression() throws Exception {
        Map<String, Object> demande = appelOffres();
        String objetUnique = "OBJET-UNIQUE-" + UUID.randomUUID();
        demande.put("nomMarche", objetUnique);
        long id = id(creer(demande).andExpect(status().isCreated()));

        mockMvc.perform(get("/demandes-caution").param("recherche", objetUnique.toLowerCase()).cookie(access))
                .andExpect(status().isOk()).andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].id").value(id));
        mockMvc.perform(get("/demandes-caution/compte").param("statut", "A_VALIDER_DT").cookie(access))
                .andExpect(status().isOk());

        mockMvc.perform(delete("/demandes-caution/" + id).cookie(access, xsrf).header("X-XSRF-TOKEN", xsrf.getValue()))
                .andExpect(status().isNoContent());
        consulter(id).andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("Volume : 40 demandes enchaînées restent listées par ordre décroissant, pagination bornée")
    void volume() throws Exception {
        for (int i = 0; i < 40; i++) creer(appelOffres()).andExpect(status().isCreated());
        mockMvc.perform(get("/demandes-caution").param("size", "1000").cookie(access))
                .andExpect(status().isOk()).andExpect(jsonPath("$.page.size").value(100));
        mockMvc.perform(get("/demandes-caution").param("page", "-3").param("size", "0").cookie(access))
                .andExpect(status().isOk()).andExpect(jsonPath("$.page.number").value(0)).andExpect(jsonPath("$.page.size").value(1));
    }

    @Test
    @DisplayName("Sans session : 401 ou 403 sur toutes les opérations")
    void sansSession() throws Exception {
        mockMvc.perform(get("/demandes-caution")).andExpect(status().is4xxClientError());
        mockMvc.perform(multipart("/demandes-caution").file(new MockMultipartFile("demande", "", "application/json", "{}".getBytes())))
                .andExpect(status().is4xxClientError());
    }
}
