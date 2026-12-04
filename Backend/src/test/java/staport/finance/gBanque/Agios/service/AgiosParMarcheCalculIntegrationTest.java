package staport.finance.gBanque.Agios.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import staport.finance.gBanque.AbstractIntegrationTest;
import staport.finance.gBanque.Agios.dtos.AgiosComplementRequestDto;
import staport.finance.gBanque.Agios.dtos.AgiosRequestDto;
import staport.finance.gBanque.Agios.enums.TypeAgios;
import staport.finance.gBanque.Agios.exceptions.AgiosBusinessException;

import java.math.BigDecimal;
import java.sql.Statement;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * GBAN-92 : le calcul de nuit crée et recalcule un agios par banque, marché et période pour les types calculés par marché
 * (ici le factoring) ; l'agios payé d'un marché reste figé pendant que les autres marchés continuent d'être calculés ; une
 * période encore portée par un agios payé sans marché (antérieure à la division) n'est plus calculée.
 */
class AgiosParMarcheCalculIntegrationTest extends AbstractIntegrationTest {

    private static final long BANQUE = 974101L;
    private static final long MARCHE_A = 974101L;
    private static final long MARCHE_B = 974102L;
    private static final long BANQUE_HISTORIQUE = 974111L;
    private static final long MARCHE_HISTORIQUE = 974111L;

    @Autowired private AgiosOrchestrateurService orchestrateur;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private AgiosService agiosService;

    private static final long BANQUE_FUSION = 974131L;
    private static final long MARCHE_FUSION_A = 974131L;
    private static final long MARCHE_FUSION_B = 974132L;

    private static final long BANQUE_EDITION = 974121L;
    private static final long MARCHE_EDITION = 974121L;

    @Test
    @DisplayName("Un agios par marché ; l'agios payé d'un marché est figé, l'autre marché reste calculé")
    void unAgiosParMarche() {
        LocalDate debutAnnee = LocalDate.now().withDayOfYear(1);
        int annee = debutAnnee.getYear();
        preparerBanque(BANQUE, new long[] {MARCHE_A, MARCHE_B}, new String[] {"M-A", "M-B"}, debutAnnee);

        orchestrateur.calculQuotidienAutomatique();

        assertThat(jdbc.queryForObject("SELECT string_agg(libelle, ';' ORDER BY libelle) FROM agios "
                        + "WHERE banque_id = ? AND type_agios = 'FACTORING' AND annee = ? AND periode_numero = 1", String.class, BANQUE, annee))
                .isEqualTo("AGIOS / FACTORING 01/" + annee + " – M-A;AGIOS / FACTORING 01/" + annee + " – M-B");
        assertThat(jdbc.queryForObject("SELECT string_agg(observation, ';' ORDER BY observation) FROM agios "
                        + "WHERE banque_id = ? AND type_agios = 'FACTORING' AND annee = ? AND periode_numero = 1", String.class, BANQUE, annee))
                .as("observation : type, marché et période, sans numéro d'agios")
                .isEqualTo("Factoring – Marché M-A – 01/" + annee + ";Factoring – Marché M-B – 01/" + annee);
        Long agiosA = idAgios(MARCHE_A, annee);
        Long agiosB = idAgios(MARCHE_B, annee);
        for (Long id : new Long[] {agiosA, agiosB}) {
            assertThat(jdbc.queryForObject("SELECT count(*) FROM agios_journalier j JOIN agios a ON a.id = j.agios_id "
                    + "WHERE a.id = ? AND j.marche_id IS DISTINCT FROM a.marche_id", Integer.class, id))
                    .as("le détail de l'agios %s ne porte que son marché", id).isZero();
            BigDecimal somme = jdbc.queryForObject("SELECT sum(agios_ttc) FROM agios_journalier WHERE agios_id = ?", BigDecimal.class, id);
            assertThat(somme).isPositive();
            assertThat(jdbc.queryForObject("SELECT montant_calcule FROM agios WHERE id = ?", BigDecimal.class, id)).isEqualByComparingTo(somme);
        }

        // Finance paie l'agios du marché A : il est figé ; le marché B continue d'être recalculé, sans doublon.
        jdbc.update("UPDATE agios SET status = 'PAYE', montant_calcule = 1, montant_facture = 1000 WHERE id = ?", agiosA);
        Integer recalculsA = jdbc.queryForObject("SELECT sum(nb_recalculs) FROM agios_journalier WHERE agios_id = ?", Integer.class, agiosA);
        Integer recalculsB = jdbc.queryForObject("SELECT sum(nb_recalculs) FROM agios_journalier WHERE agios_id = ?", Integer.class, agiosB);
        orchestrateur.calculQuotidienAutomatique();

        assertThat(jdbc.queryForObject("SELECT montant_calcule FROM agios WHERE id = ?", BigDecimal.class, agiosA)).isEqualByComparingTo("1");
        assertThat(jdbc.queryForObject("SELECT sum(nb_recalculs) FROM agios_journalier WHERE agios_id = ?", Integer.class, agiosA))
                .as("détail de l'agios payé non réécrit").isEqualTo(recalculsA);
        assertThat(jdbc.queryForObject("SELECT sum(nb_recalculs) FROM agios_journalier WHERE agios_id = ?", Integer.class, agiosB))
                .as("l'autre marché est recalculé").isGreaterThan(recalculsB);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM agios WHERE banque_id = ? AND type_agios = 'FACTORING' AND annee = ? "
                + "AND periode_numero = 1", Integer.class, BANQUE, annee)).as("aucun doublon").isEqualTo(2);
    }

    @Test
    @DisplayName("Une période portée par un agios payé sans marché n'est plus calculée par marché")
    void periodeHistoriqueFigee() {
        LocalDate debutAnnee = LocalDate.now().withDayOfYear(1);
        int annee = debutAnnee.getYear();
        preparerBanque(BANQUE_HISTORIQUE, new long[] {MARCHE_HISTORIQUE}, new String[] {"M-H"}, debutAnnee);
        jdbc.update("INSERT INTO agios (type_agios, periodicite, periode_numero, annee, montant_calcule, montant_facture, banque_id, "
                + "date_emission, libelle, observation, status) VALUES ('FACTORING', 'MENSUEL', 1, ?, 50, 55, ?, ?, 'HISTO', 'HISTO', 'PAYE')",
                annee, BANQUE_HISTORIQUE, debutAnnee);

        orchestrateur.calculQuotidienAutomatique();

        assertThat(jdbc.queryForObject("SELECT count(*) FROM agios WHERE banque_id = ? AND type_agios = 'FACTORING' AND annee = ? "
                + "AND periode_numero = 1", Integer.class, BANQUE_HISTORIQUE, annee)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT montant_calcule FROM agios WHERE banque_id = ? AND periode_numero = 1 AND annee = ? "
                + "AND type_agios = 'FACTORING'", BigDecimal.class, BANQUE_HISTORIQUE, annee)).isEqualByComparingTo("50");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM agios_journalier WHERE banque_id = ? AND type_agios = 'FACTORING' "
                + "AND date_valeur < ?", Integer.class, BANQUE_HISTORIQUE, debutAnnee.plusMonths(1))).as("aucun détail recalculé").isZero();
    }

    @Test
    @DisplayName("Agios de marché : banque, type, période et calculé non modifiables ; le complément reprend le marché")
    void agiosDeMarcheEditionEtComplement() {
        LocalDate debutAnnee = LocalDate.now().withDayOfYear(1);
        int annee = debutAnnee.getYear();
        preparerBanque(BANQUE_EDITION, new long[] {MARCHE_EDITION}, new String[] {"M-E"}, debutAnnee);
        Long id = jdbc.queryForObject("INSERT INTO agios (type_agios, periodicite, periode_numero, annee, montant_calcule, banque_id, "
                + "date_emission, libelle, observation, status, marche_id) VALUES ('DROIT_CONSTATE', 'TRIMESTRIEL', 1, ?, 100, ?, ?, "
                + "'AGIOS / DROITS CONSTATÉS T1 – M-E', 'O', 'PREVU', ?) RETURNING id", Long.class, annee, BANQUE_EDITION, debutAnnee, MARCHE_EDITION);

        assertThatThrownBy(() -> agiosService.updateAgios(id, new AgiosRequestDto("L", "O", null, BANQUE_EDITION, debutAnnee,
                TypeAgios.DROIT_CONSTATE, "TRIMESTRIEL", 2, annee, new BigDecimal("100"))))
                .isInstanceOf(AgiosBusinessException.class).hasMessageContaining("marché M-E");
        // Le libellé seul se modifie.
        agiosService.updateAgios(id, new AgiosRequestDto("Libellé revu", "O", null, BANQUE_EDITION, debutAnnee,
                TypeAgios.DROIT_CONSTATE, "TRIMESTRIEL", 1, annee, new BigDecimal("100")));
        assertThat(jdbc.queryForObject("SELECT libelle FROM agios WHERE id = ?", String.class, id)).isEqualTo("Libellé revu");

        jdbc.update("UPDATE agios SET status = 'PAYE', montant_facture = 100 WHERE id = ?", id);
        var complement = agiosService.creerComplement(id, new AgiosComplementRequestDto("Complément", "O", new BigDecimal("5"), debutAnnee));
        assertThat(complement.marcheNumero()).isEqualTo("M-E");
        assertThat(jdbc.queryForObject("SELECT marche_id FROM agios WHERE id = ?", Long.class, complement.id())).isEqualTo(MARCHE_EDITION);
    }

    @Test
    @DisplayName("GBAN-93 : le calcul de nuit recalcule les agios de marché fusionnés et le calculé de leur fusion suit")
    void fusionRecalculeeLaNuit() {
        LocalDate debutAnnee = LocalDate.now().withDayOfYear(1);
        int annee = debutAnnee.getYear();
        preparerBanque(BANQUE_FUSION, new long[] {MARCHE_FUSION_A, MARCHE_FUSION_B}, new String[] {"M-FA", "M-FB"}, debutAnnee);
        orchestrateur.calculQuotidienAutomatique();
        Long a = idAgios(MARCHE_FUSION_A, annee);
        Long b = idAgios(MARCHE_FUSION_B, annee);
        Long groupe = agiosService.fusionner(java.util.List.of(a, b)).id();

        // Calculés faussés : la nuit les recalcule, et la fusion reprend leur somme.
        jdbc.update("UPDATE agios SET montant_calcule = 1 WHERE id IN (?, ?, ?)", a, b, groupe);
        orchestrateur.calculQuotidienAutomatique();

        BigDecimal somme = jdbc.queryForObject("SELECT sum(montant_calcule) FROM agios WHERE id IN (?, ?)", BigDecimal.class, a, b);
        assertThat(somme).isGreaterThan(new BigDecimal("2"));
        assertThat(jdbc.queryForObject("SELECT montant_calcule FROM agios WHERE id = ?", BigDecimal.class, groupe)).isEqualByComparingTo(somme);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM agios WHERE banque_id = ? AND type_agios = 'FACTORING' AND annee = ? "
                + "AND periode_numero = 1", Integer.class, BANQUE_FUSION, annee)).as("deux agios de marché et leur fusion, rien de plus").isEqualTo(3);
    }

    private Long idAgios(long marche, int annee) {
        return jdbc.queryForObject("SELECT id FROM agios WHERE marche_id = ? AND type_agios = 'FACTORING' AND annee = ? AND periode_numero = 1",
                Long.class, marche, annee);
    }

    private void preparerBanque(long banque, long[] marches, String[] numeros, LocalDate debutAnnee) {
        jdbc.execute((java.sql.Connection c) -> {
            try (Statement st = c.createStatement()) {
                st.execute("SET session_replication_role = replica");
                st.execute("INSERT INTO banque (id, date_creation, date_modification, numero_compte, agence, nom, address, devise, logo_data) "
                        + "VALUES (" + banque + ", now(), now(), 'IT-MARCHE-" + banque + "', 'AGENCE', 'BANQUE " + banque + "', 'ADRESSE', 'MAD', decode('00', 'hex'))");
                st.execute("INSERT INTO nature_ligne_fonctionnelle (id, date_creation, date_modification, code, portee, description, label) "
                        + "VALUES (900213, now(), now(), 'FACTORING', 'GENERALE_ET_SPECIFIQUE', 'essai', 'Factoring') ON CONFLICT DO NOTHING");
                String dates = "'" + debutAnnee + "', '" + debutAnnee + "', '" + debutAnnee + "'";
                for (int i = 0; i < marches.length; i++) {
                    st.execute("INSERT INTO marches (id, banque_id, actif, created_at, modified_at, montant, numero, maitre_douvrage, nom) "
                            + "VALUES (" + marches[i] + ", " + banque + ", true, now(), now(), 10000000.00, '" + numeros[i] + "', 'MO', 'MARCHE " + numeros[i] + "')");
                    st.execute("INSERT INTO ligne_fonctionnelle_specifique (actif, date_depart, date_fin, plafond, taux, date_creation, "
                            + "date_modification, marche_id, nature_ligne_id) SELECT true, '" + debutAnnee + "', '" + debutAnnee.plusYears(2)
                            + "', 100000000.00, 5.00, now(), now(), " + marches[i] + ", n.id FROM nature_ligne_fonctionnelle n WHERE n.code = 'FACTORING'");
                    st.execute("INSERT INTO factoring (marche_id, type, status, montant, date_emission, date_operation, date_valeur, libelle, observation) "
                            + "VALUES (" + marches[i] + ", 'DEBLOCAGE', 'PAYE', " + (1000000 * (i + 1)) + ".00, " + dates + ", 'Déblocage', 'essai')");
                }
                st.execute("SET session_replication_role = DEFAULT");
                return null;
            }
        });
    }
}
