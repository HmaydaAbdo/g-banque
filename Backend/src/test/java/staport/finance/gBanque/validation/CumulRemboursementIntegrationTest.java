package staport.finance.gBanque.validation;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.DisplayName;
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
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * GBAN-40 — pour un marché, le cumul des remboursements payés ne dépasse pas celui des déblocages payés sans
 * confirmation : à la validation d'un remboursement et à la modification d'une ligne payée, pour les trois modules
 * concernés (préfinancement, droit constaté, factoring). Un dépassement confirmé passe ; sans dépassement, aucune question.
 */
class CumulRemboursementIntegrationTest extends AbstractIntegrationTest {

    private static final String PASSWORD = "MotDePasse-Test-1";

    /** Un module : table, source de transaction et route de modification. */
    record Cas(String nom, String table, String source, String route, boolean avecBanqueDansLaModification) {
        @Override public String toString() { return nom; }
    }

    static Stream<Cas> cas() {
        return Stream.of(
                new Cas("Préfinancement", "prefinancement", "PREFINANCEMENT", "/prefinancements/", false),
                new Cas("Droit constaté", "droit_constate", "DROIT_CONSTATE", "/droitsConstate/", true),
                new Cas("Factoring", "factoring", "FACTORING", "/factoring/", true));
    }

    @Autowired private MockMvc mockMvc;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private UserRepository userRepository;
    @Autowired private PasswordEncoder passwordEncoder;

    private Cookie admin;

    record Contexte(long banque, long marche, long rapprochement) { }

    // ── Validation ─────────────────────────────────────────────────────────────

    @ParameterizedTest(name = "{0} : remboursement qui dépasse les déblocages → confirmation demandée, rien n'est validé")
    @MethodSource("cas")
    @DisplayName("Validation sans confirmation")
    void validation_depassementSansConfirmation(Cas c) throws Exception {
        Contexte ctx = contexte();
        ligne(c, ctx, "DEBLOCAGE", "PAYE", 1000);
        long remboursement = ligne(c, ctx, "REMBOURSEMENT", "PREVU", 1500);

        valider(c, ctx, remboursement, false)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("Confirmation requise"))
                .andExpect(jsonPath("$.message").value(containsString("500,00")));

        assertThat(statut(c, remboursement)).isEqualTo("PREVU");
        assertThat(compter("transaction", "transaction_source = '" + c.source() + "' AND referent = " + remboursement)).isZero();
    }

    @ParameterizedTest(name = "{0} : dépassement confirmé → validé")
    @MethodSource("cas")
    @DisplayName("Validation confirmée")
    void validation_depassementConfirme(Cas c) throws Exception {
        Contexte ctx = contexte();
        ligne(c, ctx, "DEBLOCAGE", "PAYE", 1000);
        long remboursement = ligne(c, ctx, "REMBOURSEMENT", "PREVU", 1500);

        valider(c, ctx, remboursement, true).andExpect(status().isCreated());

        assertThat(statut(c, remboursement)).isEqualTo("PAYE");
    }

    @ParameterizedTest(name = "{0} : remboursement dans la limite des déblocages → validé sans question")
    @MethodSource("cas")
    @DisplayName("Validation sans dépassement")
    void validation_sansDepassement(Cas c) throws Exception {
        Contexte ctx = contexte();
        ligne(c, ctx, "DEBLOCAGE", "PAYE", 1000);
        long remboursement = ligne(c, ctx, "REMBOURSEMENT", "PREVU", 1000);

        valider(c, ctx, remboursement, false).andExpect(status().isCreated());

        assertThat(statut(c, remboursement)).isEqualTo("PAYE");
    }

    @ParameterizedTest(name = "{0} : un déblocage seulement prévu ne compte pas")
    @MethodSource("cas")
    @DisplayName("Seuls les déblocages payés comptent")
    void validation_deblocagePrevuNeComptePas(Cas c) throws Exception {
        Contexte ctx = contexte();
        ligne(c, ctx, "DEBLOCAGE", "PREVU", 5000);
        long remboursement = ligne(c, ctx, "REMBOURSEMENT", "PREVU", 100);

        valider(c, ctx, remboursement, false).andExpect(status().isConflict());
    }

    @ParameterizedTest(name = "{0} : le cumul est propre à chaque marché")
    @MethodSource("cas")
    @DisplayName("Cumul par marché")
    void validation_cumulParMarche(Cas c) throws Exception {
        Contexte ctx = contexte();
        long autreMarche = insererLigne("marches", Map.of("banque_id", ctx.banque()));
        ligne(c, ctx.banque(), autreMarche, "DEBLOCAGE", "PAYE", 10_000);
        long remboursement = ligne(c, ctx, "REMBOURSEMENT", "PREVU", 100);

        valider(c, ctx, remboursement, false).andExpect(status().isConflict());
    }

    @ParameterizedTest(name = "{0} : un lot dépasse au deuxième remboursement → tout-ou-rien, confirmation demandée")
    @MethodSource("cas")
    @DisplayName("Lot : cumul des remboursements du lot")
    void validation_lot(Cas c) throws Exception {
        Contexte ctx = contexte();
        ligne(c, ctx, "DEBLOCAGE", "PAYE", 1000);
        long premier = ligne(c, ctx, "REMBOURSEMENT", "PREVU", 600);
        long second = ligne(c, ctx, "REMBOURSEMENT", "PREVU", 600);

        valider(c, ctx, List.of(premier, second), false).andExpect(status().isConflict());

        assertThat(statut(c, premier)).isEqualTo("PREVU");
        assertThat(statut(c, second)).isEqualTo("PREVU");
    }

    // ── Modification ───────────────────────────────────────────────────────────

    @ParameterizedTest(name = "{0} : baisser un déblocage payé sous les remboursements → confirmation demandée")
    @MethodSource("cas")
    @DisplayName("Modification d'un déblocage payé")
    void modification_deblocagePayeBaisse(Cas c) throws Exception {
        Contexte ctx = contexte();
        long deblocage = ligne(c, ctx, "DEBLOCAGE", "PAYE", 1000);
        ligne(c, ctx, "REMBOURSEMENT", "PAYE", 800);

        modifier(c, ctx, deblocage, "DEBLOCAGE", 500, false)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("Confirmation requise"));
        assertThat(montant(c, deblocage)).isEqualByComparingTo("1000");

        modifier(c, ctx, deblocage, "DEBLOCAGE", 500, true).andExpect(status().isOk());
        assertThat(montant(c, deblocage)).isEqualByComparingTo("500");
    }

    @ParameterizedTest(name = "{0} : monter un remboursement payé au-dessus des déblocages → confirmation demandée")
    @MethodSource("cas")
    @DisplayName("Modification d'un remboursement payé")
    void modification_remboursementPayeMonte(Cas c) throws Exception {
        Contexte ctx = contexte();
        ligne(c, ctx, "DEBLOCAGE", "PAYE", 1000);
        long remboursement = ligne(c, ctx, "REMBOURSEMENT", "PAYE", 800);

        modifier(c, ctx, remboursement, "REMBOURSEMENT", 1200, false).andExpect(status().isConflict());
        assertThat(montant(c, remboursement)).isEqualByComparingTo("800");

        modifier(c, ctx, remboursement, "REMBOURSEMENT", 1200, true).andExpect(status().isOk());
    }

    @ParameterizedTest(name = "{0} : modifier une ligne payée sans changer montant, sens ni marché → aucune question")
    @MethodSource("cas")
    @DisplayName("Modification sans effet sur le cumul")
    void modification_sansEffetSurLeCumul(Cas c) throws Exception {
        Contexte ctx = contexte();
        ligne(c, ctx, "DEBLOCAGE", "PAYE", 1000);
        long remboursement = ligne(c, ctx, "REMBOURSEMENT", "PAYE", 1500);   // déjà au-dessus (donnée ancienne)

        modifier(c, ctx, remboursement, "REMBOURSEMENT", 1500, false).andExpect(status().isOk());
    }

    @ParameterizedTest(name = "{0} : une ligne seulement prévue se modifie librement")
    @MethodSource("cas")
    @DisplayName("Modification d'une ligne prévue")
    void modification_lignePrevue(Cas c) throws Exception {
        Contexte ctx = contexte();
        ligne(c, ctx, "DEBLOCAGE", "PAYE", 1000);
        long remboursement = ligne(c, ctx, "REMBOURSEMENT", "PREVU", 800);

        modifier(c, ctx, remboursement, "REMBOURSEMENT", 5000, false).andExpect(status().isOk());
    }

    // ── Accès ──────────────────────────────────────────────────────────────────

    private ResultActions valider(Cas c, Contexte ctx, long id, boolean confirme) throws Exception {
        return valider(c, ctx, List.of(id), confirme);
    }

    private ResultActions valider(Cas c, Contexte ctx, List<Long> ids, boolean confirme) throws Exception {
        Map<String, Object> corps = new HashMap<>();
        corps.put("transactionSource", c.source());
        corps.put("banqueId", ctx.banque());
        corps.put("ids", ids);
        corps.put("dateValeur", LocalDate.now().toString());
        corps.put("dateOperation", LocalDate.now().toString());
        corps.put("tauxTva", 0);
        corps.put("rapprochementId", ctx.rapprochement());
        if (confirme) {
            corps.put("confirmerDepassement", true);
        }
        return mockMvc.perform(post("/rapprochement/process").cookie(admin()).contentType(MediaType.APPLICATION_JSON)
                .content(new ObjectMapper().writeValueAsString(corps)));
    }

    private ResultActions modifier(Cas c, Contexte ctx, long id, String type, int montant, boolean confirme) throws Exception {
        Map<String, Object> corps = new HashMap<>();
        corps.put("marcheId", ctx.marche());
        corps.put("dateEmission", LocalDate.now().toString());
        corps.put("montant", montant);
        corps.put("type", type);
        if (c.avecBanqueDansLaModification()) {
            corps.put("banqueId", ctx.banque());
        }
        if (confirme) {
            corps.put("confirmerDepassement", true);
        }
        return mockMvc.perform(put(c.route() + id).cookie(admin()).contentType(MediaType.APPLICATION_JSON)
                .content(new ObjectMapper().writeValueAsString(corps)));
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

    private Contexte contexte() {
        long banque = insererLigne("banque", Map.of("mode_agios_prefinancement", "TRIMESTRIEL"));
        long marche = insererLigne("marches", Map.of("banque_id", banque));
        long rapprochement = insererLigne("rapprochement", Map.of("banque_id", banque, "statut", "EN_COURS"));
        return new Contexte(banque, marche, rapprochement);
    }

    private long ligne(Cas c, Contexte ctx, String type, String statut, int montant) {
        return ligne(c, ctx.banque(), ctx.marche(), type, statut, montant);
    }

    private long ligne(Cas c, long banque, long marche, String type, String statut, int montant) {
        Map<String, Object> v = new HashMap<>();
        v.put("marche_id", marche);
        v.put("banque_id", banque);
        v.put("type", type);
        v.put("status", statut);
        v.put("montant", new BigDecimal(montant));
        v.put("date_emission", LocalDate.now().toString());
        if ("PAYE".equals(statut)) {
            v.put("date_valeur", LocalDate.now().toString());
            v.put("date_operation", LocalDate.now().toString());
        }
        return insererLigne(c.table(), v);
    }

    private String statut(Cas c, long id) {
        return jdbc.queryForObject("SELECT status FROM " + c.table() + " WHERE id = " + id, String.class);
    }

    private BigDecimal montant(Cas c, long id) {
        return jdbc.queryForObject("SELECT montant FROM " + c.table() + " WHERE id = " + id, BigDecimal.class);
    }

    private long compter(String table, String condition) {
        return jdbc.queryForObject("SELECT count(*) FROM " + table + " WHERE " + condition, Long.class);
    }

    private long insererLigne(String table, Map<String, Object> valeurs) {
        return SqlFixtures.insererLigne(jdbc, table, valeurs);
    }
}
