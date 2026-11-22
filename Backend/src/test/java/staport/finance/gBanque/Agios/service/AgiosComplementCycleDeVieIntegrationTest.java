package staport.finance.gBanque.Agios.service;

import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import staport.finance.gBanque.AbstractIntegrationTest;
import staport.finance.gBanque.Agios.dtos.AgiosComplementRequestDto;
import staport.finance.gBanque.Agios.dtos.AgiosRequestDto;
import staport.finance.gBanque.Agios.dtos.AgiosResponseDto;
import staport.finance.gBanque.Agios.dtos.AgiosSearchDto;
import staport.finance.gBanque.Agios.dtos.AgiosValidationRequest;
import staport.finance.gBanque.Agios.exceptions.AgiosBusinessException;
import staport.finance.gBanque.Agios.service.interfaces.IAgiosValidationService;
import staport.finance.gBanque.prefinancement.enums.Status;
import staport.finance.gBanque.validation.services.ReverseTransactionService;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * GBAN-25 — cycle de vie complet d'un complément d'agios, de la saisie à l'annulation, vu du module Agios, des
 * transactions, du rapprochement et du récapitulatif prévisionnel.
 */
@Transactional
class AgiosComplementCycleDeVieIntegrationTest extends AbstractIntegrationTest {

    private static final long BANQUE = 960001L;
    private static final long RAPPROCHEMENT = 960001L;
    private static final long PRINCIPAL = 960001L;
    private static final LocalDate JOUR = LocalDate.of(2026, 11, 20);

    @Autowired JdbcTemplate jdbc;
    @Autowired EntityManager em;
    @Autowired AgiosService agiosService;
    @Autowired IAgiosValidationService validation;
    @Autowired ReverseTransactionService reverse;

    private static AgiosComplementRequestDto saisie(String montant) {
        return new AgiosComplementRequestDto("Complément", "Revérification", new BigDecimal(montant), JOUR);
    }

    private AgiosValidationRequest rapprochement(long agiosId, String facture) {
        return new AgiosValidationRequest(agiosId, 0d, null, null, JOUR, JOUR, "TEST", "TEST", RAPPROCHEMENT,
                facture == null ? null : new BigDecimal(facture), null);
    }

    @Test
    @DisplayName("Rapprochement du complément : sa propre transaction (débit = son facturé) au rapprochement choisi, lien conservé avec le principal")
    void rapprochementDuComplement() {
        long complementId = principalPayeAvecComplement("250.00");

        var transaction = validation.processAgiosToTransaction(rapprochement(complementId, null));
        em.flush();

        assertThat(transaction.debit()).isEqualByComparingTo("250.00");
        assertThat(jdbc.queryForObject("SELECT status FROM agios WHERE id=?", String.class, complementId)).isEqualTo("PAYE");
        assertThat(jdbc.queryForObject("SELECT agios_principal_id FROM agios WHERE id=?", Long.class, complementId)).isEqualTo(PRINCIPAL);
        assertThat(jdbc.queryForObject("SELECT referent FROM transaction WHERE id=?", Long.class, transaction.id())).isEqualTo(complementId);
        assertThat(jdbc.queryForObject("SELECT transaction_source FROM transaction WHERE id=?", String.class, transaction.id())).isEqualTo("AGIOS");
        assertThat(jdbc.queryForObject("SELECT rapprochement_id FROM transaction WHERE id=?", Long.class, transaction.id())).isEqualTo(RAPPROCHEMENT);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM transaction WHERE transaction_source='AGIOS' AND referent=?", Integer.class, PRINCIPAL))
                .as("la transaction du principal n'est ni dupliquée ni modifiée").isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT debit FROM transaction WHERE transaction_source='AGIOS' AND referent=?", BigDecimal.class, PRINCIPAL))
                .isEqualByComparingTo("1000.00");
    }

    @Test
    @DisplayName("Le montant saisi au rapprochement remplace le facturé du complément et l'écart du principal suit")
    void facturePrecisAuRapprochement() {
        long complementId = principalPayeAvecComplement("250.00");

        validation.processAgiosToTransaction(rapprochement(complementId, "300.00"));
        em.flush();

        assertThat(jdbc.queryForObject("SELECT montant_facture FROM agios WHERE id=?", BigDecimal.class, complementId)).isEqualByComparingTo("300.00");
        assertThat(agiosService.getById(PRINCIPAL).ecart()).as("1 000 + 300 − 900").isEqualByComparingTo("400.00");
    }

    @Test
    @DisplayName("Annuler la transaction du complément le remet « à payer », facturé conservé, transaction supprimée ; le principal reste payé")
    void annulationDuComplement() {
        long complementId = principalPayeAvecComplement("250.00");
        var transaction = validation.processAgiosToTransaction(rapprochement(complementId, null));
        em.flush();

        reverse.annulerTransaction(transaction.id());
        em.flush();

        assertThat(jdbc.queryForObject("SELECT status FROM agios WHERE id=?", String.class, complementId)).isEqualTo("PREVU");
        assertThat(jdbc.queryForObject("SELECT montant_facture FROM agios WHERE id=?", BigDecimal.class, complementId))
                .as("un complément n'a pas de calculé : son facturé reste saisi").isEqualByComparingTo("250.00");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM transaction WHERE id=?", Integer.class, transaction.id())).isZero();
        assertThat(jdbc.queryForObject("SELECT status FROM agios WHERE id=?", String.class, PRINCIPAL)).isEqualTo("PAYE");
    }

    @Test
    @DisplayName("Le principal qui a un complément ne peut pas être annulé ni repassé « à payer » ; il le peut quand le complément a disparu")
    void principalVerrouilleTantQueComplements() {
        long complementId = principalPayeAvecComplement("250.00");
        Long transactionPrincipal = jdbc.queryForObject("SELECT id FROM transaction WHERE transaction_source='AGIOS' AND referent=?", Long.class, PRINCIPAL);

        assertThatThrownBy(() -> reverse.annulerTransaction(transactionPrincipal)).hasMessageContaining("compléments");
        assertThatThrownBy(() -> agiosService.toggleStatus(PRINCIPAL)).isInstanceOf(AgiosBusinessException.class).hasMessageContaining("compléments");
        assertThat(jdbc.queryForObject("SELECT status FROM agios WHERE id=?", String.class, PRINCIPAL)).isEqualTo("PAYE");
        assertThat(jdbc.queryForObject("SELECT montant_facture FROM agios WHERE id=?", BigDecimal.class, PRINCIPAL)).isEqualByComparingTo("1000.00");

        agiosService.deleteAgios(complementId);
        em.flush();
        reverse.annulerTransaction(transactionPrincipal);
        em.flush();
        assertThat(jdbc.queryForObject("SELECT status FROM agios WHERE id=?", String.class, PRINCIPAL)).isEqualTo("PREVU");
    }

    @Test
    @DisplayName("Un complément déjà rapproché ne se supprime pas ; il faut d'abord annuler sa transaction")
    void complementRapprocheNonSupprimable() {
        long complementId = principalPayeAvecComplement("250.00");
        validation.processAgiosToTransaction(rapprochement(complementId, null));
        em.flush();

        assertThatThrownBy(() -> agiosService.deleteAgios(complementId)).isInstanceOf(AgiosBusinessException.class).hasMessageContaining("déjà réglé");
    }

    @Test
    @DisplayName("Modification : banque, type, période et calculé sont figés pour un complément et pour un principal qui en porte ; le libellé et le facturé restent éditables")
    void modificationEncadree() {
        long complementId = principalPayeAvecComplement("250.00");
        jdbc.update("INSERT INTO banque(id,date_creation,date_modification,numero_compte,agence,nom,address,devise,logo_data) VALUES (960002,now(),now(),'COMPL-AUTRE','AGENCE','AUTRE','ADRESSE','MAD',decode('00','hex'))");

        assertThatThrownBy(() -> agiosService.updateAgios(complementId, requete(960002L, "250.00", "Autre")))
                .isInstanceOf(AgiosBusinessException.class).hasMessageContaining("complément suit son agios principal");
        jdbc.update("UPDATE agios SET status = 'PREVU' WHERE id = ?", PRINCIPAL);
        em.clear();
        assertThatThrownBy(() -> agiosService.updateAgios(PRINCIPAL, requete(960002L, "1000.00", "Autre")))
                .isInstanceOf(AgiosBusinessException.class).hasMessageContaining("a des compléments");

        AgiosResponseDto modifie = agiosService.updateAgios(complementId, requete(BANQUE, "275.00", "Libellé corrigé"));
        assertThat(modifie.montantFacture()).isEqualByComparingTo("275.00");
        assertThat(modifie.libelle()).isEqualTo("Libellé corrigé");
        assertThat(modifie.agiosPrincipalId()).isEqualTo(PRINCIPAL);
        assertThat(modifie.typeAgios()).isNotNull();
    }

    @Test
    @DisplayName("Un agios payé ne se modifie pas : il faut d'abord annuler son rapprochement")
    void agiosPayeNonModifiable() {
        long complementId = principalPayeAvecComplement("250.00");
        validation.processAgiosToTransaction(rapprochement(complementId, null));
        em.flush();

        assertThatThrownBy(() -> agiosService.updateAgios(PRINCIPAL, requete(BANQUE, "1200.00", "Autre")))
                .isInstanceOf(AgiosBusinessException.class).hasMessageContaining("déjà payé");
        assertThatThrownBy(() -> agiosService.updateAgios(complementId, requete(BANQUE, "300.00", "Autre")))
                .isInstanceOf(AgiosBusinessException.class).hasMessageContaining("déjà payé");
        assertThat(jdbc.queryForObject("SELECT montant_facture FROM agios WHERE id=?", BigDecimal.class, PRINCIPAL)).isEqualByComparingTo("1000.00");
    }

    @Test
    @DisplayName("Liste : seuls les principaux sont paginés ; un filtre qui ne trouve qu'un complément fait remonter son principal ; les compléments se lisent à part")
    void listeRegroupee() {
        long complementId = principalPayeAvecComplement("250.00");

        List<AgiosResponseDto> tous = agiosService.searchAgios(critere(null, null), page()).getContent();
        assertThat(tous).extracting(AgiosResponseDto::id).contains(PRINCIPAL).doesNotContain(complementId);
        assertThat(tous.stream().filter(a -> a.id() == PRINCIPAL).findFirst().orElseThrow().montantComplements()).isEqualByComparingTo("250.00");

        List<AgiosResponseDto> aPayer = agiosService.searchAgios(critere(Status.PREVU, null), page()).getContent();
        assertThat(aPayer).extracting(AgiosResponseDto::id).as("le principal payé remonte car son complément est à payer").contains(PRINCIPAL);

        List<AgiosResponseDto> parLibelle = agiosService.searchAgios(critere(null, "complement-unique"), page()).getContent();
        assertThat(parLibelle).extracting(AgiosResponseDto::id).containsExactly(PRINCIPAL);

        assertThat(agiosService.searchAgios(critere(null, "introuvable-xyz"), page()).getContent()).isEmpty();

        List<AgiosResponseDto> complements = agiosService.getComplements(PRINCIPAL);
        assertThat(complements).extracting(AgiosResponseDto::id).containsExactly(complementId);
        assertThat(agiosService.getComplements(complementId)).isEmpty();
    }

    @Test
    @DisplayName("Récapitulatif prévisionnel : un complément à payer y figure pour son facturé, il en sort une fois rapproché")
    void recapitulatifPrevisionnel() {
        long complementId = principalPayeAvecComplement("250.00");

        assertThat(montantDansLeRecap(complementId)).isEqualByComparingTo("250.00");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM v_recapitulatif_encours WHERE source_type='AGIOS' AND entity_id=?", Integer.class, PRINCIPAL))
                .as("le principal payé n'est plus prévu").isZero();

        validation.processAgiosToTransaction(rapprochement(complementId, null));
        em.flush();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM v_recapitulatif_encours WHERE source_type='AGIOS' AND entity_id=?", Integer.class, complementId))
                .isZero();
    }

    @Test
    @DisplayName("Plusieurs compléments sur un même principal : l'écart les additionne, chacun a sa propre transaction")
    void plusieursComplements() {
        long premier = principalPayeAvecComplement("250.00");
        AgiosResponseDto second = agiosService.creerComplement(PRINCIPAL, saisie("40.00"));

        assertThat(agiosService.getById(PRINCIPAL).montantComplements()).isEqualByComparingTo("290.00");
        assertThat(agiosService.getById(PRINCIPAL).ecart()).as("1 000 + 290 − 900").isEqualByComparingTo("390.00");
        assertThat(agiosService.getComplements(PRINCIPAL)).hasSize(2);

        var t1 = validation.processAgiosToTransaction(rapprochement(premier, null));
        var t2 = validation.processAgiosToTransaction(rapprochement(second.id(), null));
        em.flush();
        assertThat(t1.id()).isNotEqualTo(t2.id());
        assertThat(t1.debit().add(t2.debit())).isEqualByComparingTo("290.00");
    }

    private BigDecimal montantDansLeRecap(long entityId) {
        return jdbc.queryForObject("SELECT montant FROM v_recapitulatif_encours WHERE source_type='AGIOS' AND entity_id=?", BigDecimal.class, entityId);
    }

    private static AgiosRequestDto requete(long banqueId, String facture, String libelle) {
        return new AgiosRequestDto(libelle, "Observation", new BigDecimal(facture), banqueId, JOUR, null, null, null, null, null);
    }

    private static AgiosSearchDto critere(Status statut, String libelle) {
        return new AgiosSearchDto(BANQUE, libelle, null, statut, null, null, null, null, null, null);
    }

    private static PageRequest page() {
        return PageRequest.of(0, 20, Sort.by(Sort.Direction.DESC, "dateEmission"));
    }

    /** Principal « facilité de caisse » rapproché (1 000 DH facturés pour 900 calculés), puis un complément à payer. */
    private long principalPayeAvecComplement(String montantComplement) {
        jdbc.execute("INSERT INTO banque(id,date_creation,date_modification,numero_compte,agence,nom,address,devise,logo_data) VALUES (" + BANQUE
                + ",now(),now(),'COMPL-CYCLE','AGENCE','CYCLE','ADRESSE','MAD',decode('00','hex'))");
        jdbc.execute("INSERT INTO rapprochement(id,banque_id,solde_debut,statut,date_rapprochement,created_at,updated_at) VALUES (" + RAPPROCHEMENT + ","
                + BANQUE + ",0,'EN_COURS','2026-11-01',now(),now())");
        jdbc.execute("INSERT INTO agios (id, banque_id, status, libelle, observation, date_emission, type_agios, periodicite, periode_numero, annee, "
                + "montant_calcule) VALUES (" + PRINCIPAL + ", " + BANQUE + ", 'PREVU', 'Agios principal', 'Agios principal', '2026-09-30', "
                + "'FACILITE_CAISSE', 'TRIMESTRIEL', 3, 2026, 900.00)");
        validation.processAgiosToTransaction(rapprochement(PRINCIPAL, "1000.00"));
        em.flush();
        AgiosResponseDto complement = agiosService.creerComplement(PRINCIPAL,
                new AgiosComplementRequestDto("complement-unique", "Revérification", new BigDecimal(montantComplement), JOUR));
        em.flush();
        return complement.id();
    }
}
