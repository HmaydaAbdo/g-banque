package staport.finance.gBanque.cautions;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.jdbc.core.JdbcTemplate;
import staport.finance.gBanque.AbstractIntegrationTest;
import staport.finance.gBanque.LigneFonctionnelle.generalLignes.dtos.LigneFonctionnelleResponse;
import staport.finance.gBanque.LigneFonctionnelle.generalLignes.dtos.LigneFonctionnelleSearchCriteria;
import staport.finance.gBanque.LigneFonctionnelle.generalLignes.services.ILigneFonctionnelleService;
import staport.finance.gBanque.LigneFonctionnelle.specifiqueLignes.dtos.LigneFonctionnelleSpecifiqueResponse;
import staport.finance.gBanque.LigneFonctionnelle.specifiqueLignes.dtos.LigneFonctionnelleSpecifiqueSearchCriteria;
import staport.finance.gBanque.LigneFonctionnelle.specifiqueLignes.services.ILigneFonctionnelleSpecifiqueService;

import java.time.LocalDate;
import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Encours et disponible des lignes de Préfinancement, Droit Constaté et Factoring à une date D (sur PostgreSQL réel) :
 * encours = Σ déblocages − Σ remboursements, disponible = plafond − encours ; un mouvement payé compte à sa date de
 * valeur, un mouvement prévu à sa date d'émission ; la vue « payé uniquement » ignore les mouvements prévus.
 */
class EncoursMouvementsIntegrationTest extends AbstractIntegrationTest {

    private static final AtomicLong UNICITE = new AtomicLong(800_000);
    private static final String NOM_BANQUE = "MvtBanque";

    @Autowired private ILigneFonctionnelleService ligneService;
    @Autowired private ILigneFonctionnelleSpecifiqueService ligneSpecifiqueService;
    @Autowired private JdbcTemplate jdbc;

    @BeforeEach
    void nettoyer() {
        String maBanque = "(SELECT id FROM banque WHERE nom = '" + NOM_BANQUE + "')";
        String mesMarches = "(SELECT id FROM marches WHERE banque_id IN " + maBanque + ")";
        jdbc.update("DELETE FROM prefinancement WHERE marche_id IN " + mesMarches);
        jdbc.update("DELETE FROM droit_constate WHERE marche_id IN " + mesMarches + " OR banque_id IN " + maBanque);
        jdbc.update("DELETE FROM factoring WHERE marche_id IN " + mesMarches);
        jdbc.update("DELETE FROM ligne_fonctionnelle_marche WHERE ligne_id IN (SELECT id FROM ligne_fonctionnelle WHERE banque_id IN " + maBanque + ")");
        jdbc.update("DELETE FROM ligne_fonctionnelle WHERE banque_id IN " + maBanque);
        jdbc.update("DELETE FROM ligne_fonctionnelle_specifique WHERE marche_id IN " + mesMarches);
        jdbc.update("DELETE FROM marches WHERE banque_id IN " + maBanque);
        jdbc.update("DELETE FROM banque WHERE nom = '" + NOM_BANQUE + "'");
    }

    // ── Données ───────────────────────────────────────────────────────────────

    private long banque() {
        long n = UNICITE.incrementAndGet();
        return jdbc.queryForObject("INSERT INTO banque (date_creation, date_modification, numero_compte, agence, nom, address, devise, "
                + "logo_data) VALUES (CURRENT_DATE, CURRENT_DATE, 'MV" + n + "', 'Agence', '" + NOM_BANQUE + "', 'Adresse', 'MAD', "
                + "decode('00', 'hex')) RETURNING id", Long.class);
    }

    private long nature(String code) {
        jdbc.update("INSERT INTO nature_ligne_fonctionnelle (date_creation, date_modification, code, portee, description, label) "
                + "VALUES (CURRENT_DATE, CURRENT_DATE, '" + code + "', 'GENERALE_ET_SPECIFIQUE', 'essai', '" + code + "') ON CONFLICT DO NOTHING");
        return jdbc.queryForObject("SELECT id FROM nature_ligne_fonctionnelle WHERE code = ?", Long.class, code);
    }

    private long marche(long banque) {
        long n = UNICITE.incrementAndGet();
        return jdbc.queryForObject("INSERT INTO marches (banque_id, actif, created_at, modified_at, montant, numero, maitre_douvrage, nom) "
                + "VALUES (" + banque + ", true, now(), now(), 10000000.00, 'MV-" + n + "', 'MO', 'Marche MV') RETURNING id", Long.class);
    }

    private long ligneGenerale(long banque, long nature, long marche) {
        long id = jdbc.queryForObject("INSERT INTO ligne_fonctionnelle (banque_id, nature_ligne_id, actif, date_depart, date_fin, taux, plafond, "
                + "date_creation, date_modification) VALUES (" + banque + ", " + nature + ", true, DATE '2026-01-01', DATE '2030-12-31', 1.25, "
                + "1000, now(), now()) RETURNING id", Long.class);
        jdbc.update("INSERT INTO ligne_fonctionnelle_marche (ligne_id, marche_id) VALUES (?, ?)", id, marche);
        return id;
    }

    private void ligneSpecifique(long marche, long nature) {
        jdbc.update("INSERT INTO ligne_fonctionnelle_specifique (actif, date_depart, date_fin, plafond, taux, date_creation, date_modification, "
                + "marche_id, nature_ligne_id) VALUES (true, DATE '2026-01-01', DATE '2030-12-31', 1000, 1.25, now(), now(), " + marche + ", " + nature + ")");
    }

    private void mouvement(String table, long banque, long marche, String type, String statut, String montant,
                           LocalDate emission, LocalDate valeur) {
        String colBanque = "droit_constate".equals(table) ? "banque_id, " : "";
        String valBanque = "droit_constate".equals(table) ? banque + ", " : "";
        jdbc.update("INSERT INTO " + table + " (" + colBanque + "marche_id, type, status, montant, libelle, observation, date_emission, date_valeur) "
                + "VALUES (" + valBanque + marche + ", '" + type + "', '" + statut + "', " + montant + ", 'L', 'O', DATE '" + emission + "', "
                + (valeur == null ? "NULL" : "DATE '" + valeur + "'") + ")");
    }

    /**
     * Plafond 1000. Aujourd'hui = J :
     * déblocage payé 600 (valeur J-20), remboursement payé 100 (valeur J-5),
     * déblocage prévu 300 (émission J-2), remboursement prévu 50 (émission J+10, pas encore à échéance).
     */
    private long[] preparer(String table, String codeNature) {
        LocalDate j = LocalDate.now();
        long banque = banque();
        long marche = marche(banque);
        mouvement(table, banque, marche, "DEBLOCAGE", "PAYE", "600", j.minusDays(25), j.minusDays(20));
        mouvement(table, banque, marche, "REMBOURSEMENT", "PAYE", "100", j.minusDays(8), j.minusDays(5));
        mouvement(table, banque, marche, "DEBLOCAGE", "PREVU", "300", j.minusDays(2), null);
        mouvement(table, banque, marche, "REMBOURSEMENT", "PREVU", "50", j.plusDays(10), null);
        return new long[]{banque, marche, nature(codeNature)};
    }

    private LigneFonctionnelleResponse generale(long[] ctx, LocalDate date, boolean payeSeulement) {
        var criteres = new LigneFonctionnelleSearchCriteria(ctx[0], ctx[2], null, null, true, null);
        return ligneService.getPaginatedLigneFonctionnelles(criteres, PageRequest.of(0, 10), date, payeSeulement).getContent().get(0);
    }

    private LigneFonctionnelleSpecifiqueResponse specifique(long[] ctx, LocalDate date, boolean payeSeulement) {
        var criteres = new LigneFonctionnelleSpecifiqueSearchCriteria(ctx[0], ctx[2], null, true, null, ctx[1]);
        return ligneSpecifiqueService.getLignesFonctionnellesSpecifiques(criteres, PageRequest.of(0, 10), date, payeSeulement).getContent().get(0);
    }

    private void verifie(java.math.BigDecimal encours, java.math.BigDecimal solde, String attenduEncours) {
        assertThat(encours).isEqualByComparingTo(attenduEncours);
        assertThat(solde).as("disponible = plafond − encours").isEqualByComparingTo(new java.math.BigDecimal("1000").subtract(new java.math.BigDecimal(attenduEncours)));
    }

    // ── Calcul ────────────────────────────────────────────────────────────────

    @ParameterizedTest(name = "{0} — ligne générale")
    @CsvSource({"PREFINANCEMENT,prefinancement", "DROIT_CONSTATE,droit_constate", "FACTORING,factoring"})
    @DisplayName("Ligne générale : encours = déblocages − remboursements, vue prévisionnelle ou payé uniquement, à une date")
    void calculLigneGenerale(String codeNature, String table) {
        long[] ctx = preparer(table, codeNature);
        ligneGenerale(ctx[0], ctx[2], ctx[1]);
        LocalDate j = LocalDate.now();

        var previsionnel = generale(ctx, null, false);
        verifie(previsionnel.encours(), previsionnel.solde(), "800");   // 600 − 100 + 300 ; le remboursement prévu futur ne compte pas
        var paye = generale(ctx, null, true);
        verifie(paye.encours(), paye.solde(), "500");                    // 600 − 100

        var avantRemboursement = generale(ctx, j.minusDays(10), false);
        verifie(avantRemboursement.encours(), avantRemboursement.solde(), "600"); // le prévu J-2 et le remboursement J-5 sont postérieurs
        var avantTout = generale(ctx, j.minusDays(30), false);
        verifie(avantTout.encours(), avantTout.solde(), "0");            // aucune opération : encours nul, disponible = plafond
        var jourDuRemboursement = generale(ctx, j.minusDays(5), true);
        verifie(jourDuRemboursement.encours(), jourDuRemboursement.solde(), "500"); // date de valeur ≤ D inclusive
    }

    @ParameterizedTest(name = "{0} — ligne spécifique")
    @CsvSource({"PREFINANCEMENT,prefinancement", "DROIT_CONSTATE,droit_constate", "FACTORING,factoring"})
    @DisplayName("Ligne spécifique : même règle que la ligne générale")
    void calculLigneSpecifique(String codeNature, String table) {
        long[] ctx = preparer(table, codeNature);
        ligneSpecifique(ctx[1], ctx[2]);
        LocalDate j = LocalDate.now();

        var previsionnel = specifique(ctx, null, false);
        verifie(previsionnel.encours(), previsionnel.solde(), "800");
        var paye = specifique(ctx, null, true);
        verifie(paye.encours(), paye.solde(), "500");
        var passe = specifique(ctx, j.minusDays(10), false);
        verifie(passe.encours(), passe.solde(), "600");
    }
}
