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
 * Circuit des demandes après l'enregistrement, par HTTP : dossier de signature, scan DT (« À signer DAF »), banques et
 * disponibilité des lignes, scan DT + DAF (« À récupérer par secrétariat »), aperçu du courrier, règles de
 * modification et de suppression selon l'état.
 */
class DossierSignatureIntegrationTest extends AbstractIntegrationTest {

    private static final String PASSWORD = "MotDePasse-Test-1";
    private static final AtomicLong UNICITE = new AtomicLong(900_000);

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
        username = "dossier-" + UUID.randomUUID().toString().substring(0, 8);
        User user = new User(username, passwordEncoder.encode(PASSWORD), true);
        user.setSystemAdmin(true);
        userRepository.save(user);
        MvcResult login = mockMvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"" + username + "\",\"password\":\"" + PASSWORD + "\"}")).andReturn();
        access = login.getResponse().getCookie(AuthCookieService.ACCESS_COOKIE);
        xsrf = login.getResponse().getCookie("XSRF-TOKEN");
        assertThat(access).isNotNull();
    }

    // ── Données ──────────────────────────────────────────────────────────────

    private long banque(String nom) {
        long n = UNICITE.incrementAndGet();
        return jdbc.queryForObject("INSERT INTO banque (date_creation, date_modification, numero_compte, agence, nom, address, devise, "
                + "logo_data) VALUES (CURRENT_DATE, CURRENT_DATE, 'DS" + n + "', 'Agence', '" + nom + n + "', 'Adresse', 'MAD', "
                + "decode('00', 'hex')) RETURNING id", Long.class);
    }

    private void ligneProvisoire(long banque, String plafond) {
        jdbc.update("INSERT INTO nature_ligne_fonctionnelle (date_creation, date_modification, code, portee, description, label) "
                + "VALUES (CURRENT_DATE, CURRENT_DATE, 'CAUT_PROV', 'GENERALE_ET_SPECIFIQUE', 'essai', 'Cautions Provisoires') ON CONFLICT DO NOTHING");
        long nature = jdbc.queryForObject("SELECT id FROM nature_ligne_fonctionnelle WHERE code = 'CAUT_PROV'", Long.class);
        jdbc.update("INSERT INTO ligne_fonctionnelle (banque_id, nature_ligne_id, actif, date_depart, date_fin, taux, plafond, "
                + "date_creation, date_modification) VALUES (" + banque + ", " + nature + ", true, DATE '2026-01-01', "
                + "DATE '2030-12-31', 1.25, " + plafond + ", now(), now())");
    }

    private void modeleStandard(long banque) {
        jdbc.update("INSERT INTO modele_standard_caution_banque (banque_id, nom_fichier, type_contenu, contenu, cree_par, created_at) "
                + "VALUES (" + banque + ", 'modele-standard.pdf', 'application/pdf', decode('255044462d', 'hex'), 'test', now())");
    }

    private Map<String, Object> demande(String montant) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("referenceContexte", "AO-DS-" + UNICITE.incrementAndGet());
        m.put("nomMarche", "Travaux de test");
        m.put("montantMarche", 44512054.80);
        m.put("typeCaution", "PROVISOIRE");
        m.put("montantCaution", new java.math.BigDecimal(montant));
        m.put("maitreOuvrage", "DPETL");
        m.put("dateSouhaitee", LocalDate.now().plusDays(5).toString());
        m.put("villeExecution", "Meknès");
        m.put("dateOuverture", LocalDate.now().plusDays(7).toString());
        m.put("marcheId", null);
        m.put("modeleCaution", "STANDARD");
        m.put("modeDepot", "PHYSIQUE");
        return m;
    }

    private MockHttpServletRequestBuilder securise(MockHttpServletRequestBuilder b) {
        return b.cookie(access, xsrf).header("X-XSRF-TOKEN", xsrf.getValue());
    }

    private long creerDemande(String montant) throws Exception {
        var b = multipart(HttpMethod.POST, "/demandes-caution");
        b.file(new MockMultipartFile("demande", "", MediaType.APPLICATION_JSON_VALUE, json.writeValueAsBytes(demande(montant))));
        MvcResult r = mockMvc.perform(securise(b)).andExpect(status().isCreated()).andReturn();
        return json.readTree(r.getResponse().getContentAsString()).get("id").asLong();
    }

    private ResultActions ouvrir(Long... ids) throws Exception {
        return mockMvc.perform(securise(post("/dossiers-signature").contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("demandeIds", List.of(ids))))));
    }

    private long idDossier(ResultActions a) throws Exception {
        return json.readTree(a.andReturn().getResponse().getContentAsString()).get("id").asLong();
    }

    private ResultActions deposer(String chemin, long dossier, String nom) throws Exception {
        var b = multipart(HttpMethod.POST, "/dossiers-signature/" + dossier + chemin);
        b.file(new MockMultipartFile("fichier", nom, "application/pdf", "%PDF-1.4 scan".getBytes()));
        return mockMvc.perform(securise(b));
    }

    private ResultActions affecter(String chemin, HttpMethod methode, long dossier, Map<Long, Long> banques) throws Exception {
        List<Map<String, Object>> liste = banques.entrySet().stream()
                .map(e -> Map.<String, Object>of("demandeId", e.getKey(), "banqueId", e.getValue())).toList();
        MockHttpServletRequestBuilder b = methode == HttpMethod.PUT ? put("/dossiers-signature/" + dossier + chemin)
                : post("/dossiers-signature/" + dossier + chemin);
        return mockMvc.perform(securise(b.contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("affectations", liste)))));
    }

    private String statutDemande(long id) throws Exception {
        return json.readTree(mockMvc.perform(get("/demandes-caution/" + id).cookie(access)).andReturn()
                .getResponse().getContentAsString()).get("statut").asText();
    }

    // ── Scénarios ────────────────────────────────────────────────────────────

    @Test
    @DisplayName("Parcours complet : dossier → scan DT → banques et disponibilité → scan DT + DAF → aperçu du courrier")
    void parcoursComplet() throws Exception {
        long d1 = creerDemande("800000");
        long d2 = creerDemande("500000");
        ResultActions ouverture = ouvrir(d1, d2).andExpect(status().isCreated())
                .andExpect(jsonPath("$.statut").value("A_SIGNER_DT"))
                .andExpect(jsonPath("$.demandes.length()").value(2))
                .andExpect(jsonPath("$.total").value(1300000));
        long dossier = idDossier(ouverture);

        // Rouvrir les mêmes demandes retrouve le même dossier
        assertThat(idDossier(ouvrir(d1, d2))).isEqualTo(dossier);
        // Une demande déjà placée dans un dossier ne peut pas figurer dans un autre
        long d3 = creerDemande("100000");
        ouvrir(d1, d3).andExpect(status().isConflict());

        // Avant le scan DT : ni banque ni scan signé
        long banque = banque("BANQUE DS");
        ligneProvisoire(banque, "1000000");
        affecter("/banques", HttpMethod.PUT, dossier, Map.of(d1, banque)).andExpect(status().isBadRequest());
        deposer("/scan-signe", dossier, "signe.pdf").andExpect(status().isBadRequest());

        // Scan DT : fichier invalide refusé, puis valide → « À signer DAF » pour toutes les demandes
        var mauvais = multipart(HttpMethod.POST, "/dossiers-signature/" + dossier + "/scan-dt");
        mauvais.file(new MockMultipartFile("fichier", "script.exe", "application/octet-stream", "x".getBytes()));
        mockMvc.perform(securise(mauvais)).andExpect(status().isBadRequest());
        deposer("/scan-dt", dossier, "dt.pdf").andExpect(status().isOk())
                .andExpect(jsonPath("$.statut").value("A_SIGNER_DAF"))
                .andExpect(jsonPath("$.scanDt.nomFichier").value("dt.pdf"));
        assertThat(statutDemande(d1)).isEqualTo("A_SIGNER_DAF");
        assertThat(statutDemande(d2)).isEqualTo("A_SIGNER_DAF");

        // Une demande signée par la DT ne se modifie ni ne se supprime plus
        var modif = multipart(HttpMethod.PUT, "/demandes-caution/" + d1);
        modif.file(new MockMultipartFile("demande", "", MediaType.APPLICATION_JSON_VALUE, json.writeValueAsBytes(demande("1"))));
        mockMvc.perform(securise(modif)).andExpect(status().isBadRequest());
        mockMvc.perform(securise(delete("/demandes-caution/" + d1))).andExpect(status().isBadRequest());
        mockMvc.perform(securise(delete("/dossiers-signature/" + dossier))).andExpect(status().isBadRequest());

        // Disponibilité : plafond 1 000 000, 800 000 puis 500 000 → la deuxième dépasse de 300 000, sans bloquer
        affecter("/disponibilites", HttpMethod.POST, dossier, Map.of(d1, banque, d2, banque)).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].ligneTrouvee").value(true))
                .andExpect(jsonPath("$[0].plafond").value(1000000))
                .andExpect(jsonPath("$[0].disponibleAvant").value(1000000))
                .andExpect(jsonPath("$[0].disponibleApres").value(200000))
                .andExpect(jsonPath("$[0].depassement").value(false))
                .andExpect(jsonPath("$[1].disponibleAvant").value(200000))
                .andExpect(jsonPath("$[1].disponibleApres").value(-300000))
                .andExpect(jsonPath("$[1].depassement").value(true));

        // Une banque sans ligne est signalée, sans erreur
        long sansLigne = banque("BANQUE SANS LIGNE");
        affecter("/disponibilites", HttpMethod.POST, dossier, Map.of(d1, sansLigne)).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].ligneTrouvee").value(false));

        // Scan DT + DAF refusé tant qu'une banque manque
        affecter("/banques", HttpMethod.PUT, dossier, Map.of(d1, banque)).andExpect(status().isOk())
                .andExpect(jsonPath("$.demandes[0].banqueId").value(banque));
        deposer("/scan-signe", dossier, "signe.pdf").andExpect(status().isBadRequest());

        affecter("/banques", HttpMethod.PUT, dossier, Map.of(d2, banque)).andExpect(status().isOk());
        deposer("/scan-signe", dossier, "signe.pdf").andExpect(status().isOk())
                .andExpect(jsonPath("$.statut").value("A_RECUPERER_SECRETARIAT"));
        assertThat(statutDemande(d1)).isEqualTo("A_RECUPERER_SECRETARIAT");
        assertThat(statutDemande(d2)).isEqualTo("A_RECUPERER_SECRETARIAT");

        // Courrier (un par caution) : sans modèle standard enregistré pour la banque → refus explicite ; avec → aperçu complet
        mockMvc.perform(get("/dossiers-signature/" + dossier + "/courriers/" + d1).cookie(access))
                .andExpect(status().isBadRequest());
        modeleStandard(banque);
        MvcResult apercu = mockMvc.perform(get("/dossiers-signature/" + dossier + "/courriers/" + d1).cookie(access))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.demandeId").value(d1))
                .andExpect(jsonPath("$.dejaEnvoye").value(false))
                .andExpect(jsonPath("$.destinatairesSuggeres").value(""))
                .andReturn();
        JsonNode corps = json.readTree(apercu.getResponse().getContentAsString());
        assertThat(corps.get("objet").asText()).contains("DC-" + d1);
        assertThat(corps.get("corpsHtml").asText()).contains("800 000,00".replace(' ', ' '))
                .doesNotContain("500 000,00".replace(' ', ' '));
        assertThat(corps.get("piecesJointes")).hasSize(2);

        // Les adresses de la banque, paramétrées sur sa fiche, sont proposées comme destinataires
        jdbc.update("UPDATE banque SET emails_courrier = ? WHERE id = ?", "caution@banque.ma; agence@banque.ma", banque);
        mockMvc.perform(get("/dossiers-signature/" + dossier + "/courriers/" + d2).cookie(access))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.demandeId").value(d2))
                .andExpect(jsonPath("$.destinatairesSuggeres").value("caution@banque.ma; agence@banque.ma"));
        // Les copies systématiques se paramètrent dans l'administration et sont proposées en copie du courrier
        mockMvc.perform(securise(put("/demandes-caution/courrier-config").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"copies\":\"pas-une-adresse\"}")))
                .andExpect(status().isBadRequest());
        mockMvc.perform(securise(put("/demandes-caution/courrier-config").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"copies\":\"secretariat@staport.ma ; finance@staport.ma\"}")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.copies").value("secretariat@staport.ma ; finance@staport.ma"));
        mockMvc.perform(get("/demandes-caution/courrier-config").cookie(access)).andExpect(status().isOk())
                .andExpect(jsonPath("$.copies").value("secretariat@staport.ma ; finance@staport.ma"));
        mockMvc.perform(get("/dossiers-signature/" + dossier + "/courriers/" + d2).cookie(access))
                .andExpect(jsonPath("$.copiesSuggerees").value("secretariat@staport.ma ; finance@staport.ma"));
        // Une demande étrangère au document est refusée
        mockMvc.perform(get("/dossiers-signature/" + dossier + "/courriers/" + d3).cookie(access))
                .andExpect(status().isBadRequest());

        // Les deux scans se téléchargent
        mockMvc.perform(get("/dossiers-signature/" + dossier + "/scan-dt").cookie(access)).andExpect(status().isOk());
        mockMvc.perform(get("/dossiers-signature/" + dossier + "/scan-signe").cookie(access)).andExpect(status().isOk());
    }

    @Test
    @DisplayName("Un dossier non signé se défait : ses demandes redeviennent libres ; une demande supprimée libère son dossier")
    void dissoudreEtSupprimer() throws Exception {
        long d1 = creerDemande("100000");
        long d2 = creerDemande("200000");
        long dossier = idDossier(ouvrir(d1, d2));
        mockMvc.perform(securise(delete("/dossiers-signature/" + dossier))).andExpect(status().isNoContent());
        mockMvc.perform(get("/dossiers-signature/" + dossier).cookie(access)).andExpect(status().isNotFound());
        // Les demandes sont libres : un nouveau dossier peut les reprendre
        long autre = idDossier(ouvrir(d1));
        assertThat(autre).isNotEqualTo(dossier);
        // Supprimer l'unique demande d'un dossier supprime aussi le dossier
        mockMvc.perform(securise(delete("/demandes-caution/" + d1))).andExpect(status().isNoContent());
        mockMvc.perform(get("/dossiers-signature/" + autre).cookie(access)).andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("Sélection vide ou trop grande refusée ; demande inconnue refusée")
    void selectionsInvalides() throws Exception {
        mockMvc.perform(securise(post("/dossiers-signature").contentType(MediaType.APPLICATION_JSON)
                .content("{\"demandeIds\":[]}"))).andExpect(status().isBadRequest());
        ouvrir(999_999_999L).andExpect(status().isNotFound());
    }

    // ── Document interne à signer (PDF généré par le serveur) ────────────────

    private byte[] telechargerDocument(long dossier) throws Exception {
        return mockMvc.perform(get("/dossiers-signature/" + dossier + "/document").cookie(access))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "application/pdf"))
                .andExpect(header().string("Content-Disposition", org.hamcrest.Matchers.containsString("demandes-caution-" + dossier + ".pdf")))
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
    @DisplayName("Document PDF d'un dossier de plusieurs demandes : une colonne par information, sans référence DC ni colonne Modèle, banque sans « (DAF) », total et cadres de signature")
    void documentPdfPlusieursDemandes() throws Exception {
        long d1 = creerDemande("800000");
        long d2 = creerDemande("500000");
        long dossier = idDossier(ouvrir(d1, d2).andExpect(status().isCreated()));

        String texte = texte(telechargerDocument(dossier));

        assertThat(texte).contains("Demande d’émission de cautions bancaires", "2 cautions")
                .contains("N°", "Objet", "Ville", "Nature", "Montant (MAD)", "Date d’ouverture", "Date souhaitée", "Dépôt", "Banque")
                .contains("Travaux de test", "Meknès", "Provisoire", "Physique", "800 000,00", "500 000,00",
                        LocalDate.now().plusDays(7).format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy")))
                .contains("Total des cautions demandées", "1 300 000,00")
                .contains("Direction technique (DT)", "Direction financière (DF)", "Nom, date et signature")
                .doesNotContain("Banque (DAF)", "DC-" + d1, "Modèle");
    }

    @Test
    @DisplayName("Document PDF d'un dossier d'une seule demande : formulaire détaillé avec banque à compléter par la DF")
    void documentPdfUneDemande() throws Exception {
        long d1 = creerDemande("800000");
        long dossier = idDossier(ouvrir(d1).andExpect(status().isCreated()));

        String texte = texte(telechargerDocument(dossier));

        assertThat(texte).contains("Demande d’émission d’une caution bancaire", "Appel d’offres concerné", "Caution provisoire",
                        "800 000,00 MAD", "Banque émettrice", "À compléter par la Direction financière", "Direction technique (DT)")
                .doesNotContain("DC-" + d1);
    }

    @Test
    @DisplayName("Document PDF : dossier inconnu → 404, sans session → refusé")
    void documentPdfRefus() throws Exception {
        mockMvc.perform(get("/dossiers-signature/987654321/document").cookie(access)).andExpect(status().isNotFound());
        mockMvc.perform(get("/dossiers-signature/1/document")).andExpect(status().is4xxClientError());
    }
}
