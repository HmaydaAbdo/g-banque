package staport.finance.gBanque.leasing;

import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import staport.finance.gBanque.AbstractIntegrationTest;
import staport.finance.gBanque.auth.services.AuthCookieService;
import staport.finance.gBanque.user.entities.User;
import staport.finance.gBanque.user.repositories.UserRepository;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Une règle de commission leasing ajoutée après la saisie d'un contrat ne s'applique pas seule : le rattrapage (action
 * d'administration et migration V20) crée les commissions des échéances prévues, sans toucher aux échéances payées et
 * sans jamais créer de doublon.
 */
class LeasingRattrapageCommissionsIntegrationTest extends AbstractIntegrationTest {

    private static final String PASSWORD = "MotDePasse-Test-1";
    private static final AtomicLong UNICITE = new AtomicLong(900_000);

    @Autowired private MockMvc mockMvc;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private UserRepository userRepository;
    @Autowired private PasswordEncoder passwordEncoder;

    private Cookie admin;
    private long banque;
    private long organisme;

    @BeforeEach
    void preparer() throws Exception {
        String username = "it-" + UUID.randomUUID().toString().substring(0, 8);
        User user = new User(username, passwordEncoder.encode(PASSWORD), true);
        user.setSystemAdmin(true);
        userRepository.save(user);
        admin = mockMvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"" + PASSWORD + "\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getCookie(AuthCookieService.ACCESS_COOKIE);

        long n = UNICITE.incrementAndGet();
        banque = jdbc.queryForObject("INSERT INTO banque (date_creation, date_modification, numero_compte, agence, nom, "
                + "address, devise, logo_data) VALUES (CURRENT_DATE, CURRENT_DATE, 'RC" + n + "', 'Agence', 'Banque rattrapage " + n
                + "', 'Adresse', 'MAD', decode('00', 'hex')) RETURNING id", Long.class);
        organisme = jdbc.queryForObject("INSERT INTO organisme_leasing (date_creation, date_modification, nom) "
                + "VALUES (now(), now(), 'Organisme rattrapage " + n + "') RETURNING id", Long.class);
        jdbc.update("INSERT INTO contrat_cadre (date_debut, date_fin, plafond, date_creation, date_modification, organisme_id, statut) "
                + "VALUES ('2020-01-01', '2099-12-31', 100000000, now(), now(), " + organisme + ", 'ACTIF')");
    }

    @Test
    @DisplayName("Règle ajoutée après le contrat : le rattrapage crée la commission des échéances prévues seulement, et se rejoue sans doublon")
    void rattrapage_echeancesPrevuesSeulement_etIdempotent() throws Exception {
        long contrat = creerContrat();
        assertThat(commissions()).isEmpty();   // aucune règle à la saisie : aucune commission

        jdbc.update("UPDATE echeance_leasing SET statut_paiement = 'PAYE' WHERE contrat_leasing_id = " + contrat + " AND numero_echeance = 1");
        regleParDefaut("11.00");

        mockMvc.perform(post("/echeances-leasing/commissions/rattrapage").cookie(admin)).andExpect(status().isOk());

        List<Map<String, Object>> commissions = commissions();
        assertThat(commissions).hasSize(3);   // 4 échéances (3 mensualités + valeur résiduelle) − 1 payée
        assertThat(commissions).allSatisfy(c -> {
            assertThat(c.get("montant")).hasToString("11.0000");
            assertThat(c.get("status")).isEqualTo("PREVU");
        });
        assertThat(commissions.stream().map(c -> c.get("date_emission").toString()))
                .doesNotContain("2026-11-01")   // date de l'échéance payée
                .containsExactly("2026-12-01", "2027-01-01", "2027-02-01");

        mockMvc.perform(post("/echeances-leasing/commissions/rattrapage").cookie(admin)).andExpect(status().isOk());
        assertThat(commissions()).hasSize(3);
    }

    @Test
    @DisplayName("Banque sans règle leasing : le rattrapage ne crée rien")
    void rattrapage_sansRegle_neCreeRien() throws Exception {
        creerContrat();

        mockMvc.perform(post("/echeances-leasing/commissions/rattrapage").cookie(admin)).andExpect(status().isOk());

        assertThat(commissions()).isEmpty();
    }

    @Test
    @DisplayName("Migrations V20 puis V114 : commissions rattachées à leur échéance, sans numéro de contrat ni doublon")
    void migration_memeResultat_etIdempotente() throws Exception {
        long contrat = creerContrat();
        regleParDefaut("11.00");
        jdbc.update("UPDATE echeance_leasing SET statut_paiement = 'PAYE' WHERE contrat_leasing_id = " + contrat + " AND numero_echeance = 1");

        String sql = migration("V20__rattrapage_commissions_leasing.sql");
        jdbc.execute(sql);
        assertThat(commissions()).hasSize(3);

        jdbc.execute(sql);
        assertThat(commissions()).hasSize(3);

        String v114 = migration("V114__commission_leasing_rattachee_a_echeance.sql");
        jdbc.execute(v114.substring(v114.indexOf("-- Données (rejouable)")));   // le schéma est déjà à jour
        assertRattachees(contrat, 3);

        mockMvc.perform(post("/echeances-leasing/commissions/rattrapage").cookie(admin)).andExpect(status().isOk());
        assertThat(commissions()).hasSize(3);   // le rattrapage reconnaît les commissions rattachées par la migration
    }

    @Test
    @DisplayName("Deux contrats aux mêmes dates : une commission par échéance, et la suppression d'un contrat ne touche que les siennes")
    void deuxContratsMemesDates_commissionParEcheance_etSuppressionCiblee() throws Exception {
        regleParDefaut("11.00");
        long premier = creerContrat();
        long second = creerContrat();
        assertRattachees(premier, 4);
        assertRattachees(second, 4);

        mockMvc.perform(delete("/contratsLeasing/" + premier).cookie(admin)).andExpect(status().is2xxSuccessful());

        assertThat(commissions()).hasSize(4);
        assertRattachees(second, 4);
    }

    @Test
    @DisplayName("Migration V115 : commission datée et reliée à son débit ; un cas qui ne correspond pas reste intact")
    void migration_v115_relieCommissionAuDebit_etRejouable() throws Exception {
        regleParDefaut("11.00");
        long contrat = creerContrat();
        String numero = jdbc.queryForObject("SELECT numero_contrat FROM contrat_leasing WHERE id = " + contrat, String.class);
        long rapprochement = jdbc.queryForObject("INSERT INTO rapprochement (banque_id, created_at, updated_at, statut, "
                + "date_rapprochement) VALUES (" + banque + ", now(), now(), 'EN_COURS', '2026-01-31') RETURNING id", Long.class);
        try {
            long aCorriger = commissionPayee(contrat, 1, null);
            long dejaDatee = commissionPayee(contrat, 2, "2026-01-07");
            long debit = debitOrphelin(rapprochement, 2_000_000_001L);
            long autreDebit = debitOrphelin(rapprochement, 2_000_000_002L);

            // Mêmes requêtes que la migration, appliquées aux identifiants de ce test
            String v115 = migration("V115__commissions_leasing_janvier_2026_rattachees_a_leur_debit.sql");
            String sql = v115.substring(v115.indexOf("-- Données (rejouable)")).replaceFirst("(?s)VALUES .*?(?=\\r?\\n\\),)",
                    "VALUES (" + aCorriger + "::bigint, 2000000001::bigint, " + debit + "::bigint, '" + numero + "', DATE '2026-01-06'), "
                            + "(" + dejaDatee + "::bigint, 2000000002::bigint, " + autreDebit + "::bigint, '" + numero + "', DATE '2026-01-06')");
            jdbc.execute(sql);
            jdbc.execute(sql);

            assertThat(jdbc.queryForMap("SELECT date_operation::text AS operation, date_valeur::text AS valeur FROM commission "
                    + "WHERE id = " + aCorriger)).containsEntry("operation", "2026-01-06").containsEntry("valeur", "2026-01-06");
            assertThat(referent(debit)).isEqualTo(aCorriger);
            assertThat(jdbc.queryForObject("SELECT date_operation::text FROM commission WHERE id = " + dejaDatee, String.class))
                    .isEqualTo("2026-01-07");
            assertThat(referent(autreDebit)).isEqualTo(2_000_000_002L);
        } finally {
            jdbc.update("DELETE FROM transaction WHERE rapprochement_id = " + rapprochement);
            jdbc.update("DELETE FROM rapprochement WHERE id = " + rapprochement);
        }
    }

    @Test
    @DisplayName("Migration V116 : commission recréée pour l'échéance prélevée et reliée à son débit, une seule fois")
    void migration_v116_recreeLaCommissionDuDebit_etRejouable() throws Exception {
        long contrat = creerContrat();   // aucune règle : aucune commission
        String numero = jdbc.queryForObject("SELECT numero_contrat FROM contrat_leasing WHERE id = " + contrat, String.class);
        jdbc.update("UPDATE echeance_leasing SET statut_paiement = 'PAYE', date_operation = '2026-01-06' "
                + "WHERE contrat_leasing_id = " + contrat + " AND numero_echeance = 1");
        long rapprochement = jdbc.queryForObject("INSERT INTO rapprochement (banque_id, created_at, updated_at, statut, "
                + "date_rapprochement) VALUES (" + banque + ", now(), now(), 'EN_COURS', '2026-02-28') RETURNING id", Long.class);
        try {
            long debit = debitOrphelin(rapprochement, 2_000_000_003L);
            String v116 = migration("V116__commission_leasing_090693_recreee_pour_son_debit.sql");
            String sql = v116.substring(v116.indexOf("-- Données (rejouable)")).replaceFirst("(?s)VALUES .*?(?=\\r?\\n\\),)",
                    "VALUES (" + debit + "::bigint, 2000000003::bigint, '" + numero + "')");
            jdbc.execute(sql);
            jdbc.execute(sql);

            Map<String, Object> commission = jdbc.queryForMap("SELECT k.id, k.status, k.libelle, k.date_emission::text AS emission, "
                    + "e.date_echeance::text AS echeance, k.date_operation::text AS operation FROM commission k "
                    + "JOIN echeance_leasing e ON e.id = k.echeance_leasing_id WHERE e.contrat_leasing_id = " + contrat);
            assertThat(commission).containsEntry("status", "PAYE").containsEntry("libelle", "Commission Prelevement Leasing")
                    .containsEntry("operation", "2026-01-06").containsEntry("emission", commission.get("echeance"));
            assertThat(commissions()).hasSize(1);
            assertThat(referent(debit)).isEqualTo(((Number) commission.get("id")).longValue());
        } finally {
            jdbc.update("DELETE FROM transaction WHERE rapprochement_id = " + rapprochement);
            jdbc.update("DELETE FROM rapprochement WHERE id = " + rapprochement);
        }
    }

    private long commissionPayee(long contrat, int numeroEcheance, String dateOperation) {
        long echeance = jdbc.queryForObject("UPDATE echeance_leasing SET date_operation = '2026-01-06' WHERE contrat_leasing_id = "
                + contrat + " AND numero_echeance = " + numeroEcheance + " RETURNING id", Long.class);
        return jdbc.queryForObject("UPDATE commission SET status = 'PAYE', date_operation = CAST(? AS date) "
                + "WHERE echeance_leasing_id = " + echeance + " RETURNING id", Long.class, dateOperation);
    }

    private long debitOrphelin(long rapprochement, long referent) {
        return jdbc.queryForObject("INSERT INTO transaction (rapprochement_id, banque_id, transaction_source, referent, debit, "
                + "date_operations, date_valeur, libelle, observation) VALUES (" + rapprochement + ", " + banque + ", 'COMMISSION', "
                + referent + ", 11, '2026-01-06', '2026-01-06', 'FRAIS PRLVT LEASING', 'FRAIS PRLVT LEASING') RETURNING id", Long.class);
    }

    private long referent(long transaction) {
        return jdbc.queryForObject("SELECT referent FROM transaction WHERE id = " + transaction, Long.class);
    }

    private void assertRattachees(long contrat, int nombre) {
        assertThat(jdbc.queryForList("SELECT k.libelle, k.observation FROM commission k "
                + "JOIN echeance_leasing e ON e.id = k.echeance_leasing_id AND e.date_echeance = k.date_emission "
                + "WHERE e.contrat_leasing_id = " + contrat))
                .hasSize(nombre)
                .allSatisfy(c -> assertThat(c.values()).containsOnly("Commission Prelevement Leasing"));
    }

    private String migration(String fichier) throws Exception {
        return new String(getClass().getClassLoader().getResourceAsStream("db/migration/" + fichier).readAllBytes(),
                StandardCharsets.UTF_8);
    }

    private long creerContrat() throws Exception {
        String numero = "RC-" + UNICITE.incrementAndGet();
        String reponse = mockMvc.perform(post("/contratsLeasing").cookie(admin).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"numeroContrat\":\"" + numero + "\",\"banqueDePrelevementId\":" + banque
                                + ",\"organismeLeasingId\":" + organisme + ",\"immobilisation\":\"Engin\",\"montantAchatTTC\":10000.00"
                                + ",\"dateDebut\":\"2026-11-01\",\"periodeEnMois\":3,\"typeContrat\":\"LINEAIRE\",\"valeurResiduelle\":1.00"
                                + ",\"phases\":[{\"numeroPhase\":1,\"dureeMois\":3,\"mensualiteTTC\":4000.00}]}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return Long.parseLong(reponse.replaceAll("^\\{\"id\":(\\d+).*$", "$1"));
    }

    private void regleParDefaut(String montant) {
        jdbc.update("INSERT INTO commission_config (banque_id, montant, type, commission_condition) VALUES (" + banque + ", " + montant
                + ", 'LEASING', 'DEFAULT')");
    }

    private List<Map<String, Object>> commissions() {
        return jdbc.queryForList("SELECT montant, status, date_emission FROM commission WHERE operation = 'LEASING' AND banque_id = "
                + banque + " ORDER BY date_emission");
    }
}
