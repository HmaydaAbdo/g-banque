package staport.finance.gBanque.Agios.service;

import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import staport.finance.gBanque.AbstractIntegrationTest;
import staport.finance.gBanque.Agios.dtos.AgiosValidationRequest;
import staport.finance.gBanque.Agios.service.calculateurs.PrefinancementTauxResolver;
import staport.finance.gBanque.Agios.service.interfaces.IAgiosValidationService;
import staport.finance.gBanque.prefinancement.validation.dto.PrefinancementTransactionRequest;
import staport.finance.gBanque.prefinancement.validation.services.interfaces.IPrefinancementValidationService;
import staport.finance.gBanque.validation.services.ReverseTransactionService;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Agios de préfinancement facturés par remboursement : création, facturation, recalcul et annulation. */
@Transactional
class PrefinancementAgiosParRemboursementIntegrationTest extends AbstractIntegrationTest {

    private static final long ID = 940001L;
    private static final LocalDate DEBLOCAGE = LocalDate.of(2026, 1, 29);
    private static final LocalDate REMBOURSEMENT = LocalDate.of(2026, 2, 18);

    @Autowired JdbcTemplate jdbc;
    @Autowired IPrefinancementValidationService prefinancementValidation;
    @Autowired IAgiosValidationService agiosValidation;
    @Autowired ReverseTransactionService reverse;
    @Autowired EntityManager em;
    @Autowired PrefinancementTauxResolver tauxResolver;

    /** La nature « Préfinancement » est mémorisée par le résolveur : on l'oublie pour que chaque test utilise la sienne. */
    @BeforeEach
    @AfterEach
    void oublierLaNatureMemorisee() {
        tauxResolver.oublier();
    }

    @Test
    void creationFacturationRecalculEtAnnulationsDeLAgiosDuRemboursement() {
        creerSources("PAR_REMBOURSEMENT", true);
        prefinancementValidation.processPrefinancementTransaction(requete(REMBOURSEMENT));
        em.flush();

        Long agiosId = jdbc.queryForObject("SELECT id FROM agios WHERE prefinancement_id=" + (ID + 1), Long.class);
        assertThat(jdbc.queryForObject("SELECT montant_calcule_ht FROM agios WHERE id=?", BigDecimal.class, agiosId)).isEqualByComparingTo("12160.39");
        assertThat(jdbc.queryForObject("SELECT montant_calcule FROM agios WHERE id=?", BigDecimal.class, agiosId)).as("calculé TTC dès la création (TVA 10 %)").isEqualByComparingTo("13376.43");
        assertThat(jdbc.queryForObject("SELECT type_agios || ':' || periodicite || ':' || taux_annuel || ':' || status FROM agios WHERE id=?", String.class, agiosId))
                .isEqualTo("PREFINANCEMENT:PAR_REMBOURSEMENT:5.5000:PREVU");
        assertThat(jdbc.queryForObject("SELECT libelle FROM agios WHERE id=?", String.class, agiosId))
                .isEqualTo("Agios préfinancement TEST – remboursement du 18/02/2026 – MARCHE TEST");

        var facture = agiosValidation.processAgiosToTransaction(new AgiosValidationRequest(agiosId, 10d, null, null,
                REMBOURSEMENT, REMBOURSEMENT, "TEST", "TEST", ID, new BigDecimal("13376.45"), null));
        em.flush();
        assertThat(jdbc.queryForObject("SELECT montant_calcule FROM agios WHERE id=?", BigDecimal.class, agiosId)).isEqualByComparingTo("13376.43");

        // La date du remboursement change (21 jours au lieu de 20) : le calcul théorique suit, le facturé reste.
        prefinancementValidation.syncPrefinancementFromTransaction(ID + 1, REMBOURSEMENT.plusDays(1), REMBOURSEMENT, "TEST", "TEST");
        em.flush();
        assertThat(jdbc.queryForObject("SELECT montant_facture FROM agios WHERE id=?", BigDecimal.class, agiosId)).isEqualByComparingTo("13376.45");
        assertThat(jdbc.queryForObject("SELECT montant_calcule_ht FROM agios WHERE id=?", BigDecimal.class, agiosId)).isEqualByComparingTo("12768.41");
        assertThat(jdbc.queryForObject("SELECT montant_calcule FROM agios WHERE id=?", BigDecimal.class, agiosId)).isEqualByComparingTo("14045.25");

        reverse.annulerTransaction(facture.id());
        em.flush();
        assertThat(jdbc.queryForObject("SELECT montant_facture FROM agios WHERE id=?", BigDecimal.class, agiosId)).isNull();
        assertThat(jdbc.queryForObject("SELECT montant_calcule FROM agios WHERE id=?", BigDecimal.class, agiosId)).as("calculé TTC conservé après annulation").isEqualByComparingTo("14045.25");

        Long transactionRemboursement = jdbc.queryForObject("SELECT id FROM transaction WHERE transaction_source='PREFINANCEMENT' AND referent=" + (ID + 1), Long.class);
        reverse.annulerTransaction(transactionRemboursement);
        em.flush();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM agios WHERE prefinancement_id=" + (ID + 1), Integer.class)).isZero();
    }

    @Test
    void annulationDuRemboursementBlogueeSiAgiosRapproche() {
        creerSources("PAR_REMBOURSEMENT", true);
        prefinancementValidation.processPrefinancementTransaction(requete(REMBOURSEMENT));
        em.flush();
        Long agiosId = jdbc.queryForObject("SELECT id FROM agios WHERE prefinancement_id=" + (ID + 1), Long.class);
        agiosValidation.processAgiosToTransaction(new AgiosValidationRequest(agiosId, 10d, null, null,
                REMBOURSEMENT, REMBOURSEMENT, "TEST", "TEST", ID, new BigDecimal("13376.45"), null));
        em.flush();
        Long transactionRemboursement = jdbc.queryForObject("SELECT id FROM transaction WHERE transaction_source='PREFINANCEMENT' AND referent=" + (ID + 1), Long.class);
        assertThatThrownBy(() -> reverse.annulerTransaction(transactionRemboursement))
                .hasMessageContaining("Annulez d'abord la transaction de l'agios");
    }

    @Test
    void banqueTrimestrielleNeCreeAucunAgiosParRemboursement() {
        creerSources("TRIMESTRIEL", true);
        prefinancementValidation.processPrefinancementTransaction(requete(REMBOURSEMENT));
        em.flush();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM agios WHERE banque_id=" + ID, Integer.class)).isZero();
    }

    @Test
    void sansLignePrefinancementLaValidationEstRefusee() {
        creerSources("PAR_REMBOURSEMENT", false);
        assertThatThrownBy(() -> prefinancementValidation.processPrefinancementTransaction(requete(REMBOURSEMENT)))
                .hasMessageContaining("Aucune ligne de préfinancement active");
    }

    @Test
    void sansOperationAnterieureLaValidationEstRefusee() {
        creerSources("PAR_REMBOURSEMENT", true);
        assertThatThrownBy(() -> prefinancementValidation.processPrefinancementTransaction(requete(DEBLOCAGE)))
                .hasMessageContaining("Aucune opération payée n'est antérieure");
    }

    private PrefinancementTransactionRequest requete(LocalDate date) {
        var r = new PrefinancementTransactionRequest();
        r.setPrefinancementId(ID + 1);
        r.setBanqueId(ID);
        r.setRapprochementId(ID);
        r.setDateEmission(date);
        r.setDateValeur(date);
        r.setDateOperation(date);
        r.setTauxTva(0d);
        r.setLibelle("TEST");
        r.setObservation("TEST");
        return r;
    }

    private void creerSources(String mode, boolean avecLigne) {
        jdbc.execute("INSERT INTO banque(id,date_creation,date_modification,numero_compte,agence,nom,address,devise,logo_data,mode_agios_prefinancement) VALUES ("
                + ID + ",now(),now(),'PREFI-TEST','AGENCE','TEST','ADRESSE','MAD',decode('00','hex'),'" + mode + "')");
        jdbc.execute("INSERT INTO marches (id, banque_id, actif, created_at, modified_at, montant, numero, maitre_douvrage, nom) VALUES ("
                + ID + "," + ID + ",true,now(),now(),10000000.00,'M-PREFI-TEST','MO','MARCHE TEST')");
        jdbc.execute("INSERT INTO nature_ligne_fonctionnelle(id,date_creation,date_modification,code,portee,description,label) VALUES ("
                + ID + ",now(),now(),'PREFINANCEMENT','GENERALE','TEST','Préfinancement') ON CONFLICT (code) DO NOTHING");
        Long nature = jdbc.queryForObject("SELECT id FROM nature_ligne_fonctionnelle WHERE code='PREFINANCEMENT'", Long.class);
        if (avecLigne) {
            jdbc.execute("INSERT INTO ligne_fonctionnelle_specifique(id,marche_id,nature_ligne_id,actif,date_depart,date_fin,plafond,taux,date_creation,date_modification) VALUES ("
                    + ID + "," + ID + "," + nature + ",true,'2025-01-01','2027-01-01',100000000,5.5,now(),now())");
        }
        jdbc.execute("INSERT INTO rapprochement(id,banque_id,solde_debut,statut,date_rapprochement,created_at,updated_at) VALUES ("
                + ID + "," + ID + ",0,'EN_COURS','2026-02-01',now(),now())");
        jdbc.execute("INSERT INTO prefinancement(id,marche_id,type,status,montant,date_emission,date_operation,date_valeur,libelle,observation) VALUES ("
                + ID + "," + ID + ",'DEBLOCAGE','PAYE',3979764.16,'2026-01-29','2026-01-29','2026-01-29','L','O')");
        jdbc.execute("INSERT INTO prefinancement(id,marche_id,type,status,montant,date_emission,libelle,observation) VALUES ("
                + (ID + 1) + "," + ID + ",'REMBOURSEMENT','PREVU',3979764.15,'2026-02-18','L','O')");
    }
}
