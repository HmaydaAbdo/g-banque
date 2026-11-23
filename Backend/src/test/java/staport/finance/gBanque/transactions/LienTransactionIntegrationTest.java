package staport.finance.gBanque.transactions;

import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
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

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * GBAN-42 — intégrité du lien opération ↔ transaction : une opération rattachée à une transaction ne se supprime pas
 * (quel que soit son statut, un cas par type d'opération), et une opération n'a jamais deux transactions (index unique).
 */
class LienTransactionIntegrationTest extends AbstractIntegrationTest {

    private static final String PASSWORD = "MotDePasse-Test-1";

    /** Un type d'opération : table, colonne et valeur du statut « non réglé » (supprimable), source, route. */
    record Cas(String nom, String table, String colonneStatut, String initial, String source, String route) {
        @Override public String toString() { return nom; }
    }

    static Stream<Cas> cas() {
        return Stream.of(
                new Cas("Agios", "agios", "status", "PREVU", "AGIOS", "/agios/"),
                new Cas("Commission", "commission", "status", "PREVU", "COMMISSION", "/commissions/"),
                new Cas("Décompte", "decompte", "status", "PREVU", "DECOMPTES", "/decomptes/"),
                new Cas("Droit constaté", "droit_constate", "status", "PREVU", "DROIT_CONSTATE", "/droitsConstate/"),
                new Cas("Factoring", "factoring", "status", "PREVU", "FACTORING", "/factoring/"),
                new Cas("Frais bancaire", "frais_bancaire", "status", "PREVU", "FRAIS_BANCAIRE", "/frais-bancaire/"),
                new Cas("Impayée", "impayee", "status", "PREVU", "IMPAYEE", "/impayees/"),
                new Cas("Impôt / Taxe", "impot_et_taxe", "status", "PREVU", "IMPOT_TAXE", "/impots-taxes/"),
                new Cas("Opération erronée", "operation_errone", "status", "PREVU", "OPERATION_ERRONE", "/operation-errone/"),
                new Cas("Préfinancement", "prefinancement", "status", "PREVU", "PREFINANCEMENT", "/prefinancements/"),
                new Cas("Prélèvement", "prelevement", "status", "PREVU", "PRELEVEMENT", "/prelevements/"),
                new Cas("Provision", "provision", "status", "PREVU", "PROVISION", "/provision/"),
                new Cas("Restitution", "restitution", "status", "PREVU", "RESTITUTION", "/restitutions/"),
                new Cas("Chèque", "cheques", "statut", "ENCOURS", "CHEQUE", "/cheques/"),
                new Cas("LCN", "lcns", "statut", "ENCOURS", "LCN_DECAISSEMENT", "/lcns/"),
                new Cas("LCN (escompte)", "lcns", "statut", "ENCOURS", "LCN_ESCOMPTE", "/lcns/"),
                new Cas("Virement", "virements", "statut", "ENCOURS", "Virement", "/virements/"),
                new Cas("Virement international", "virements_internationaux", "statut", "ENCOURS", "VIREMENT_INTERNATIONAL", "/virements-internationaux/"));
    }

    @Autowired private MockMvc mockMvc;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private UserRepository userRepository;
    @Autowired private PasswordEncoder passwordEncoder;

    private Cookie admin;

    @ParameterizedTest(name = "{0} : une opération non réglée mais liée à une transaction ne se supprime pas")
    @MethodSource("cas")
    @DisplayName("Suppression refusée si une transaction est liée")
    void supprimer_refuseeSiTransactionLiee(Cas c) throws Exception {
        long banque = insererLigne("banque", Map.of());
        long id = ligne(c, banque);
        long transaction = transaction(c, id, banque);

        supprimer(c, id)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("transaction de rapprochement est liée")));

        assertThat(compter(c.table(), "id = " + id)).as("opération conservée").isEqualTo(1);
        assertThat(compter("transaction", "id = " + transaction)).as("transaction conservée").isEqualTo(1);
    }

    @ParameterizedTest(name = "{0} : sans transaction liée, la suppression reste possible")
    @MethodSource("cas")
    @DisplayName("Suppression sans transaction")
    void supprimer_possibleSansTransaction(Cas c) throws Exception {
        long id = ligne(c, insererLigne("banque", Map.of()));

        supprimer(c, id).andExpect(status().is2xxSuccessful());

        assertThat(compter(c.table(), "id = " + id)).isZero();
    }

    @Test
    @DisplayName("Index unique : une opération n'a jamais deux transactions")
    void indexUnique_refuseUneSecondeTransaction() {
        long banque = insererLigne("banque", Map.of());
        Cas c = cas().findFirst().orElseThrow();
        long id = ligne(c, banque);
        transaction(c, id, banque);

        assertThatThrownBy(() -> transaction(c, id, banque))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ux_transaction_source_referent");
    }

    @Test
    @DisplayName("Index unique : deux sources différentes peuvent porter le même identifiant de référent")
    void indexUnique_laSourceFaitPartieDeLaCle() {
        long banque = insererLigne("banque", Map.of());
        Cas commission = new Cas("Commission", "commission", "status", "PREVU", "COMMISSION", "/commissions/");
        Cas decompte = new Cas("Décompte", "decompte", "status", "PREVU", "DECOMPTES", "/decomptes/");

        transaction(commission, 777_777, banque);
        transaction(decompte, 777_777, banque);

        assertThat(compter("transaction", "referent = 777777")).isEqualTo(2);
    }

    // ── Accès ──────────────────────────────────────────────────────────────────

    private ResultActions supprimer(Cas c, long id) throws Exception {
        return mockMvc.perform(delete(c.route() + id).cookie(admin()).contentType(MediaType.APPLICATION_JSON));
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

    private long ligne(Cas c, long banque) {
        Map<String, Object> v = new HashMap<>();
        v.put(c.colonneStatut(), c.initial());
        v.put("banque_id", banque);
        v.put("banque_encaissement_id", banque);
        if (c.table().equals("agios")) {
            v.put("montant_facture", 100);
        }
        if (List.of("prefinancement", "factoring", "droit_constate").contains(c.table())) {
            v.put("marche_id", insererLigne("marches", Map.of("banque_id", banque)));
        }
        return insererLigne(c.table(), v);
    }

    private long transaction(Cas c, long referent, long banque) {
        long rapprochement = insererLigne("rapprochement", Map.of("banque_id", banque, "statut", "EN_COURS"));
        Map<String, Object> t = new HashMap<>();
        t.put("rapprochement_id", rapprochement);
        t.put("transaction_source", c.source());
        t.put("referent", referent);
        t.put("banque_id", banque);
        return insererLigne("transaction", t);
    }

    private long compter(String table, String condition) {
        return jdbc.queryForObject("SELECT count(*) FROM " + table + " WHERE " + condition, Long.class);
    }

    private long insererLigne(String table, Map<String, Object> valeurs) {
        return SqlFixtures.insererLigne(jdbc, table, valeurs);
    }
}
