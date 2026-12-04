package staport.finance.gBanque.Agios.service;

import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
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
import staport.finance.gBanque.Agios.enums.TypeAgios;
import staport.finance.gBanque.Agios.exceptions.AgiosBusinessException;
import staport.finance.gBanque.Agios.service.interfaces.IAgiosValidationService;
import staport.finance.gBanque.validation.services.ReverseTransactionService;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * GBAN-93 — fusion d'agios de marché : des agios à payer de la même banque, du même type et de la même période sont
 * regroupés sous une fusion, payée par une seule transaction ; la défusion les libère tant que la fusion n'est pas payée.
 */
@Transactional
class AgiosFusionIntegrationTest extends AbstractIntegrationTest {

    private static final long BANQUE = 974201L;
    private static final long RAPPROCHEMENT = 974201L;
    private static final long A = 974201L;       // DC T4 2026, marché M-1, à payer, calculé 100
    private static final long B = 974202L;       // DC T4 2026, marché M-2, à payer, calculé 50
    private static final long C = 974203L;       // DC T4 2026, marché M-3, payé
    private static final long D = 974204L;       // DC T3 2026, marché M-1, à payer
    private static final LocalDate JOUR = LocalDate.of(2026, 12, 2);

    @Autowired JdbcTemplate jdbc;
    @Autowired EntityManager em;
    @Autowired AgiosService agiosService;
    @Autowired AgiosFusionService fusionService;
    @Autowired IAgiosValidationService validation;
    @Autowired ReverseTransactionService reverse;

    @BeforeEach
    void donnees() {
        jdbc.execute("INSERT INTO banque(id,date_creation,date_modification,numero_compte,agence,nom,address,devise,logo_data) VALUES (" + BANQUE
                + ",now(),now(),'FUSION','AGENCE','FUSION','ADRESSE','MAD',decode('00','hex'))");
        jdbc.execute("INSERT INTO rapprochement(id,banque_id,solde_debut,statut,date_rapprochement,created_at,updated_at) VALUES (" + RAPPROCHEMENT + ","
                + BANQUE + ",0,'EN_COURS','2026-12-01',now(),now())");
        for (int i = 1; i <= 3; i++) {
            jdbc.execute("INSERT INTO marches (id, banque_id, actif, created_at, modified_at, montant, numero, maitre_douvrage, nom) VALUES ("
                    + (BANQUE + i - 1) + ", " + BANQUE + ", true, now(), now(), 1000, 'M-" + i + "', 'MO', 'MARCHE " + i + "')");
        }
        agios(A, 4, BANQUE, "100.00", "PREVU");
        agios(B, 4, BANQUE + 1, "50.00", "PREVU");
        agios(C, 4, BANQUE + 2, "70.00", "PAYE");
        agios(D, 3, BANQUE, "10.00", "PREVU");
        journalier(A, BANQUE, "2026-10-01", "60.00");
        journalier(A, BANQUE, "2026-10-02", "40.00");
        journalier(B, BANQUE + 1, "2026-10-01", "50.00");
    }

    @Test
    @DisplayName("Fusion : un groupe sans marché, calculé = somme ; membres masqués de la liste et du récapitulatif, détail = celui des membres")
    void fusionEtListe() {
        AgiosResponseDto groupe = agiosService.fusionner(List.of(B, A));
        em.flush();

        assertThat(groupe.groupe()).isTrue();
        assertThat(groupe.marcheId()).isNull();
        assertThat(groupe.montantCalcule()).isEqualByComparingTo("150.00");
        assertThat(groupe.libelle()).isEqualTo("AGIOS / DROITS CONSTATÉS T4 2026 – FUSION M-1, M-2");
        assertThat(groupe.observation()).isEqualTo("Droits Constatés – Marchés M-1, M-2 – T4 2026");
        assertThat(groupe.typeAgios()).isEqualTo(TypeAgios.DROIT_CONSTATE);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM agios WHERE agios_groupe_id = ?", Integer.class, groupe.id())).isEqualTo(2);

        List<Long> liste = agiosService.searchAgios(critere(null), page()).getContent().stream().map(AgiosResponseDto::id).toList();
        assertThat(liste).contains(groupe.id(), C, D).doesNotContain(A, B);
        assertThat(agiosService.searchAgios(critere("M-2"), page()).getContent()).extracting(AgiosResponseDto::id)
                .as("un critère qui ne trouve qu'un membre fait remonter la fusion").containsExactly(groupe.id());
        assertThat(agiosService.getMembres(groupe.id())).extracting(AgiosResponseDto::id).containsExactly(A, B);
        assertThat(agiosService.getMembres(A)).extracting(AgiosResponseDto::agiosGroupeId).isEmpty();
        assertThat(agiosService.getDetailJournalier(groupe.id())).hasSize(3);

        assertThat(jdbc.queryForObject("SELECT montant FROM v_recapitulatif_encours WHERE source_type='AGIOS' AND entity_id=?",
                BigDecimal.class, groupe.id())).isEqualByComparingTo("150.00");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM v_recapitulatif_encours WHERE source_type='AGIOS' AND entity_id IN (?, ?)",
                Integer.class, A, B)).as("pas de double compte").isZero();
    }

    @Test
    @DisplayName("Refus : moins de deux agios, période différente, agios payé, sans marché ou déjà fusionné ; un membre ne se modifie ni ne se supprime")
    void refus() {
        assertThatThrownBy(() -> agiosService.fusionner(List.of(A))).isInstanceOf(AgiosBusinessException.class).hasMessageContaining("au moins deux");
        assertThatThrownBy(() -> agiosService.fusionner(List.of(A, D))).hasMessageContaining("même période");
        assertThatThrownBy(() -> agiosService.fusionner(List.of(A, C))).hasMessageContaining("déjà payé");
        AgiosResponseDto groupe = agiosService.fusionner(List.of(A, B));
        em.flush();
        assertThatThrownBy(() -> agiosService.fusionner(List.of(A, B))).hasMessageContaining("déjà fusionné");
        assertThatThrownBy(() -> agiosService.fusionner(List.of(groupe.id(), D))).hasMessageContaining("n'est pas un agios de marché");
        assertThatThrownBy(() -> agiosService.updateAgios(A, new AgiosRequestDto("L", "O", null, BANQUE, JOUR,
                TypeAgios.DROIT_CONSTATE, "TRIMESTRIEL", 4, 2026, new BigDecimal("100.00")))).hasMessageContaining("défusionnez-le");
        assertThatThrownBy(() -> agiosService.deleteAgios(A)).hasMessageContaining("défusionnez-le");
        assertThatThrownBy(() -> agiosService.deleteAgios(groupe.id())).hasMessageContaining("défusionnez-la");
    }

    @Test
    @DisplayName("Paiement : la fusion se rapproche en une transaction, ses membres passent payés ; l'annulation remet tout à payer")
    void paiementEtAnnulation() {
        long groupe = agiosService.fusionner(List.of(A, B)).id();
        em.flush();

        assertThatThrownBy(() -> validation.processAgiosToTransaction(rapprochement(A, "100.00")))
                .isInstanceOf(AgiosBusinessException.class).hasMessageContaining("rapprochez la fusion");

        var transaction = validation.processAgiosToTransaction(rapprochement(groupe, "160.00"));
        em.flush();
        assertThat(transaction.debit()).isEqualByComparingTo("160.00");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM transaction WHERE transaction_source='AGIOS' AND referent IN (?, ?, ?)",
                Integer.class, groupe, A, B)).as("une seule transaction").isEqualTo(1);
        assertThat(jdbc.queryForList("SELECT status || '|' || date_valeur FROM agios WHERE id IN (?, ?, ?) ORDER BY id", String.class, A, B, groupe))
                .containsOnly("PAYE|" + JOUR);
        assertThat(agiosService.getById(groupe).ecart()).as("160 − 150").isEqualByComparingTo("10.00");
        assertThat(jdbc.queryForList("SELECT montant_facture FROM agios WHERE id IN (?, ?)", BigDecimal.class, A, B))
                .as("le facturé reste porté par la fusion").containsOnlyNulls();
        assertThatThrownBy(() -> agiosService.defusionner(groupe)).hasMessageContaining("payée");

        reverse.annulerTransaction(transaction.id());
        em.flush();
        assertThat(jdbc.queryForList("SELECT status || '|' || coalesce(date_valeur::text, 'sans') FROM agios WHERE id IN (?, ?, ?)",
                String.class, A, B, groupe)).containsOnly("PREVU|sans");
    }

    @Test
    @DisplayName("Complément : il s'ajoute à la fusion payée, jamais à un de ses agios de marché")
    void complementSurLaFusion() {
        long groupe = agiosService.fusionner(List.of(A, B)).id();
        em.flush();
        validation.processAgiosToTransaction(rapprochement(groupe, "150.00"));
        em.flush();

        AgiosComplementRequestDto saisie = new AgiosComplementRequestDto("Complément", "Revérification", new BigDecimal("5.00"), JOUR);
        assertThatThrownBy(() -> agiosService.creerComplement(A, saisie)).hasMessageContaining("ajoutez le complément à sa fusion");
        assertThat(agiosService.creerComplement(groupe, saisie).agiosPrincipalId()).isEqualTo(groupe);
    }

    @Test
    @DisplayName("Défusion : les agios de marché redeviennent indépendants et la fusion disparaît")
    void defusion() {
        long groupe = agiosService.fusionner(List.of(A, B)).id();
        em.flush();

        agiosService.defusionner(groupe);
        em.flush();

        assertThat(jdbc.queryForObject("SELECT count(*) FROM agios WHERE id = ?", Integer.class, groupe)).isZero();
        assertThat(jdbc.queryForList("SELECT coalesce(agios_groupe_id::text, 'libre') FROM agios WHERE id IN (?, ?)", String.class, A, B))
                .containsOnly("libre");
        assertThat(agiosService.searchAgios(critere(null), page()).getContent()).extracting(AgiosResponseDto::id).contains(A, B);
    }

    @Test
    @DisplayName("Le calculé d'une fusion à payer suit celui de ses agios de marché")
    void calculeActualise() {
        long groupe = agiosService.fusionner(List.of(A, B)).id();
        em.flush();
        jdbc.update("UPDATE agios SET montant_calcule = 120 WHERE id = ?", A);
        em.clear();

        fusionService.actualiserCalcule(groupe);
        em.flush();

        assertThat(jdbc.queryForObject("SELECT montant_calcule FROM agios WHERE id = ?", BigDecimal.class, groupe)).isEqualByComparingTo("170.00");
    }

    @Test
    @DisplayName("Filtre marché : l'agios du marché, puis sa fusion une fois fusionné, dans la liste comme dans l'export")
    void filtreMarche() {
        AgiosSearchDto parMarche = new AgiosSearchDto(BANQUE, null, null, null, null, null, null, null, null, null, BANQUE + 1, null);
        assertThat(agiosService.searchAgios(parMarche, page()).getContent()).extracting(AgiosResponseDto::id).containsExactly(B);

        long groupe = agiosService.fusionner(List.of(A, B)).id();
        em.flush();
        assertThat(agiosService.searchAgios(parMarche, page()).getContent()).extracting(AgiosResponseDto::id).containsExactly(groupe);
        byte[] export = agiosService.exporter(parMarche, staport.finance.gBanque.reports.export.FormatExport.EXCEL, null);
        try (var wb = new org.apache.poi.xssf.usermodel.XSSFWorkbook(new java.io.ByteArrayInputStream(export))) {
            var feuille = wb.getSheetAt(0);
            List<String> lignes = java.util.stream.IntStream.rangeClosed(0, feuille.getLastRowNum())
                    .mapToObj(i -> feuille.getRow(i) == null || feuille.getRow(i).getCell(0) == null ? "" : feuille.getRow(i).getCell(0).toString())
                    .toList();
            assertThat(lignes).contains("AGIOS / DROITS CONSTATÉS T4 2026 – FUSION M-1, M-2")
                    .as("le membre fusionné n'est pas exporté à côté de sa fusion").doesNotContain("AGIOS / DROITS CONSTATÉS T4 2026 – M-2");
            assertThat(String.join("|", lignes)).contains("Marché : M-2");
        } catch (java.io.IOException e) {
            throw new IllegalStateException(e);
        }
    }

    @Test
    @DisplayName("Candidats : seuls les groupes d'au moins deux agios à payer de même banque, type et période ; un agios fusionné en sort")
    void candidatsALaFusion() {
        agios(974205L, 3, BANQUE + 1, "5.00", "PREVU");   // DC T3 2026, marché M-2 : forme un groupe avec D

        assertThat(candidatsDeLaBanque()).extracting(c -> c.periodeNumero() + "|" + c.totalCalcule().stripTrailingZeros().toPlainString() + "|"
                        + c.agios().stream().map(a -> a.marcheNumero()).toList())
                .as("T4 (A, B ; C payé exclu) puis T3 (D, 974205), période la plus récente d'abord")
                .containsExactly("4|150|[M-1, M-2]", "3|15|[M-1, M-2]");
        assertThat(candidatsDeLaBanque().get(0).typeAgios()).isEqualTo(TypeAgios.DROIT_CONSTATE);

        agiosService.fusionner(List.of(A, B));
        em.flush();
        assertThat(candidatsDeLaBanque()).extracting(c -> c.periodeNumero()).as("le groupe T4 est fusionné").containsExactly(3);
    }

    @Test
    @DisplayName("Filtre par type d'agios : liste et export ; une fusion répond par son propre type")
    void filtreType() {
        jdbc.update("INSERT INTO agios (id, banque_id, status, libelle, observation, date_emission, type_agios, periodicite, periode_numero, annee, "
                + "montant_calcule) VALUES (974206, ?, 'PREVU', 'AGIOS / FACILITÉ DE CAISSE T4 2026', 'O', '2026-10-01', 'FACILITE_CAISSE', "
                + "'TRIMESTRIEL', 4, 2026, 3)", BANQUE);
        long groupe = agiosService.fusionner(List.of(A, B)).id();
        em.flush();

        assertThat(agiosService.searchAgios(parType(TypeAgios.FACILITE_CAISSE), page()).getContent()).extracting(AgiosResponseDto::id)
                .containsExactly(974206L);
        assertThat(agiosService.searchAgios(parType(TypeAgios.DROIT_CONSTATE), page()).getContent()).extracting(AgiosResponseDto::id)
                .containsExactlyInAnyOrder(groupe, C, D);
        assertThat(agiosService.searchAgios(parType(TypeAgios.FACTORING), page()).getContent()).isEmpty();
        byte[] export = agiosService.exporter(parType(TypeAgios.FACILITE_CAISSE), staport.finance.gBanque.reports.export.FormatExport.EXCEL, null);
        try (var wb = new org.apache.poi.xssf.usermodel.XSSFWorkbook(new java.io.ByteArrayInputStream(export))) {
            var feuille = wb.getSheetAt(0);
            String cellules = java.util.stream.IntStream.rangeClosed(0, feuille.getLastRowNum())
                    .mapToObj(i -> feuille.getRow(i) == null || feuille.getRow(i).getCell(0) == null ? "" : feuille.getRow(i).getCell(0).toString())
                    .collect(java.util.stream.Collectors.joining("|"));
            assertThat(cellules).contains("AGIOS / FACILITÉ DE CAISSE T4 2026").doesNotContain("DROITS CONSTATÉS");
        } catch (java.io.IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private List<staport.finance.gBanque.Agios.dtos.AgiosFusionCandidatDto> candidatsDeLaBanque() {
        return agiosService.getCandidatsFusion().stream().filter(c -> c.banqueId() == BANQUE).toList();
    }

    private static AgiosSearchDto parType(TypeAgios type) {
        return new AgiosSearchDto(BANQUE, null, null, null, null, null, null, null, null, null, null, type);
    }

    private void agios(long id, int trimestre, long marche, String calcule, String statut) {
        jdbc.update("INSERT INTO agios (id, banque_id, status, libelle, observation, date_emission, type_agios, periodicite, periode_numero, annee, "
                + "montant_calcule, montant_facture, marche_id) VALUES (?, ?, ?, ?, 'O', ?, 'DROIT_CONSTATE', 'TRIMESTRIEL', ?, 2026, ?, ?, ?)",
                id, BANQUE, statut, "AGIOS / DROITS CONSTATÉS T" + trimestre + " 2026 – M-" + (marche - BANQUE + 1),
                LocalDate.of(2026, trimestre * 3 - 2, 1), trimestre, new BigDecimal(calcule),
                "PAYE".equals(statut) ? new BigDecimal(calcule) : null, marche);
    }

    private void journalier(long agios, long marche, String date, String ttc) {
        jdbc.update("INSERT INTO agios_journalier (agios_ht, agios_ttc, base_calcul, date_valeur, nb_recalculs, solde_journalier, taux_applique, "
                + "tva, banque_id, date_calcul, marche_id, type_agios, agios_id) VALUES (?, ?, 1000, ?::date, 1, 1000, 5, 0, ?, now(), ?, "
                + "'DROIT_CONSTATE', ?)", new BigDecimal(ttc), new BigDecimal(ttc), date, BANQUE, marche, agios);
    }

    private AgiosValidationRequest rapprochement(long agiosId, String facture) {
        return new AgiosValidationRequest(agiosId, 0d, null, null, JOUR, JOUR, "TEST", "TEST", RAPPROCHEMENT,
                facture == null ? null : new BigDecimal(facture), null);
    }

    private static AgiosSearchDto critere(String libelle) {
        return new AgiosSearchDto(BANQUE, libelle, null, null, null, null, null, null, null, null, null, null);
    }

    private static PageRequest page() {
        return PageRequest.of(0, 20, Sort.by(Sort.Direction.DESC, "dateEmission"));
    }
}
