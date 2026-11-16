package staport.finance.gBanque.Agios.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import staport.finance.gBanque.AbstractIntegrationTest;

import java.math.BigDecimal;
import java.sql.Statement;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Un agios repris qui porte son détail journalier est calculé au sein de l'agios : le calcul nocturne met à jour
 * son montant calculé et ses lignes journalières, sans recréer de période calculée.
 */
class AgiosReprisCalculIntegrationTest extends AbstractIntegrationTest {

    private static final long BANQUE = 900201L;
    private static final long MARCHE = 900201L;

    @Autowired private AgiosOrchestrateurService orchestrateur;
    @Autowired private JdbcTemplate jdbc;

    @Test
    @DisplayName("Un agios repris payé n'est plus recalculé ; non payé, il est calculé au sein de l'agios sans période")
    void agiosReprisCalculeSansPeriode() {
        LocalDate debutAnnee = LocalDate.now().withDayOfYear(1);
        preparerDonnees(debutAnnee);
        orchestrateur.calculQuotidienAutomatique();
        int annee = debutAnnee.getYear();

        // Reprise : l'agios porte le mois de janvier, ses lignes journalières lui sont rattachées, la période disparaît.
        jdbc.update("INSERT INTO agios(id,banque_id,montant,status,libelle,observation,type_agios,periodicite,periode_numero,annee,montant_calcule,montant_facture) "
                + "VALUES (900201,?,1000,'PAYE','FACTORING','FACTORING','FACTORING','MENSUEL',1,?,1,1000)", BANQUE, annee);
        jdbc.update("UPDATE agios_journalier SET agios_id=900201, trimestre_id=NULL WHERE banque_id=? AND type_agios='FACTORING' "
                + "AND trimestre_id IN (SELECT id FROM agios_trimestriel WHERE banque_id=? AND type_agios='FACTORING' AND annee=? AND trimestre=1)",
                BANQUE, BANQUE, annee);
        jdbc.update("DELETE FROM agios_trimestriel WHERE banque_id=? AND type_agios='FACTORING' AND annee=? AND trimestre=1", BANQUE, annee);

        // Agios payé : son calcul interne est arrêté, calculé et lignes journalières restent figés.
        BigDecimal calculeAvant = jdbc.queryForObject("SELECT montant_calcule FROM agios WHERE id=900201", BigDecimal.class);
        Integer recalculsAvant = jdbc.queryForObject("SELECT sum(nb_recalculs) FROM agios_journalier WHERE agios_id=900201", Integer.class);
        orchestrateur.calculQuotidienAutomatique();
        assertThat(jdbc.queryForObject("SELECT montant_calcule FROM agios WHERE id=900201", BigDecimal.class)).isEqualByComparingTo(calculeAvant);
        assertThat(jdbc.queryForObject("SELECT sum(nb_recalculs) FROM agios_journalier WHERE agios_id=900201", Integer.class)).isEqualTo(recalculsAvant);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM agios_trimestriel WHERE banque_id=? AND type_agios='FACTORING' AND annee=? AND trimestre=1",
                Integer.class, BANQUE, annee)).as("aucune période recréée pour l'agios repris").isZero();

        // Agios non payé : il est calculé au sein de l'agios, calculé = somme de son détail journalier.
        jdbc.update("UPDATE agios SET status='PREVU' WHERE id=900201");
        orchestrateur.calculQuotidienAutomatique();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM agios_trimestriel WHERE banque_id=? AND type_agios='FACTORING' AND annee=? AND trimestre=1",
                Integer.class, BANQUE, annee)).as("aucune période recréée pour l'agios repris").isZero();
        Integer lignes = jdbc.queryForObject("SELECT count(*) FROM agios_journalier WHERE agios_id=900201 AND trimestre_id IS NULL", Integer.class);
        assertThat(lignes).as("détail journalier porté par l'agios").isGreaterThan(0);
        BigDecimal somme = jdbc.queryForObject("SELECT sum(agios_ttc) FROM agios_journalier WHERE agios_id=900201", BigDecimal.class);
        BigDecimal calcule = jdbc.queryForObject("SELECT montant_calcule FROM agios WHERE id=900201", BigDecimal.class);
        assertThat(calcule).as("calculé = somme du détail journalier").isEqualByComparingTo(somme);
        assertThat(jdbc.queryForObject("SELECT montant FROM agios WHERE id=900201", BigDecimal.class)).isEqualByComparingTo("1000");
    }

    private void preparerDonnees(LocalDate debutAnnee) {
        jdbc.execute((java.sql.Connection c) -> {
            try (Statement st = c.createStatement()) {
                st.execute("SET session_replication_role = replica");
                st.execute("INSERT INTO banque (id, date_creation, date_modification, numero_compte, agence, nom, address, devise, logo_data) "
                        + "VALUES (" + BANQUE + ", now(), now(), 'IT-REPRIS-" + BANQUE + "', 'AGENCE', 'BANQUE REPRISE', 'ADRESSE', 'MAD', decode('00', 'hex'))");
                st.execute("INSERT INTO marches (id, banque_id, actif, created_at, modified_at, montant, numero, maitre_douvrage, nom) "
                        + "VALUES (" + MARCHE + ", " + BANQUE + ", true, now(), now(), 10000000.00, 'M-REPRIS', 'MO', 'MARCHE REPRISE')");
                st.execute("INSERT INTO nature_ligne_fonctionnelle (id, date_creation, date_modification, code, portee, description, label) "
                        + "VALUES (900213, now(), now(), 'FACTORING', 'GENERALE_ET_SPECIFIQUE', 'essai', 'Factoring') ON CONFLICT DO NOTHING");
                st.execute("INSERT INTO ligne_fonctionnelle_specifique (actif, date_depart, date_fin, plafond, taux, date_creation, "
                        + "date_modification, marche_id, nature_ligne_id) SELECT true, '" + debutAnnee + "', '" + debutAnnee.plusYears(2)
                        + "', 100000000.00, 5.00, now(), now(), " + MARCHE + ", n.id FROM nature_ligne_fonctionnelle n WHERE n.code = 'FACTORING'");
                String dates = "'" + debutAnnee + "', '" + debutAnnee + "', '" + debutAnnee + "'";
                st.execute("INSERT INTO factoring (marche_id, type, status, montant, date_emission, date_operation, date_valeur, libelle, observation) "
                        + "VALUES (" + MARCHE + ", 'DEBLOCAGE', 'PAYE', 1000000.00, " + dates + ", 'Déblocage', 'essai')");
                st.execute("SET session_replication_role = DEFAULT");
                return null;
            }
        });
    }
}
