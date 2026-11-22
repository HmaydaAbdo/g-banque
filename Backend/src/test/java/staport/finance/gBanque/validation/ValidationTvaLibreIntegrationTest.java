package staport.finance.gBanque.validation;

import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import staport.finance.gBanque.AbstractIntegrationTest;
import staport.finance.gBanque.SqlFixtures;
import staport.finance.gBanque.auth.services.AuthCookieService;
import staport.finance.gBanque.user.entities.User;
import staport.finance.gBanque.user.repositories.UserRepository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * TVA en saisie libre à la validation (GBAN-33), de bout en bout par {@code POST /rapprochement/process} : une source par
 * famille de comportement — décaissement seul (Commission, Frais bancaire, Impôt/Taxe) et sens porté par la donnée (Chèque,
 * en décaissement puis en encaissement).
 *
 * <ul>
 *   <li>un taux OU un montant, jamais les deux ni aucun ;</li>
 *   <li>le taux extrait la TVA du TTC ; le montant est repris tel quel, de 0 au montant de l'opération ;</li>
 *   <li>la TVA est déductible sur un décaissement et collectée sur un encaissement ;</li>
 *   <li>une saisie refusée ne laisse rien derrière elle : opération non validée, aucune transaction ;</li>
 *   <li>un vrai lot n'accepte ni montant de TVA, ni libellé, ni observation, et reste tout-ou-rien.</li>
 * </ul>
 *
 * <p>Non couverts ici : les échéances de leasing et de CMT (TVA facultative côté interface, mais le serveur exige toujours
 * un taux ou un montant), dont le graphe de dépendances (contrat, crédit) est trop lourd à fabriquer.
 */
class ValidationTvaLibreIntegrationTest extends AbstractIntegrationTest {

    private static final String PASSWORD = "MotDePasse-Test-1";
    private static final AtomicLong IDS_BANQUE = new AtomicLong(950_000);
    private static final BigDecimal TTC = new BigDecimal("120.00");

    /** Une source : table, colonne de statut, valeurs, source de transaction, sens et colonne de TVA attendue. */
    record Cas(String nom, String table, String colonneStatut, String enCours, String valide, String source,
               String sens, String type, boolean decaissement) {
        @Override public String toString() { return nom; }

        String colonneTva() { return decaissement ? "tva_deductible" : "tva_collectee"; }
    }

    static Stream<Cas> cas() {
        return Stream.of(
                new Cas("Commission", "commission", "status", "PREVU", "PAYE", "COMMISSION", null, null, true),
                new Cas("Frais bancaire", "frais_bancaire", "status", "PREVU", "PAYE", "FRAIS_BANCAIRE", null, null, true),
                new Cas("Impôt / Taxe", "impot_et_taxe", "status", "PREVU", "PAYE", "IMPOT_TAXE", null, null, true),
                new Cas("Chèque décaissement", "cheques", "statut", "ENCOURS", "REGLE", "CHEQUE", "DECAISSEMENT", "DECAISSEMENT", true),
                new Cas("Chèque encaissement", "cheques", "statut", "ENCOURS", "REGLE", "CHEQUE", "ENCAISSEMENT", "ENCAISSEMENT", false)
        );
    }

    @Autowired private MockMvc mockMvc;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private UserRepository userRepository;
    @Autowired private PasswordEncoder passwordEncoder;

    private Cookie admin;

    // ── Saisie valide ──────────────────────────────────────────────────────────

    @ParameterizedTest(name = "{0} : un taux extrait la TVA du TTC")
    @MethodSource("cas")
    @DisplayName("TVA par taux")
    void taux_extraitLaTvaDuTtc(Cas c) throws Exception {
        Contexte ctx = contexte(c);
        long id = ligne(c, ctx);

        valider(c, ctx, List.of(id), Map.of("tauxTva", 20)).andExpect(status().isCreated());

        assertThat(tva(c, id)).isEqualByComparingTo("20.00");
        assertThat(autreTva(c, id)).isEqualByComparingTo("0");
        assertThat(statut(c, id)).isEqualTo(c.valide());
    }

    @ParameterizedTest(name = "{0} : un montant libre est repris tel quel")
    @MethodSource("cas")
    @DisplayName("TVA par montant libre")
    void montantLibre_estReprisTelQuel(Cas c) throws Exception {
        Contexte ctx = contexte(c);
        long id = ligne(c, ctx);

        valider(c, ctx, List.of(id), Map.of("montantTva", "12.34")).andExpect(status().isCreated());

        assertThat(tva(c, id)).isEqualByComparingTo("12.34");
        assertThat(autreTva(c, id)).isEqualByComparingTo("0");
    }

    @ParameterizedTest(name = "{0} : un montant de TVA nul est accepté")
    @MethodSource("cas")
    @DisplayName("TVA nulle")
    void montantNul_estAccepte(Cas c) throws Exception {
        Contexte ctx = contexte(c);
        long id = ligne(c, ctx);

        valider(c, ctx, List.of(id), Map.of("montantTva", "0")).andExpect(status().isCreated());

        assertThat(tva(c, id)).isEqualByComparingTo("0");
        assertThat(statut(c, id)).isEqualTo(c.valide());
    }

    @ParameterizedTest(name = "{0} : un taux de 0 % est accepté")
    @MethodSource("cas")
    @DisplayName("Taux nul")
    void tauxNul_estAccepte(Cas c) throws Exception {
        Contexte ctx = contexte(c);
        long id = ligne(c, ctx);

        valider(c, ctx, List.of(id), Map.of("tauxTva", 0)).andExpect(status().isCreated());

        assertThat(tva(c, id)).isEqualByComparingTo("0");
    }

    @ParameterizedTest(name = "{0} : un montant égal au TTC est accepté")
    @MethodSource("cas")
    @DisplayName("TVA égale au TTC")
    void montantEgalAuTtc_estAccepte(Cas c) throws Exception {
        Contexte ctx = contexte(c);
        long id = ligne(c, ctx);

        valider(c, ctx, List.of(id), Map.of("montantTva", TTC.toPlainString())).andExpect(status().isCreated());

        assertThat(tva(c, id)).isEqualByComparingTo(TTC);
    }

    // ── Saisie refusée : rien ne change ────────────────────────────────────────

    @ParameterizedTest(name = "{0} : un taux ET un montant sont refusés")
    @MethodSource("cas")
    @DisplayName("Taux et montant ensemble")
    void tauxEtMontant_refuses(Cas c) throws Exception {
        refusee(c, Map.of("tauxTva", 20, "montantTva", "10"));
    }

    @ParameterizedTest(name = "{0} : ni taux ni montant sont refusés")
    @MethodSource("cas")
    @DisplayName("Aucune TVA")
    void sansTva_refuse(Cas c) throws Exception {
        refusee(c, Map.of());
    }

    @ParameterizedTest(name = "{0} : un montant supérieur au TTC est refusé")
    @MethodSource("cas")
    @DisplayName("TVA supérieure au TTC")
    void montantSuperieurAuTtc_refuse(Cas c) throws Exception {
        refusee(c, Map.of("montantTva", "120.01"));
    }

    @ParameterizedTest(name = "{0} : un montant négatif est refusé")
    @MethodSource("cas")
    @DisplayName("TVA négative")
    void montantNegatif_refuse(Cas c) throws Exception {
        refusee(c, Map.of("montantTva", "-1"));
    }

    @ParameterizedTest(name = "{0} : un taux hors bornes est refusé")
    @MethodSource("cas")
    @DisplayName("Taux hors bornes")
    void tauxHorsBornes_refuse(Cas c) throws Exception {
        refusee(c, Map.of("tauxTva", 101));
    }

    private void refusee(Cas c, Map<String, Object> tva) throws Exception {
        Contexte ctx = contexte(c);
        long id = ligne(c, ctx);

        valider(c, ctx, List.of(id), tva).andExpect(status().isBadRequest());

        assertThat(statut(c, id)).isEqualTo(c.enCours());
        assertThat(compter("transaction", "transaction_source = '" + c.source() + "' AND referent = " + id)).isZero();
    }

    // ── Saisie en lot ──────────────────────────────────────────────────────────

    @Test
    @DisplayName("Un lot refuse un montant de TVA, un libellé et une observation")
    void lot_refuseLesChampsPropresAUneOperation() throws Exception {
        Cas c = cas().toList().get(0);
        Contexte ctx = contexte(c);
        long un = ligne(c, ctx);
        long deux = ligne(c, ctx);

        for (Map<String, Object> champ : List.of(Map.<String, Object>of("montantTva", "5"),
                Map.<String, Object>of("libelle", "Libellé commun"), Map.<String, Object>of("observation", "Observation commune"))) {
            Map<String, Object> corps = new HashMap<>(champ);
            corps.put("tauxTva", 20);
            valider(c, ctx, List.of(un, deux), corps).andExpect(status().isBadRequest());
        }

        assertThat(statut(c, un)).isEqualTo(c.enCours());
        assertThat(statut(c, deux)).isEqualTo(c.enCours());
    }

    @Test
    @DisplayName("Un lot applique le même taux à toutes les opérations")
    void lot_appliqueLeMemeTaux() throws Exception {
        Cas c = cas().toList().get(0);
        Contexte ctx = contexte(c);
        long un = ligne(c, ctx);
        long deux = ligne(c, ctx);

        valider(c, ctx, List.of(un, deux), Map.of("tauxTva", 20)).andExpect(status().isCreated());

        assertThat(tva(c, un)).isEqualByComparingTo("20.00");
        assertThat(tva(c, deux)).isEqualByComparingTo("20.00");
    }

    @Test
    @DisplayName("Un lot est tout-ou-rien : une opération déjà validée annule tout")
    void lot_toutOuRien() throws Exception {
        Cas c = cas().toList().get(0);
        Contexte ctx = contexte(c);
        long libre = ligne(c, ctx);
        long dejaValidee = ligne(c, ctx, c.valide());

        valider(c, ctx, List.of(libre, dejaValidee), Map.of("tauxTva", 20)).andExpect(status().is4xxClientError());

        assertThat(statut(c, libre)).isEqualTo(c.enCours());
        assertThat(compter("transaction", "transaction_source = '" + c.source() + "' AND referent = " + libre)).isZero();
    }

    // ── Accès ──────────────────────────────────────────────────────────────────

    private ResultActions valider(Cas c, Contexte ctx, List<Long> ids, Map<String, Object> tva) throws Exception {
        Map<String, Object> corps = new HashMap<>(tva);
        corps.put("transactionSource", c.source());
        if (c.sens() != null) {
            corps.put("sens", c.sens());
        }
        corps.put("ids", ids);
        corps.put("dateValeur", LocalDate.now().toString());
        corps.put("dateOperation", LocalDate.now().toString());
        corps.put("rapprochementId", ctx.rapprochement());
        return mockMvc.perform(post("/rapprochement/process").cookie(admin()).contentType(MediaType.APPLICATION_JSON)
                .content(new com.fasterxml.jackson.databind.ObjectMapper().writeValueAsString(corps)));
    }

    private Cookie admin() throws Exception {
        if (admin == null) {
            String username = "it-" + UUID.randomUUID().toString().substring(0, 8);
            User user = new User(username, passwordEncoder.encode(PASSWORD), true);
            user.setSystemAdmin(true);
            userRepository.save(user);
            admin = mockMvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                            .content("{\"username\":\"" + username + "\",\"password\":\"" + PASSWORD + "\"}"))
                    .andExpect(status().isOk())
                    .andReturn().getResponse().getCookie(AuthCookieService.ACCESS_COOKIE);
        }
        return admin;
    }

    // ── Données ────────────────────────────────────────────────────────────────

    /** Une banque et son rapprochement en cours, propres à chaque scénario. */
    record Contexte(long banque, long rapprochement) { }

    private Contexte contexte(Cas c) {
        long banque = IDS_BANQUE.incrementAndGet();
        insererLigne("banque", Map.of("id", banque));
        long rapprochement = insererLigne("rapprochement", Map.of("banque_id", banque, "statut", "EN_COURS"));
        return new Contexte(banque, rapprochement);
    }

    private long ligne(Cas c, Contexte ctx) {
        return ligne(c, ctx, c.enCours());
    }

    private long ligne(Cas c, Contexte ctx, String statut) {
        Map<String, Object> v = new HashMap<>();
        v.put(c.colonneStatut(), statut);
        v.put("banque_id", ctx.banque());
        v.put("montant", TTC);
        if (c.type() != null) {
            v.put("type", c.type());
        }
        return insererLigne(c.table(), v);
    }

    private BigDecimal tva(Cas c, long id) {
        return jdbc.queryForObject("SELECT " + c.colonneTva() + " FROM transaction WHERE transaction_source = '" + c.source()
                + "' AND referent = " + id, BigDecimal.class);
    }

    private BigDecimal autreTva(Cas c, long id) {
        String autre = c.decaissement() ? "tva_collectee" : "tva_deductible";
        return jdbc.queryForObject("SELECT " + autre + " FROM transaction WHERE transaction_source = '" + c.source()
                + "' AND referent = " + id, BigDecimal.class);
    }

    private String statut(Cas c, long id) {
        return jdbc.queryForObject("SELECT " + c.colonneStatut() + " FROM " + c.table() + " WHERE id = " + id, String.class);
    }

    private long compter(String table, String condition) {
        return jdbc.queryForObject("SELECT count(*) FROM " + table + " WHERE " + condition, Long.class);
    }

    private long insererLigne(String table, Map<String, Object> valeurs) {
        return SqlFixtures.insererLigne(jdbc, table, valeurs);
    }
}
