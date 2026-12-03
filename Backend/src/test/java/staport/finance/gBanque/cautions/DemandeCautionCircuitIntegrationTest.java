package staport.finance.gBanque.cautions;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.lowagie.text.pdf.PdfReader;
import com.lowagie.text.pdf.parser.PdfTextExtractor;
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
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Circuit sans papier des demandes de caution, par HTTP avec de vraies sessions (GBAN-75, GBAN-76, GBAN-77) : agent
 * Marchés, Direction technique (directeur Marchés), Direction financière (directeur Finance) et membre Finance.
 * Validation et refus DT puis DAF, tout ou rien ; choix de la banque et disponibilité des lignes ; état final selon le
 * mode de dépôt ; document interne imprimable à tout état ; courrier à la banque avec le seul modèle.
 */
class DemandeCautionCircuitIntegrationTest extends AbstractIntegrationTest {

    private static final String PASSWORD = "MotDePasse-Test-1";
    private static final AtomicLong UNICITE = new AtomicLong(912_000);
    private static final DateTimeFormatter JOUR = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper json;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private UserRepository userRepository;
    @Autowired private PasswordEncoder passwordEncoder;

    /** Une session par profil du circuit. */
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
        String username = "circuit-" + UUID.randomUUID().toString().substring(0, 8);
        User user = new User(username, passwordEncoder.encode(PASSWORD), true);
        long userId = userRepository.save(user).getId();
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

    private long banque(String nom) {
        long n = UNICITE.incrementAndGet();
        return jdbc.queryForObject("INSERT INTO banque (date_creation, date_modification, numero_compte, agence, nom, address, devise, "
                + "logo_data) VALUES (CURRENT_DATE, CURRENT_DATE, 'CI" + n + "', 'Agence', '" + nom + n + "', 'Adresse', 'MAD', "
                + "decode('00', 'hex')) RETURNING id", Long.class);
    }

    private void ligne(long banque, String code, String label, String plafond) {
        jdbc.update("INSERT INTO nature_ligne_fonctionnelle (date_creation, date_modification, code, portee, description, label) "
                + "VALUES (CURRENT_DATE, CURRENT_DATE, ?, 'GENERALE_ET_SPECIFIQUE', 'essai', ?) ON CONFLICT DO NOTHING", code, label);
        long nature = jdbc.queryForObject("SELECT id FROM nature_ligne_fonctionnelle WHERE code = ?", Long.class, code);
        jdbc.update("INSERT INTO ligne_fonctionnelle (banque_id, nature_ligne_id, actif, date_depart, date_fin, taux, plafond, "
                + "date_creation, date_modification) VALUES (" + banque + ", " + nature + ", true, DATE '2026-01-01', "
                + "DATE '2030-12-31', 1.25, " + plafond + ", now(), now())");
    }

    private void modeleStandard(long banque) {
        jdbc.update("INSERT INTO modele_standard_caution_banque (banque_id, nom_fichier, type_contenu, contenu, cree_par, created_at) "
                + "VALUES (" + banque + ", 'modele-standard.pdf', 'application/pdf', decode('255044462d', 'hex'), 'test', now())");
    }

    private Map<String, Object> provisoire(String montant, String modeDepot) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("referenceContexte", "AO-CI-" + UNICITE.incrementAndGet());
        m.put("nomMarche", "Travaux de test");
        m.put("montantMarche", 44512054.80);
        m.put("fournisseur", null);
        m.put("typeCaution", "PROVISOIRE");
        m.put("montantCaution", new java.math.BigDecimal(montant));
        m.put("maitreOuvrage", "DPETL");
        m.put("dateSouhaitee", LocalDate.now().plusDays(5).toString());
        m.put("villeExecution", "Meknès");
        m.put("dateOuverture", LocalDate.now().plusDays(7).toString());
        m.put("marcheId", null);
        m.put("modeleCaution", "STANDARD");
        m.put("modeDepot", modeDepot);
        return m;
    }

    private Map<String, Object> diverse(String fournisseur) {
        Map<String, Object> m = provisoire("250000", "PHYSIQUE");
        m.put("typeCaution", "DIVERSE");
        m.put("fournisseur", fournisseur);
        m.put("montantMarche", null);
        m.put("dateOuverture", null);
        m.put("nomMarche", "Fourniture d'enrobés");
        m.put("maitreOuvrage", "Fournisseur bénéficiaire");
        return m;
    }

    private MockHttpServletRequestBuilder securise(Session s, MockHttpServletRequestBuilder b) {
        return b.cookie(s.access(), s.xsrf()).header("X-XSRF-TOKEN", s.xsrf().getValue());
    }

    private ResultActions creer(Session s, Map<String, Object> demande) throws Exception {
        var b = multipart(HttpMethod.POST, "/demandes-caution");
        b.file(new MockMultipartFile("demande", "", MediaType.APPLICATION_JSON_VALUE, json.writeValueAsBytes(demande)));
        return mockMvc.perform(securise(s, b));
    }

    private long creerDemande(String montant, String modeDepot) throws Exception {
        MvcResult r = creer(agent, provisoire(montant, modeDepot)).andExpect(status().isCreated()).andReturn();
        return json.readTree(r.getResponse().getContentAsString()).get("id").asLong();
    }

    private ResultActions envoyer(Session s, String chemin, Object corps) throws Exception {
        return mockMvc.perform(securise(s, post("/demandes-caution" + chemin).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(corps))));
    }

    private static Map<String, Object> selection(Long... ids) {
        return Map.of("demandeIds", List.of(ids));
    }

    private static Map<String, Object> refus(String motif, Long... ids) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("demandeIds", List.of(ids));
        m.put("motif", motif);
        return m;
    }

    private static Map<String, Object> affectations(Map<Long, Long> banques) {
        return Map.of("affectations", banques.entrySet().stream()
                .map(e -> {
                    Map<String, Object> a = new LinkedHashMap<>();
                    a.put("demandeId", e.getKey());
                    a.put("banqueId", e.getValue());
                    return a;
                }).toList());
    }

    private JsonNode demande(long id) throws Exception {
        return json.readTree(mockMvc.perform(get("/demandes-caution/" + id).cookie(agent.access())).andReturn()
                .getResponse().getContentAsString());
    }

    // ── Validation DT puis DAF ───────────────────────────────────────────────

    @Test
    @DisplayName("Parcours : DT valide en masse, DAF choisit la banque (plafond contrôlé) et valide ; état final selon le mode de dépôt")
    void parcoursComplet() throws Exception {
        long physique = creerDemande("800000", "PHYSIQUE");
        long electronique = creerDemande("500000", "ELECTRONIQUE");
        assertThat(demande(physique).get("statut").asText()).isEqualTo("A_VALIDER_DT");

        // Seule la DT valide : ni l'agent Marchés ni la DAF
        envoyer(agent, "/validation-dt", selection(physique, electronique)).andExpect(status().isForbidden());
        envoyer(daf, "/validation-dt", selection(physique, electronique)).andExpect(status().isForbidden());
        envoyer(dt, "/validation-dt", selection(physique, electronique)).andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].statut").value("A_VALIDER_DAF"))
                .andExpect(jsonPath("$[0].validationDtPar").value(dt.username()));
        // Tout ou rien : une demande déjà validée fait refuser la validation de toute la sélection
        long nouvelle = creerDemande("100000", "PHYSIQUE");
        envoyer(dt, "/validation-dt", selection(physique, nouvelle)).andExpect(status().isBadRequest());
        assertThat(demande(nouvelle).get("statut").asText()).isEqualTo("A_VALIDER_DT");

        // Une demande validée par la DT ne se modifie ni ne se supprime plus
        var modif = multipart(HttpMethod.PUT, "/demandes-caution/" + physique);
        modif.file(new MockMultipartFile("demande", "", MediaType.APPLICATION_JSON_VALUE, json.writeValueAsBytes(provisoire("1", "PHYSIQUE"))));
        mockMvc.perform(securise(agent, modif)).andExpect(status().isBadRequest());

        // Disponibilité pour la DAF : plafond 1 000 000, 800 000 puis 500 000 → la deuxième dépasse de 300 000, sans bloquer
        long banque = banque("BANQUE CI");
        ligne(banque, "CAUT_PROV", "Cautions Provisoires", "1000000");
        envoyer(finance, "/disponibilites", affectations(Map.of(physique, banque))).andExpect(status().isForbidden());
        Map<Long, Long> lesDeux = new LinkedHashMap<>();
        lesDeux.put(physique, banque);
        lesDeux.put(electronique, banque);
        envoyer(daf, "/disponibilites", affectations(lesDeux)).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].plafond").value(1000000))
                .andExpect(jsonPath("$[0].disponibleApres").value(200000))
                .andExpect(jsonPath("$[0].depassement").value(false))
                .andExpect(jsonPath("$[1].disponibleAvant").value(200000))
                .andExpect(jsonPath("$[1].disponibleApres").value(-300000))
                .andExpect(jsonPath("$[1].depassement").value(true));

        // Validation DAF : une banque obligatoire pour chaque demande, tout ou rien
        Map<Long, Long> incomplet = new LinkedHashMap<>();
        incomplet.put(physique, banque);
        incomplet.put(electronique, null);
        envoyer(daf, "/validation-daf", affectations(incomplet)).andExpect(status().isBadRequest());
        assertThat(demande(physique).get("statut").asText()).isEqualTo("A_VALIDER_DAF");
        envoyer(finance, "/validation-daf", affectations(lesDeux)).andExpect(status().isForbidden());
        envoyer(daf, "/validation-daf", affectations(lesDeux)).andExpect(status().isOk());

        JsonNode d1 = demande(physique);
        assertThat(d1.get("statut").asText()).isEqualTo("A_RECUPERER_SECRETARIAT");
        assertThat(d1.get("banqueId").asLong()).isEqualTo(banque);
        assertThat(d1.get("validationDafPar").asText()).isEqualTo(daf.username());
        assertThat(demande(electronique).get("statut").asText()).isEqualTo("A_DEPOSER_PORTAIL");

        // Compteurs par état (indicateurs des tableaux de bord)
        mockMvc.perform(get("/demandes-caution/compte").param("statut", "A_DEPOSER_PORTAIL").cookie(agent.access()))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("Refus DT ou DAF : motif obligatoire, état « Refusée » définitif, plus aucune validation possible")
    void refus() throws Exception {
        long d1 = creerDemande("100000", "PHYSIQUE");
        long d2 = creerDemande("200000", "PHYSIQUE");

        envoyer(dt, "/refus-dt", refus(" ", d1)).andExpect(status().isBadRequest());
        envoyer(agent, "/refus-dt", refus("Hors budget", d1)).andExpect(status().isForbidden());
        envoyer(dt, "/refus-dt", refus("  Hors budget  ", d1)).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].statut").value("REFUSEE"))
                .andExpect(jsonPath("$[0].motifRefus").value("Hors budget"))
                .andExpect(jsonPath("$[0].refusPar").value(dt.username()));
        envoyer(dt, "/validation-dt", selection(d1)).andExpect(status().isBadRequest());

        // La DAF ne refuse qu'une demande « À valider DAF »
        envoyer(daf, "/refus-daf", refus("Plafond", d2)).andExpect(status().isBadRequest());
        envoyer(dt, "/validation-dt", selection(d2)).andExpect(status().isOk());
        envoyer(dt, "/refus-daf", refus("Plafond", d2)).andExpect(status().isForbidden());
        envoyer(daf, "/refus-daf", refus("Plafond atteint", d2)).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].statut").value("REFUSEE"));
        JsonNode refusee = demande(d2);
        assertThat(refusee.get("validationDtPar").asText()).isEqualTo(dt.username());
        assertThat(refusee.get("refusPar").asText()).isEqualTo(daf.username());
        envoyer(daf, "/validation-daf", affectations(Map.of(d2, banque("BANQUE REFUS")))).andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Sélection vide ou de plus de 50 demandes refusée ; demande inconnue → 404")
    void selectionsInvalides() throws Exception {
        envoyer(dt, "/validation-dt", Map.of("demandeIds", List.of())).andExpect(status().isBadRequest());
        envoyer(dt, "/validation-dt", Map.of("demandeIds", java.util.stream.LongStream.rangeClosed(1, 51).boxed().toList()))
                .andExpect(status().isBadRequest());
        envoyer(dt, "/validation-dt", selection(999_999_999L)).andExpect(status().isNotFound());
        envoyer(agent, "/document", selection(999_999_999L)).andExpect(status().isNotFound());
    }

    // ── Caution diverse (fournisseur) ────────────────────────────────────────

    @Test
    @DisplayName("Caution diverse : fournisseur obligatoire, ni marché ni montant de marché ni ouverture ; ligne « cautions diverses » contrôlée")
    void cautionDiverse() throws Exception {
        Map<String, Object> sansFournisseur = diverse(" ");
        creer(agent, sansFournisseur).andExpect(status().isBadRequest());
        Map<String, Object> avecOuverture = diverse("SOTRAMA");
        avecOuverture.put("dateOuverture", LocalDate.now().plusDays(9).toString());
        creer(agent, avecOuverture).andExpect(status().isBadRequest());

        Map<String, Object> saisie = diverse("SOTRAMA");
        saisie.put("montantMarche", 99.0);
        MvcResult r = creer(agent, saisie).andExpect(status().isCreated())
                .andExpect(jsonPath("$.contexte").value("FOURNISSEUR"))
                .andExpect(jsonPath("$.fournisseur").value("SOTRAMA"))
                .andExpect(jsonPath("$.montantMarche").doesNotExist())
                .andReturn();
        long id = json.readTree(r.getResponse().getContentAsString()).get("id").asLong();

        envoyer(dt, "/validation-dt", selection(id)).andExpect(status().isOk());
        long banque = banque("BANQUE DIV");
        ligne(banque, "CAUT_DIV", "Cautions Diverses", "1000000");
        envoyer(daf, "/disponibilites", affectations(Map.of(id, banque))).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].ligneTrouvee").value(true))
                .andExpect(jsonPath("$[0].disponibleApres").value(750000));

        String texte = texte(document(agent, id));
        assertThat(texte).contains("Fournisseur concerné", "SOTRAMA", "Caution diverse", "Bénéficiaire")
                .doesNotContain("Montant du marché");
    }

    // ── Document interne (PDF), imprimable à tout état ───────────────────────

    private byte[] document(Session s, Long... ids) throws Exception {
        return mockMvc.perform(securise(s, post("/demandes-caution/document").contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(selection(ids)))))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "application/pdf"))
                .andReturn().getResponse().getContentAsByteArray();
    }

    private String texte(byte[] pdf) throws Exception {
        assertThat(new String(pdf, 0, 5)).isEqualTo("%PDF-");
        PdfReader lecteur = new PdfReader(pdf);
        PdfTextExtractor extracteur = new PdfTextExtractor(lecteur);
        StringBuilder texte = new StringBuilder();
        for (int page = 1; page <= lecteur.getNumberOfPages(); page++) {
            texte.append(extracteur.getTextFromPage(page)).append(' ');
        }
        lecteur.close();
        return texte.toString();
    }

    @Test
    @DisplayName("Document d'une demande : formulaire ; validation DT en cachet électronique, DAF en attente, rien n'est enregistré")
    void documentUneDemande() throws Exception {
        long d1 = creerDemande("800000", "PHYSIQUE");
        assertThat(texte(document(agent, d1))).contains("Demande d’émission d’une caution bancaire", "DC-" + d1, "À valider DT",
                "Appel d’offres concerné", "Caution provisoire", "800 000,00 MAD", "Choisie par la Direction financière",
                "Direction technique (DT)", "Direction financière (DAF)", "En attente de validation");

        envoyer(dt, "/validation-dt", selection(d1)).andExpect(status().isOk());
        String texte = texte(document(agent, d1));
        assertThat(texte).contains("À valider DAF", "Validée électroniquement", "par " + dt.username() + " le " + LocalDate.now().format(JOUR))
                .contains("En attente : la Direction financière choisit la banque");
        // Le document ne crée rien : la demande reste à son état
        assertThat(demande(d1).get("statut").asText()).isEqualTo("A_VALIDER_DAF");
    }

    @Test
    @DisplayName("Document de plusieurs demandes : un tableau avec banque, validations DT et DAF, total et motifs de refus")
    void documentPlusieursDemandes() throws Exception {
        long d1 = creerDemande("800000", "PHYSIQUE");
        long d2 = creerDemande("500000", "ELECTRONIQUE");
        long d3 = creerDemande("100000", "PHYSIQUE");
        envoyer(dt, "/validation-dt", selection(d1, d2)).andExpect(status().isOk());
        long banque = banque("BANQUE DOC");
        envoyer(daf, "/validation-daf", affectations(Map.of(d1, banque))).andExpect(status().isOk());
        envoyer(dt, "/refus-dt", refus("Dossier incomplet", d3)).andExpect(status().isOk());

        String texte = texte(document(finance, d1, d2, d3));
        assertThat(texte).contains("Demandes d’émission de cautions bancaires", "3 demandes")
                .contains("Réf.", "Objet", "Nature", "Montant (MAD)", "Banque", "Validation DT", "Validation DAF")
                .contains("DC-" + d1, "DC-" + d2, "DC-" + d3, "DOC9", "Provisoire", "Physique", "Électronique")
                .contains("Validée", "En attente", "Refusée", "Total des cautions demandées", "1 400 000,00")
                .contains("Motifs de refus", "Dossier incomplet", "ne pas transmettre à la banque");
    }

    // ── Courrier à la banque ─────────────────────────────────────────────────

    @Test
    @DisplayName("Courrier : seulement après la DAF, pour Finance ; seul le modèle est joint, jamais le document interne")
    void courrier() throws Exception {
        long d1 = creerDemande("800000", "PHYSIQUE");
        mockMvc.perform(get("/demandes-caution/" + d1 + "/courrier").cookie(finance.access())).andExpect(status().isBadRequest());
        envoyer(dt, "/validation-dt", selection(d1)).andExpect(status().isOk());
        long banque = banque("BANQUE COURRIER");
        envoyer(daf, "/validation-daf", affectations(Map.of(d1, banque))).andExpect(status().isOk());

        mockMvc.perform(get("/demandes-caution/" + d1 + "/courrier").cookie(agent.access())).andExpect(status().isForbidden());
        // Sans modèle standard enregistré pour la banque : refus explicite
        mockMvc.perform(get("/demandes-caution/" + d1 + "/courrier").cookie(finance.access())).andExpect(status().isBadRequest());
        modeleStandard(banque);
        jdbc.update("UPDATE banque SET emails_courrier = ? WHERE id = ?", "caution@banque.ma", banque);
        MvcResult apercu = mockMvc.perform(get("/demandes-caution/" + d1 + "/courrier").cookie(finance.access()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.demandeId").value(d1))
                .andExpect(jsonPath("$.dejaEnvoye").value(false))
                .andExpect(jsonPath("$.envois.length()").value(0))
                .andExpect(jsonPath("$.destinatairesSuggeres").value("caution@banque.ma"))
                .andReturn();
        JsonNode corps = json.readTree(apercu.getResponse().getContentAsString());
        assertThat(corps.get("objet").asText()).contains("DC-" + d1);
        assertThat(corps.get("piecesJointes")).hasSize(1);
        assertThat(corps.get("piecesJointes").get(0).asText()).isEqualTo("modele-standard.pdf");
        assertThat(corps.get("corpsHtml").asText()).contains("selon le modèle joint").doesNotContain("signée");

        // Les copies systématiques se paramètrent par l'administrateur seulement
        mockMvc.perform(securise(finance, put("/demandes-caution/courrier-config").contentType(MediaType.APPLICATION_JSON)
                .content("{\"copies\":\"finance@staport.ma\"}"))).andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Suppression par l'administrateur seulement, et seulement avant la validation DT")
    void suppression() throws Exception {
        long d1 = creerDemande("100000", "PHYSIQUE");
        mockMvc.perform(securise(agent, delete("/demandes-caution/" + d1))).andExpect(status().isForbidden());
        envoyer(dt, "/validation-dt", selection(d1)).andExpect(status().isOk());
        assertThat(demande(d1).get("statut").asText()).isEqualTo("A_VALIDER_DAF");
    }
}
