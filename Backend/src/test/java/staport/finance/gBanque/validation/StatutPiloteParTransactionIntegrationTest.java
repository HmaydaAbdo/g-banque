package staport.finance.gBanque.validation;

import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;
import staport.finance.gBanque.AbstractIntegrationTest;
import staport.finance.gBanque.SqlFixtures;
import staport.finance.gBanque.auth.services.AuthCookieService;
import staport.finance.gBanque.user.entities.User;
import staport.finance.gBanque.user.repositories.UserRepository;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * GBAN-70 : le statut d'une opération source est piloté uniquement par sa transaction de rapprochement.
 *
 * <ul>
 *   <li>aucune route ne bascule plus un statut à la main (ni vers « payé », ni vers « prévu ») ;</li>
 *   <li>annuler la transaction remet l'opération à son état initial, efface ses dates et trace la suppression ;</li>
 *   <li>une transaction d'un rapprochement définitivement clôturé ne s'annule pas : rien ne change.</li>
 * </ul>
 *
 * <p>Les lignes sont insérées en SQL (colonnes obligatoires remplies automatiquement, clés étrangères suspendues sauf la
 * banque, réelle). Les échéances de leasing et de CMT et les opérations de crédit spot ont leurs propres tests
 * d'annulation ; la vérification des routes, elle, couvre toutes les sources.
 */
class StatutPiloteParTransactionIntegrationTest extends AbstractIntegrationTest {

    private static final String PASSWORD = "MotDePasse-Test-1";
    private static final AtomicLong IDS_BANQUE = new AtomicLong(910_000);

    /** Un type d'opération : table, colonne de statut, valeurs, source de transaction et ancienne route de bascule. */
    record Cas(String nom, String table, String colonneStatut, String valide, String initial, String source, String ancienneRoute) {
        @Override public String toString() { return nom; }
    }

    static Stream<Cas> cas() {
        return Stream.of(
                new Cas("Agios", "agios", "status", "PAYE", "PREVU", "AGIOS", "/agios/{id}/toggle-status"),
                new Cas("Commission", "commission", "status", "PAYE", "PREVU", "COMMISSION", "/commissions/{id}/toggle-status"),
                new Cas("Décompte", "decompte", "status", "PAYE", "PREVU", "DECOMPTES", "/decomptes/{id}/toggle"),
                new Cas("Droit constaté", "droit_constate", "status", "PAYE", "PREVU", "DROIT_CONSTATE", "/droitsConstate/{id}/status/toggle"),
                new Cas("Factoring", "factoring", "status", "PAYE", "PREVU", "FACTORING", "/factoring/{id}/toggleStatus"),
                new Cas("Frais bancaire", "frais_bancaire", "status", "PAYE", "PREVU", "FRAIS_BANCAIRE", "/frais-bancaire/{id}/toggle-status"),
                new Cas("Impayée", "impayee", "status", "PAYE", "PREVU", "IMPAYEE", "/impayees/{id}/toggle-status"),
                new Cas("Impôt / Taxe", "impot_et_taxe", "status", "PAYE", "PREVU", "IMPOT_TAXE", "/impots-taxes/{id}/toggle-status"),
                new Cas("Opération erronée", "operation_errone", "status", "PAYE", "PREVU", "OPERATION_ERRONE", "/operation-errone/{id}/toggle-status"),
                new Cas("Préfinancement", "prefinancement", "status", "PAYE", "PREVU", "PREFINANCEMENT", "/prefinancements/{id}/status/toggle"),
                new Cas("Prélèvement", "prelevement", "status", "PAYE", "PREVU", "PRELEVEMENT", "/prelevements/{id}/toggle-status"),
                new Cas("Provision", "provision", "status", "PAYE", "PREVU", "PROVISION", "/provision/{id}/toggle-status"),
                new Cas("Restitution", "restitution", "status", "PAYE", "PREVU", "RESTITUTION", "/restitutions/{id}/toggle-status"),
                new Cas("Chèque", "cheques", "statut", "REGLE", "ENCOURS", "CHEQUE", "/cheques/toggle/{id}"),
                new Cas("LCN", "lcns", "statut", "REGLE", "ENCOURS", "LCN_DECAISSEMENT", "/lcns/toggle/{id}"),
                new Cas("LCN (escompte)", "lcns", "statut", "REGLE", "ENCOURS", "LCN_ESCOMPTE", "/lcns/toggle/{id}"),
                new Cas("Mise à disposition", "mises_a_disposition", "statut", "REGLE", "ENCOURS", "MiseADisposition", "/misesADisposition/toggle/{id}"),
                new Cas("Virement", "virements", "statut", "REGLE", "ENCOURS", "Virement", "/virements/toggle/{id}"),
                new Cas("Virement international", "virements_internationaux", "statut", "REGLE", "ENCOURS", "VIREMENT_INTERNATIONAL", "/virements-internationaux/toggle/{id}")
        );
    }

    @Autowired private MockMvc mockMvc;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private UserRepository userRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired @Qualifier("requestMappingHandlerMapping") private RequestMappingHandlerMapping mappings;

    private Cookie admin;

    // ── Aucune bascule manuelle ────────────────────────────────────────────────

    @Test
    @DisplayName("Aucune route de l'API ne bascule un statut à la main")
    void aucuneRouteDeBascule() {
        Pattern bascule = Pattern.compile("(?i)toggle|remettre-prevu|/status/");
        List<String> routes = mappings.getHandlerMethods().keySet().stream()
                .flatMap(info -> info.getPatternValues().stream())
                .filter(p -> bascule.matcher(p).find())
                .toList();
        assertThat(routes).as("routes de bascule de statut").isEmpty();
    }

    @ParameterizedTest(name = "{0} : l'ancienne route de bascule n'existe plus, le statut ne change pas")
    @MethodSource("cas")
    void ancienneRoute_sansEffet(Cas c) throws Exception {
        long id = ligne(c, c.initial(), nouvelleBanque());

        mockMvc.perform(patch(c.ancienneRoute().replace("{id}", String.valueOf(id))).cookie(admin()))
                .andExpect(r -> assertThat(r.getResponse().getStatus()).as("statut HTTP").isBetween(400, 499));

        assertThat(statut(c, id)).isEqualTo(c.initial());
    }

    // ── Retour à « prévu » : uniquement par l'annulation de la transaction ─────

    @ParameterizedTest(name = "{0} : annuler la transaction → retour à l'état initial, dates effacées, suppression tracée")
    @MethodSource("cas")
    void annulation_remetEnCours(Cas c) throws Exception {
        long banque = nouvelleBanque();
        long id = ligne(c, c.valide(), banque);
        jdbc.update("UPDATE " + c.table() + " SET date_valeur = DATE '2026-03-05', date_operation = DATE '2026-03-07' WHERE id = " + id);
        long transaction = transaction(c, id, banque, "EN_COURS");

        annuler(transaction).andExpect(status().is2xxSuccessful());

        assertThat(statut(c, id)).isEqualTo(c.initial());
        assertThat(compter("transaction", "id = " + transaction)).isZero();
        assertThat(compter(c.table(), "id = " + id + " AND date_valeur IS NULL AND date_operation IS NULL"))
                .as("dates de %s effacées avec la transaction", c.nom()).isEqualTo(1);
        assertThat(compter("log", "entity_name = 'Transaction' AND entity_id = " + transaction))
                .as("suppression de la transaction %d tracée", transaction).isPositive();
    }

    @ParameterizedTest(name = "{0} : rapprochement clôturé définitivement → refus, rien ne change")
    @MethodSource("cas")
    void clotureDefinitive_refus(Cas c) throws Exception {
        long banque = nouvelleBanque();
        long id = ligne(c, c.valide(), banque);
        long transaction = transaction(c, id, banque, "CLOTURE_DEFINITIVE");

        annuler(transaction).andExpect(status().isBadRequest());

        assertThat(statut(c, id)).isEqualTo(c.valide());
        assertThat(compter("transaction", "id = " + transaction)).isEqualTo(1);
    }

    // ── Accès ──────────────────────────────────────────────────────────────────

    private org.springframework.test.web.servlet.ResultActions annuler(long transaction) throws Exception {
        return mockMvc.perform(delete("/rapprochement/annuler/" + transaction).cookie(admin()));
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

    private long nouvelleBanque() {
        long id = IDS_BANQUE.incrementAndGet();
        insererLigne("banque", Map.of("id", id));
        return id;
    }

    private long insererLigne(String table, Map<String, Object> valeurs) {
        return SqlFixtures.insererLigne(jdbc, table, valeurs);
    }

    private long ligne(Cas c, String statut, long banque) {
        Map<String, Object> v = new HashMap<>();
        v.put(c.colonneStatut(), statut);
        for (String colonneBanque : List.of("banque_id", "banque_encaissement_id")) {
            v.put(colonneBanque, banque);
        }
        if ("agios".equals(c.table())) {
            v.put("montant_facture", 100);   // saisie manuelle : le montant saisi est le facturé
        }
        if (List.of("prefinancement", "factoring", "droit_constate").contains(c.table())) {
            v.put("marche_id", insererLigne("marches", Map.of("banque_id", banque)));   // les mappeurs lisent le marché
        }
        return insererLigne(c.table(), v);
    }

    private long transaction(Cas c, long referent, long banque, String statutRapprochement) {
        // Un seul rapprochement EN_COURS par banque (SqlFixtures) ; un rapprochement clôturé peut être créé à volonté.
        long idRapprochement;
        if ("EN_COURS".equals(statutRapprochement)) {
            idRapprochement = SqlFixtures.rapprochementEnCours(jdbc, banque, "2026-01-01");
        } else {
            Map<String, Object> rapprochement = new HashMap<>();
            rapprochement.put("banque_id", banque);
            rapprochement.put("statut", statutRapprochement);
            idRapprochement = insererLigne("rapprochement", rapprochement);
        }

        Map<String, Object> t = new HashMap<>();
        t.put("rapprochement_id", idRapprochement);
        t.put("transaction_source", c.source());
        t.put("referent", referent);
        t.put("banque_id", banque);
        return insererLigne("transaction", t);
    }

    private String statut(Cas c, long id) {
        return jdbc.queryForObject("SELECT " + c.colonneStatut() + " FROM " + c.table() + " WHERE id = " + id, String.class);
    }

    private long compter(String table, String condition) {
        return jdbc.queryForObject("SELECT count(*) FROM " + table + " WHERE " + condition, Long.class);
    }
}
