package staport.finance.gBanque.transactions;

import staport.finance.gBanque.SqlFixtures;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import staport.finance.gBanque.AbstractIntegrationTest;
import staport.finance.gBanque.auth.services.AuthCookieService;
import staport.finance.gBanque.marches.repositories.MarcheRepository;
import staport.finance.gBanque.transactions.enums.TransactionSource;
import staport.finance.gBanque.user.entities.User;
import staport.finance.gBanque.user.repositories.UserRepository;
import staport.finance.gBanque.validation.services.cumul.DepassementRemboursementService;

import java.math.BigDecimal;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.comparesEqualTo;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * GBAN-66 : la transaction est la source de vérité d'une opération payée. Montant et date d'émission se modifient et se
 * propagent à la source tant que le rapprochement est EN_COURS ou CLOTURE_PROVISOIRE, jamais en CLOTURE_DEFINITIVE ;
 * un remboursement qui dépasse les déblocages demande confirmation (GBAN-40) et le dépassement est calculé sans être stocké.
 */
class ModificationMontantTransactionIntegrationTest extends AbstractIntegrationTest {

    private static final String PASSWORD = "MotDePasse-Test-1";
    private static final AtomicLong IDS = new AtomicLong(985_000);
    private static final int ANNEE = LocalDate.now().getYear() - 1;

    @Autowired private MockMvc mockMvc;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private UserRepository userRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private DepassementRemboursementService depassementService;
    @Autowired private MarcheRepository marcheRepository;

    private Cookie admin;

    @Test
    @DisplayName("Rapprochement en cours : montant et date d'émission modifiés, propagés à la source")
    void enCours_montantEtDateEmissionPropages() throws Exception {
        long banque = nouvelleBanque();
        long ligne = ligne(nouveauMarche(banque), banque, "DEBLOCAGE", 1000);
        long transaction = transaction(banque, "EN_COURS", ligne, 1000);

        modifier(transaction, "\"montant\":1500.50,\"dateEmission\":\"" + ANNEE + "-01-15\"")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.debit", comparesEqualTo(1500.5)));

        assertThat(jdbc.queryForObject("SELECT montant FROM droit_constate WHERE id = ?", BigDecimal.class, ligne))
                .isEqualByComparingTo("1500.50");
        assertThat(jdbc.queryForObject("SELECT date_emission FROM droit_constate WHERE id = ?", java.sql.Date.class, ligne)
                .toLocalDate()).isEqualTo(LocalDate.of(ANNEE, 1, 15));
    }

    @Test
    @DisplayName("Clôture provisoire : le montant est modifiable")
    void clotureProvisoire_montantModifiable() throws Exception {
        long banque = nouvelleBanque();
        long ligne = ligne(nouveauMarche(banque), banque, "DEBLOCAGE", 1000);
        long transaction = transaction(banque, "CLOTURE_PROVISOIRE", ligne, 1000);

        modifier(transaction, "\"montant\":900").andExpect(status().isOk());

        assertThat(jdbc.queryForObject("SELECT montant FROM droit_constate WHERE id = ?", BigDecimal.class, ligne))
                .isEqualByComparingTo("900");
    }

    @Test
    @DisplayName("Clôture définitive : montant et date d'émission refusés, rien n'est modifié")
    void clotureDefinitive_refus() throws Exception {
        long banque = nouvelleBanque();
        long ligne = ligne(nouveauMarche(banque), banque, "DEBLOCAGE", 1000);
        long transaction = transaction(banque, "CLOTURE_DEFINITIVE", ligne, 1000);

        modifier(transaction, "\"montant\":900").andExpect(status().is4xxClientError());
        modifier(transaction, "\"dateEmission\":\"" + ANNEE + "-01-20\"").andExpect(status().is4xxClientError());

        assertThat(jdbc.queryForObject("SELECT montant FROM droit_constate WHERE id = ?", BigDecimal.class, ligne))
                .isEqualByComparingTo("1000");
        assertThat(jdbc.queryForObject("SELECT debit FROM transaction WHERE id = ?", BigDecimal.class, transaction))
                .isEqualByComparingTo("1000");
    }

    @Test
    @DisplayName("Montant nul ou à plus de deux décimales : refusé")
    void montantInvalide() throws Exception {
        long banque = nouvelleBanque();
        long ligne = ligne(nouveauMarche(banque), banque, "DEBLOCAGE", 1000);
        long transaction = transaction(banque, "EN_COURS", ligne, 1000);

        modifier(transaction, "\"montant\":0").andExpect(status().is4xxClientError());
        modifier(transaction, "\"montant\":10.123").andExpect(status().is4xxClientError());
    }

    @Test
    @DisplayName("Remboursement porté au-delà des déblocages : confirmation demandée, puis accepté et dépassement calculé")
    void depassement_confirmation() throws Exception {
        long banque = nouvelleBanque();
        long marche = nouveauMarche(banque);
        ligne(marche, banque, "DEBLOCAGE", 1000);
        long remboursement = ligne(marche, banque, "REMBOURSEMENT", 500);
        long transaction = transaction(banque, "EN_COURS", remboursement, 500);

        modifier(transaction, "\"montant\":1300").andExpect(status().isConflict());
        assertThat(jdbc.queryForObject("SELECT montant FROM droit_constate WHERE id = ?", BigDecimal.class, remboursement))
                .isEqualByComparingTo("500");

        modifier(transaction, "\"montant\":1300,\"confirmerDepassement\":true").andExpect(status().isOk());
        assertThat(jdbc.queryForObject("SELECT montant FROM droit_constate WHERE id = ?", BigDecimal.class, remboursement))
                .isEqualByComparingTo("1300");

        var marcheEntite = marcheRepository.findById(marche).orElseThrow();
        assertThat(depassementService.partsParLigne(TransactionSource.DROIT_CONSTATE, List.of(marcheEntite)).get(remboursement))
                .isEqualByComparingTo("300");
        assertThat(depassementService.depassementsMarches(List.of(marcheEntite)).get(marche)).isEqualByComparingTo("300");
    }

    private ResultActions modifier(long transaction, String champsEnPlus) throws Exception {
        String corps = "{\"dateValeur\":\"" + ANNEE + "-01-10\",\"dateOperation\":\"" + ANNEE + "-01-10\",\"libelle\":\"L\","
                + "\"observation\":\"OBS\",\"tauxTva\":0," + champsEnPlus + "}";
        return mockMvc.perform(patch("/transactions/" + transaction).cookie(admin())
                .contentType(MediaType.APPLICATION_JSON).content(corps));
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
                + "VALUES (" + id + ", now(), now(), 'IT-MNT-" + id + "', 'AGENCE', 'BANQUE MNT " + id + "', 'ADRESSE', 'MAD', decode('00', 'hex'))");
        return id;
    }

    private long nouveauMarche(long banque) {
        long marche = IDS.incrementAndGet();
        sql("INSERT INTO marches (id, banque_id, actif, created_at, modified_at, montant, numero, maitre_douvrage, nom) "
                + "VALUES (" + marche + ", " + banque + ", true, now(), now(), 10000000.00, 'M-" + marche + "', 'MO', 'MARCHE " + marche + "')");
        return marche;
    }

    private long ligne(long marche, long banque, String type, int montant) {
        String d = "'" + ANNEE + "-01-01'";
        return jdbc.queryForObject("INSERT INTO droit_constate (marche_id, banque_id, type, status, montant, date_emission, date_operation, "
                + "date_valeur, libelle, observation) VALUES (" + marche + ", " + banque + ", '" + type + "', 'PAYE', " + montant
                + ", " + d + ", " + d + ", " + d + ", 'L', 'essai') RETURNING id", Long.class);
    }

    private long transaction(long banque, String statut, long referent, int montant) {
        long rapprochement = "EN_COURS".equals(statut) ? SqlFixtures.rapprochementEnCours(jdbc, banque, ANNEE + "-02-01")
                : jdbc.queryForObject("INSERT INTO rapprochement (banque_id, date_rapprochement, statut, created_at, updated_at) "
                + "VALUES (" + banque + ", '" + ANNEE + "-02-01', '" + statut + "', now(), now()) RETURNING id", Long.class);
        java.sql.Date date = java.sql.Date.valueOf(ANNEE + "-01-01");
        return jdbc.queryForObject("INSERT INTO transaction (rapprochement_id, banque_id, transaction_source, referent, debit, credit, "
                        + "libelle, observation, date_emission, date_valeur, date_operations, tva_deductible, tva_collectee, created_at, updated_at) "
                        + "VALUES (?, ?, 'DROIT_CONSTATE', ?, ?, 0, 'L', 'OBS', ?, ?, ?, 0, 0, now(), now()) RETURNING id",
                Long.class, rapprochement, banque, referent, montant, date, date, date);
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
