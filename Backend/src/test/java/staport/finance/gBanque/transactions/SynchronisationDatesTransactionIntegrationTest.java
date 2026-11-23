package staport.finance.gBanque.transactions;

import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import staport.finance.gBanque.AbstractIntegrationTest;
import staport.finance.gBanque.SqlFixtures;
import staport.finance.gBanque.auth.services.AuthCookieService;
import staport.finance.gBanque.transactions.enums.TransactionSource;
import staport.finance.gBanque.user.entities.User;
import staport.finance.gBanque.user.repositories.UserRepository;

import java.sql.Statement;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * GBAN-43 — la transaction fait foi pour les dates : modifier ses dates les recopie dans l'opération source, pour
 * chacun des types de source qui ont un référent daté (un cas par type).
 */
class SynchronisationDatesTransactionIntegrationTest extends AbstractIntegrationTest {

    private static final String PASSWORD = "MotDePasse-Test-1";
    private static final AtomicLong IDS = new AtomicLong(940_000);
    private static final int ANNEE = LocalDate.now().getYear() - 1;
    private static final LocalDate ANCIENNE = LocalDate.of(ANNEE, 1, 1);
    private static final LocalDate NOUVELLE_VALEUR = LocalDate.of(ANNEE, 3, 5);
    private static final LocalDate NOUVELLE_OPERATION = LocalDate.of(ANNEE, 3, 7);

    @Autowired private MockMvc mockMvc;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private UserRepository userRepository;
    @Autowired private PasswordEncoder passwordEncoder;

    private Cookie admin;

    /** Source de transaction → table de l'opération source, plus les valeurs propres à ce type pour que sa ligne soit chargeable. */
    static Stream<Arguments> sources() {
        return Stream.of(
                cas(TransactionSource.LEASING, "echeance_leasing"),
                cas(TransactionSource.CMT, "echeance_cmt"),
                cas(TransactionSource.CHEQUE, "cheques"),
                cas(TransactionSource.LCN_DECAISSEMENT, "lcns"),
                cas(TransactionSource.LCN_ENCAISSEMENT, "lcns"),
                cas(TransactionSource.LCN_ESCOMPTE, "lcns"),
                cas(TransactionSource.Virement, "virements"),
                cas(TransactionSource.MiseADisposition, "mises_a_disposition"),
                cas(TransactionSource.PREFINANCEMENT, "prefinancement", "marche_id", "AUTO"),
                cas(TransactionSource.DROIT_CONSTATE, "droit_constate"),
                cas(TransactionSource.DECOMPTES, "decompte"),
                cas(TransactionSource.COMMISSION, "commission"),
                cas(TransactionSource.AGIOS, "agios", "status", "PAYE", "type_agios", "FACILITE_CAISSE", "periodicite", "TRIMESTRIEL",
                        "periode_numero", 1, "annee", ANNEE, "montant_calcule", 100),
                cas(TransactionSource.FRAIS_BANCAIRE, "frais_bancaire"),
                cas(TransactionSource.FACTORING, "factoring"),
                cas(TransactionSource.PRELEVEMENT, "prelevement"),
                cas(TransactionSource.IMPOT_TAXE, "impot_et_taxe"),
                cas(TransactionSource.RESTITUTION, "restitution"),
                cas(TransactionSource.OPERATION_ERRONE, "operation_errone"),
                cas(TransactionSource.VIREMENT_INTERNATIONAL, "virements_internationaux"),
                cas(TransactionSource.IMPAYEE, "impayee"),
                cas(TransactionSource.PROVISION, "provision"));
    }

    private static Arguments cas(TransactionSource source, String table, Object... valeurs) {
        Map<String, Object> extra = new HashMap<>();
        for (int i = 0; i < valeurs.length; i += 2) {
            extra.put((String) valeurs[i], valeurs[i + 1]);
        }
        return Arguments.of(source, table, extra);
    }

    @ParameterizedTest(name = "{0} : les dates modifiées sur la transaction sont recopiées dans la table {1}")
    @MethodSource("sources")
    @DisplayName("Modification d'une transaction : dates recopiées dans l'opération source")
    void edition_recopieLesDates(TransactionSource source, String table, Map<String, Object> extra) throws Exception {
        long banque = nouvelleBanque();
        Map<String, Object> valeurs = new HashMap<>(extra);
        valeurs.put("banque_id", banque);
        if ("AUTO".equals(valeurs.get("marche_id"))) {
            valeurs.put("marche_id", nouveauMarche(banque));
        }
        valeurs.put("date_valeur", ANCIENNE.toString());
        valeurs.put("date_operation", ANCIENNE.toString());
        long referent = SqlFixtures.insererLigne(jdbc, table, valeurs);
        long transaction = transaction(banque, source, referent);

        String corps = "{\"dateValeur\":\"" + NOUVELLE_VALEUR + "\",\"dateOperation\":\"" + NOUVELLE_OPERATION
                + "\",\"libelle\":\"LIBELLE\",\"observation\":\"OBS\",\"tauxTva\":0.0}";
        mockMvc.perform(patch("/transactions/" + transaction).cookie(admin())
                .contentType(MediaType.APPLICATION_JSON).content(corps))
                .andExpect(status().isOk());

        assertThat(date(table, "date_valeur", referent)).as("date de valeur de %s", source).isEqualTo(NOUVELLE_VALEUR);
        assertThat(date(table, "date_operation", referent)).as("date d'opération de %s", source).isEqualTo(NOUVELLE_OPERATION);
    }

    // ── Accès ──────────────────────────────────────────────────────────────────

    private LocalDate date(String table, String colonne, long id) {
        return jdbc.queryForObject("SELECT " + colonne + " FROM " + table + " WHERE id = ?", java.sql.Date.class, id).toLocalDate();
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
        long id = IDS.incrementAndGet();
        sql("INSERT INTO banque (id, date_creation, date_modification, numero_compte, agence, nom, address, devise, logo_data) "
                + "VALUES (" + id + ", now(), now(), 'IT-SYNC-" + id + "', 'AGENCE', 'BANQUE SYNC " + id + "', 'ADRESSE', 'MAD', decode('00', 'hex'))");
        return id;
    }

    /** Opération portée par un marché (la synchronisation lit la banque du marché). */
    private long nouveauMarche(long banque) {
        long marche = IDS.incrementAndGet();
        sql("INSERT INTO marches (id, banque_id, actif, created_at, modified_at, montant, numero, maitre_douvrage, nom) "
                + "VALUES (" + marche + ", " + banque + ", true, now(), now(), 10000000.00, 'M-" + marche + "', 'MO', 'MARCHE " + marche + "')");
        return marche;
    }

    private long transaction(long banque, TransactionSource source, long referent) {
        long rapprochement = jdbc.queryForObject("INSERT INTO rapprochement (banque_id, date_rapprochement, statut, created_at, updated_at) "
                + "VALUES (" + banque + ", '" + ANNEE + "-02-01', 'CLOTURE_DEFINITIVE', now(), now()) RETURNING id", Long.class);
        return jdbc.queryForObject("INSERT INTO transaction (rapprochement_id, banque_id, transaction_source, referent, debit, credit, "
                        + "libelle, observation, date_emission, date_valeur, date_operations, tva_deductible, tva_collectee, created_at, updated_at) "
                        + "VALUES (?, ?, ?, ?, 1000.00, 0, 'ANCIEN', 'OBS', ?, ?, ?, 0, 0, now(), now()) RETURNING id",
                Long.class, rapprochement, banque, source.name(), referent, java.sql.Date.valueOf(ANCIENNE),
                java.sql.Date.valueOf(ANCIENNE), java.sql.Date.valueOf(ANCIENNE));
    }

    private void sql(String requete) {
        jdbc.execute((java.sql.Connection c) -> {
            try (Statement st = c.createStatement()) {
                st.execute("SET session_replication_role = replica");
                try {
                    st.execute(requete);
                } finally {
                    st.execute("SET session_replication_role = DEFAULT");
                }
                return null;
            }
        });
    }
}
