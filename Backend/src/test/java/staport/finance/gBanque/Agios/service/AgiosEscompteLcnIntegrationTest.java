package staport.finance.gBanque.Agios.service;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import jakarta.persistence.EntityManager;
import staport.finance.gBanque.AbstractIntegrationTest;
import staport.finance.gBanque.Agios.dtos.AgiosValidationRequest;
import staport.finance.gBanque.Agios.service.interfaces.IAgiosValidationService;
import staport.finance.gBanque.moyensDePaiements.lcn.validation.dto.LcnTransactionRequest;
import staport.finance.gBanque.moyensDePaiements.lcn.validation.services.interfaces.ILcnValidationService;
import staport.finance.gBanque.validation.services.ReverseTransactionService;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@Transactional
class AgiosEscompteLcnIntegrationTest extends AbstractIntegrationTest {
    @Autowired JdbcTemplate jdbc;
    @Autowired ILcnValidationService lcnValidation;
    @Autowired IAgiosValidationService agiosValidation;
    @Autowired ReverseTransactionService reverse;
    @Autowired EntityManager em;

    @Test
    void creationFacturationRecalculEtAnnulationsConserventLesDeuxTransactions() {
        creerSources(true);
        lcnValidation.processLcnTransaction(requeteLcn());
        em.flush();
        Long agiosId = jdbc.queryForObject("SELECT id FROM agios WHERE lcn_id=950001", Long.class);
        assertThat(jdbc.queryForObject("SELECT montant_calcule_ht FROM agios WHERE id=?", BigDecimal.class, agiosId)).isEqualByComparingTo("5086.03");
        assertThat(jdbc.queryForObject("SELECT montant_calcule FROM agios WHERE id=?", BigDecimal.class, agiosId)).as("calculé TTC dès la création (TVA 10 %)").isEqualByComparingTo("5594.63");
        assertThat(jdbc.queryForObject("SELECT taux_tva_calcul FROM agios WHERE id=?", BigDecimal.class, agiosId)).isEqualByComparingTo("10");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM transaction WHERE transaction_source='LCN_ESCOMPTE' AND referent=950001", Integer.class)).isEqualTo(1);
        var facture = agiosValidation.processAgiosToTransaction(new AgiosValidationRequest(agiosId, null,
                new BigDecimal("509.10"), null, LocalDate.of(2026, 2, 25), LocalDate.of(2026, 2, 25),
                "TEST", "TEST", 950001L, new BigDecimal("5600.13"), new BigDecimal("10")));
        em.flush();
        assertThat(jdbc.queryForObject("SELECT montant_calcule FROM agios WHERE id=?", BigDecimal.class, agiosId)).isEqualByComparingTo("5594.63");
        assertThat(jdbc.queryForObject("SELECT debit FROM transaction WHERE id=?", BigDecimal.class, facture.id())).isEqualByComparingTo("5600.13");
        jdbc.update("UPDATE ligne_fonctionnelle SET taux=9 WHERE id=950001");
        lcnValidation.syncLcnFromTransaction(950001L, LocalDate.of(2026, 2, 26), LocalDate.of(2026, 2, 25), "TEST", "TEST");
        em.flush();
        assertThat(jdbc.queryForObject("SELECT taux_annuel FROM agios WHERE id=?", BigDecimal.class, agiosId)).isEqualByComparingTo("5.20");
        assertThat(jdbc.queryForObject("SELECT montant_facture FROM agios WHERE id=?", BigDecimal.class, agiosId)).isEqualByComparingTo("5600.13");
        assertThat(jdbc.queryForObject("SELECT montant_calcule_ht FROM agios WHERE id=?", BigDecimal.class, agiosId)).isEqualByComparingTo("4993.56");
        reverse.annulerTransaction(facture.id());
        em.flush();
        assertThat(jdbc.queryForObject("SELECT montant_facture FROM agios WHERE id=?", BigDecimal.class, agiosId)).isNull();
        assertThat(jdbc.queryForObject("SELECT montant_calcule FROM agios WHERE id=?", BigDecimal.class, agiosId)).as("calculé TTC conservé après annulation").isEqualByComparingTo("5492.92");
        Long transactionLcn = jdbc.queryForObject("SELECT id FROM transaction WHERE transaction_source='LCN_ESCOMPTE' AND referent=950001", Long.class);
        reverse.annulerTransaction(transactionLcn);
        em.flush();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM agios WHERE lcn_id=950001", Integer.class)).isZero();
    }

    @Test
    void annulationLcnBloqueeSiAgiosRapproche() {
        creerSources(true);
        lcnValidation.processLcnTransaction(requeteLcn());
        em.flush();
        Long agiosId = jdbc.queryForObject("SELECT id FROM agios WHERE lcn_id=950001", Long.class);
        agiosValidation.processAgiosToTransaction(new AgiosValidationRequest(agiosId, 10d, null, null,
                LocalDate.of(2026, 2, 25), LocalDate.of(2026, 2, 25), "TEST", "TEST", 950001L,
                new BigDecimal("5600.13"), null));
        em.flush();
        Long transactionLcn = jdbc.queryForObject("SELECT id FROM transaction WHERE transaction_source='LCN_ESCOMPTE' AND referent=950001", Long.class);
        assertThatThrownBy(() -> reverse.annulerTransaction(transactionLcn)).hasMessageContaining("Annulez d'abord la transaction de l'agios");
    }

    @Test
    void modificationTvaTransactionMetAJourLeCalculTheorique() {
        creerSources(true);
        lcnValidation.processLcnTransaction(requeteLcn());
        em.flush();
        Long agiosId = jdbc.queryForObject("SELECT id FROM agios WHERE lcn_id=950001", Long.class);
        agiosValidation.processAgiosToTransaction(new AgiosValidationRequest(agiosId, 10d, null, null,
                LocalDate.of(2026, 2, 25), LocalDate.of(2026, 2, 25), "TEST", "TEST", 950001L,
                new BigDecimal("5600.13"), null));
        em.flush();
        // TVA saisie en montant, modifiée, sans taux théorique : refusée avec un message clair.
        assertThatThrownBy(() -> agiosValidation.syncTvaTheoriqueFromTransaction(agiosId, null, null, true))
                .hasMessageContaining("indiquez aussi le taux de TVA");
        // TVA en montant inchangée : le calcul théorique reste tel quel.
        agiosValidation.syncTvaTheoriqueFromTransaction(agiosId, null, null, false);
        assertThat(jdbc.queryForObject("SELECT montant_calcule FROM agios WHERE id=?", BigDecimal.class, agiosId)).isEqualByComparingTo("5594.63");
        // TVA en montant modifiée avec taux théorique : recalcul.
        agiosValidation.syncTvaTheoriqueFromTransaction(agiosId, null, new BigDecimal("20"), true);
        em.flush();
        assertThat(jdbc.queryForObject("SELECT montant_calcule FROM agios WHERE id=?", BigDecimal.class, agiosId)).isEqualByComparingTo("6103.24");
        assertThat(jdbc.queryForObject("SELECT taux_tva_calcul FROM agios WHERE id=?", BigDecimal.class, agiosId)).isEqualByComparingTo("20");
        // Taux choisi directement : recalcul.
        agiosValidation.syncTvaTheoriqueFromTransaction(agiosId, 14d, null, true);
        em.flush();
        assertThat(jdbc.queryForObject("SELECT montant_calcule FROM agios WHERE id=?", BigDecimal.class, agiosId)).isEqualByComparingTo("5798.07");
    }

    @Test
    void ligneAbsenteBloqueLaValidation() {
        creerSources(false);
        assertThatThrownBy(() -> lcnValidation.processLcnTransaction(requeteLcn())).hasMessageContaining("ne possède pas de ligne d'escompte");
    }

    @Test
    void dateValeurApresEcheanceBloqueLaValidation() {
        creerSources(true);
        var requete = requeteLcn();
        requete.setDateValeur(LocalDate.of(2026, 4, 21));
        assertThatThrownBy(() -> lcnValidation.processLcnTransaction(requete))
                .hasMessageContaining("date de valeur de la LCN ne peut pas dépasser sa date d'échéance");
    }

    private LcnTransactionRequest requeteLcn() {
        var r = new LcnTransactionRequest();
        r.setId(950001L); r.setRapprochementId(950001L); r.setDateEmission(LocalDate.of(2026, 2, 25));
        r.setDateValeur(LocalDate.of(2026, 2, 25)); r.setDateOperation(LocalDate.of(2026, 2, 25));
        r.setTauxTva(0d); r.setLibelle("TEST"); r.setObservation("TEST");
        return r;
    }

    private void creerSources(boolean avecLigne) {
        jdbc.execute("INSERT INTO banque(id,date_creation,date_modification,numero_compte,agence,nom,address,devise,logo_data) VALUES (950001,now(),now(),'ESCOMPTE-TEST','AGENCE','TEST','ADRESSE','MAD',decode('00','hex'))");
        jdbc.execute("INSERT INTO nature_ligne_fonctionnelle(id,date_creation,date_modification,code,portee,description,label) VALUES (950001,now(),now(),'TEST_ESCOMPTE','GENERALE','TEST','TEST')");
        jdbc.execute("INSERT INTO ligne_fonctionnelle(id,banque_id,nature_ligne_id,actif,date_depart,date_fin,taux,date_creation,date_modification) VALUES (950001,950001,950001,true,'2025-01-01','2027-01-01',5.2,now(),now())");
        jdbc.execute("INSERT INTO rapprochement(id,banque_id,solde_debut,statut,date_rapprochement,created_at,updated_at) VALUES (950001,950001,0,'EN_COURS','2026-02-01',now(),now())");
        jdbc.execute("INSERT INTO lcns(id,banque_id,numero,montant,date_emission,date_echeance,beneficiaire,libelle,observation,statut,type,nature_lcn,ligne_fonctionnelle_id) VALUES (950001,950001,'27520',640200,'2026-02-25','2026-04-20','TEST','TEST','TEST','ENCOURS','ENCAISSEMENT','ESCOMPTE'," + (avecLigne ? "950001" : "NULL") + ")");
    }
}
