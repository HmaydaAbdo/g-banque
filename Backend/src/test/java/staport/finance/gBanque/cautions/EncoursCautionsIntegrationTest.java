package staport.finance.gBanque.cautions;

import staport.finance.gBanque.reports.export.FormatExport;
import com.lowagie.text.pdf.PdfReader;
import com.lowagie.text.pdf.parser.PdfTextExtractor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import staport.finance.gBanque.AbstractIntegrationTest;
import staport.finance.gBanque.LigneFonctionnelle.generalLignes.dtos.LigneFonctionnelleResponse;
import staport.finance.gBanque.LigneFonctionnelle.generalLignes.entities.LigneFonctionnelle;
import staport.finance.gBanque.LigneFonctionnelle.generalLignes.repositories.LigneFonctionnelleRepository;
import staport.finance.gBanque.LigneFonctionnelle.generalLignes.services.EncoursCautionService;
import staport.finance.gBanque.LigneFonctionnelle.generalLignes.services.ILigneFonctionnelleService;
import staport.finance.gBanque.LigneFonctionnelle.specifiqueLignes.entities.LigneFonctionnelleSpecifique;
import staport.finance.gBanque.LigneFonctionnelle.specifiqueLignes.repositories.LigneFonctionnelleSpecifiqueRepository;
import staport.finance.gBanque.cautions.dtos.request.CautionCreateDto;
import staport.finance.gBanque.cautions.dtos.request.CautionUpdateDto;
import staport.finance.gBanque.cautions.dtos.request.CloturerCautionRequest;
import staport.finance.gBanque.cautions.dtos.request.RouvrirCautionRequest;
import staport.finance.gBanque.cautions.dtos.response.RouvrirCautionResponse;
import staport.finance.gBanque.cautions.dtos.response.CautionResponseDto;
import staport.finance.gBanque.cautions.exceptions.CautionBusinessException;
import staport.finance.gBanque.cautions.services.ICautionService;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Encours et disponible des lignes de caution, et contrôles de rattachement, sur PostgreSQL réel.
 */
class EncoursCautionsIntegrationTest extends AbstractIntegrationTest {

    private static final AtomicLong UNICITE = new AtomicLong(700_000);

    @Autowired private ICautionService cautionService;
    @Autowired private ILigneFonctionnelleService ligneService;
    @Autowired private EncoursCautionService encoursCautionService;
    @Autowired private LigneFonctionnelleRepository ligneRepository;
    @Autowired private LigneFonctionnelleSpecifiqueRepository specifiqueRepository;
    @Autowired private staport.finance.gBanque.LigneFonctionnelle.specifiqueLignes.services.ILigneFonctionnelleSpecifiqueService ligneSpecifiqueService;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private PlatformTransactionManager transactionManager;

    @BeforeEach
    void nettoyer() {
        String mesBanques = "(SELECT id FROM banque WHERE nom IN ('EncBanqueA', 'EncBanqueB'))";
        jdbc.update("DELETE FROM commission WHERE caution_id IS NOT NULL");
        jdbc.update("DELETE FROM cautions");
        jdbc.update("DELETE FROM ligne_fonctionnelle_marche WHERE ligne_id IN (SELECT id FROM ligne_fonctionnelle WHERE banque_id IN " + mesBanques + ")");
        jdbc.update("DELETE FROM ligne_fonctionnelle WHERE ligne_mere_id IS NOT NULL AND banque_id IN " + mesBanques);
        jdbc.update("DELETE FROM ligne_fonctionnelle WHERE banque_id IN " + mesBanques);
        jdbc.update("DELETE FROM ligne_fonctionnelle_specifique WHERE marche_id IN (SELECT id FROM marches WHERE banque_id IN " + mesBanques + ")");
        jdbc.update("DELETE FROM marches WHERE banque_id IN " + mesBanques);
        jdbc.update("DELETE FROM banque WHERE nom IN ('EncBanqueA', 'EncBanqueB')");
    }

    // ── Données ───────────────────────────────────────────────────────────────

    private long banque(String nom) {
        long n = UNICITE.incrementAndGet();
        return jdbc.queryForObject("INSERT INTO banque (date_creation, date_modification, numero_compte, agence, nom, address, devise, "
                + "logo_data) VALUES (CURRENT_DATE, CURRENT_DATE, 'EN" + n + "', 'Agence', '" + nom + "', 'Adresse', 'MAD', "
                + "decode('00', 'hex')) RETURNING id", Long.class);
    }

    private long nature(String code, String label) {
        jdbc.update("INSERT INTO nature_ligne_fonctionnelle (date_creation, date_modification, code, portee, description, label) "
                + "VALUES (CURRENT_DATE, CURRENT_DATE, '" + code + "', 'GENERALE_ET_SPECIFIQUE', 'essai', '" + label + "') ON CONFLICT DO NOTHING");
        return jdbc.queryForObject("SELECT id FROM nature_ligne_fonctionnelle WHERE code = ?", Long.class, code);
    }

    private long marche(long banque, String numero) {
        long n = UNICITE.incrementAndGet();
        return jdbc.queryForObject("INSERT INTO marches (banque_id, actif, created_at, modified_at, montant, numero, maitre_douvrage, nom) "
                + "VALUES (" + banque + ", true, now(), now(), 10000000.00, '" + numero + "-" + n + "', 'MO', 'Marche " + numero
                + "') RETURNING id", Long.class);
    }

    private long ligne(long banque, long nature, String plafond, Long mere) {
        return jdbc.queryForObject("INSERT INTO ligne_fonctionnelle (banque_id, nature_ligne_id, actif, date_depart, date_fin, taux, plafond, "
                + "date_creation, date_modification, ligne_mere_id) VALUES (" + banque + ", " + nature + ", true, DATE '2026-01-01', "
                + "DATE '2030-12-31', 1.25, " + plafond + ", now(), now(), " + mere + ") RETURNING id", Long.class);
    }

    private void ligneSpecifique(long marche, long nature, String plafond) {
        jdbc.update("INSERT INTO ligne_fonctionnelle_specifique (actif, date_depart, date_fin, plafond, taux, date_creation, date_modification, "
                + "marche_id, nature_ligne_id) VALUES (true, DATE '2026-01-01', DATE '2030-12-31', " + plafond + ", 1.25, now(), now(), "
                + marche + ", " + nature + ")");
    }

    private CautionCreateDto creation(long banque, long nature, Long marche, String montant) {
        return new CautionCreateDto(banque, nature, marche, LocalDate.now(), "ENC" + UNICITE.incrementAndGet(), "Test", "Organisme",
                new BigDecimal(montant), new BigDecimal("1.2"), null);
    }

    private long cautionSql(long banque, long nature, Long marche, String montant, LocalDate prise, LocalDate mainLevee) {
        return jdbc.queryForObject("INSERT INTO cautions (created_at, updated_at, date_de_prise, date_de_main_levee, montant, taux, banque_id, "
                + "nature_id, marche_id, designation, numero_caution, organisme, actif) VALUES (CURRENT_DATE, CURRENT_DATE, DATE '" + prise + "', "
                + (mainLevee == null ? "NULL" : "DATE '" + mainLevee + "'") + ", " + montant + ", 1.2, " + banque + ", " + nature + ", " + marche
                + ", 'Test', 'ENC" + UNICITE.incrementAndGet() + "', 'Organisme', " + (mainLevee == null) + ") RETURNING id", Long.class);
    }

    private LigneFonctionnelleResponse ligneAffichee(long banque, long nature) {
        return ligneService.getLignesActivesParNatures(List.of(nature)).stream()
                .filter(l -> l.banqueId() == banque).findFirst().orElseThrow();
    }

    // ── Calcul ────────────────────────────────────────────────────────────────

    private static String texte(byte[] pdf) throws Exception {
        PdfReader reader = new PdfReader(pdf);
        PdfTextExtractor extracteur = new PdfTextExtractor(reader);
        StringBuilder sb = new StringBuilder();
        for (int page = 1; page <= reader.getNumberOfPages(); page++) {
            sb.append(extracteur.getTextFromPage(page)).append('\n');
        }
        return sb.toString();
    }

    @Test
    @DisplayName("Encours = somme des cautions actives de la ligne ; disponible = plafond - encours")
    void encoursEtDisponible() {
        long a = banque("EncBanqueA");
        long definitive = nature("CAUT_DEF", "Cautions Définitives");
        long m1 = marche(a, "M1");
        ligne(a, definitive, "1000", null);

        cautionService.creer(creation(a, definitive, m1, "300"));
        cautionService.creer(creation(a, definitive, m1, "150"));

        LigneFonctionnelleResponse ligne = ligneAffichee(a, definitive);
        assertThat(ligne.encours()).isEqualByComparingTo("450");
        assertThat(ligne.solde()).isEqualByComparingTo("550");
    }

    @Test
    @DisplayName("Date D : la liste des lignes affiche l'encours et le disponible à la date choisie ; date future refusée")
    void consultationALaDateD() throws Exception {
        long a = banque("EncBanqueA");
        long definitive = nature("CAUT_DEF", "Cautions Définitives");
        long m1 = marche(a, "M1");
        ligne(a, definitive, "10000", null);
        LocalDate aujourdhui = LocalDate.now();
        cautionSql(a, definitive, m1, "100", aujourdhui.minusDays(60), null);
        cautionSql(a, definitive, m1, "200", aujourdhui.minusDays(60), aujourdhui.minusDays(5));
        var criteres = new staport.finance.gBanque.LigneFonctionnelle.generalLignes.dtos.LigneFonctionnelleSearchCriteria(
                a, definitive, null, null, true, null);
        var page = org.springframework.data.domain.PageRequest.of(0, 10);

        LigneFonctionnelleResponse aujourdhuiDto = ligneService.getPaginatedLigneFonctionnelles(criteres, page, null, false).getContent().get(0);
        assertThat(aujourdhuiDto.encours()).as("sans date : aujourd'hui").isEqualByComparingTo("100");
        assertThat(aujourdhuiDto.solde()).isEqualByComparingTo("9900");

        LigneFonctionnelleResponse passe = ligneService
                .getPaginatedLigneFonctionnelles(criteres, page, aujourdhui.minusDays(10), false).getContent().get(0);
        assertThat(passe.encours()).as("avant la main levée de la caution de 200").isEqualByComparingTo("300");
        assertThat(passe.solde()).isEqualByComparingTo("9700");
        assertThat(passe.plafond()).isEqualByComparingTo("10000");

        assertThatThrownBy(() -> ligneService.getPaginatedLigneFonctionnelles(criteres, page, aujourdhui.plusDays(1), false))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("postérieure à aujourd'hui");
        String libelle = "Encours des lignes au " + aujourdhui.minusDays(10).format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy"));
        assertThat(texte(ligneService.exporter(criteres, aujourdhui.minusDays(10), false, FormatExport.PDF, null))).as("PDF à une date passée : mention datée").contains(libelle);
        assertThat(texte(ligneService.exporter(criteres, null, false, FormatExport.PDF, null))).as("PDF sans date : pas de mention datée").doesNotContain("Encours des lignes au");
    }

    @Test
    @DisplayName("Dates : prise future non comptée, main levée libère le plafond le jour même, consultation à une date passée")
    void encoursSelonLesDates() {
        long a = banque("EncBanqueA");
        long definitive = nature("CAUT_DEF", "Cautions Définitives");
        long m1 = marche(a, "M1");
        long idLigne = ligne(a, definitive, "10000", null);
        LocalDate aujourdhui = LocalDate.now();
        cautionSql(a, definitive, m1, "100", aujourdhui.minusDays(60), null);                          // toujours active
        cautionSql(a, definitive, m1, "200", aujourdhui.minusDays(60), aujourdhui.minusDays(5));       // main levée il y a 5 jours
        cautionSql(a, definitive, m1, "400", aujourdhui.plusDays(10), null);                           // prise dans 10 jours

        LigneFonctionnelle ligne = ligneRepository.findById(idLigne).orElseThrow();
        assertThat(encoursCautionService.encoursGenerale(ligne, aujourdhui)).isEqualByComparingTo("100");
        assertThat(encoursCautionService.encoursGenerale(ligne, aujourdhui.minusDays(10))).isEqualByComparingTo("300");
        assertThat(encoursCautionService.encoursGenerale(ligne, aujourdhui.minusDays(5)))
                .as("la main levée libère le plafond le jour même").isEqualByComparingTo("100");
        assertThat(encoursCautionService.encoursGenerale(ligne, aujourdhui.plusDays(10))).isEqualByComparingTo("500");
        assertThat(ligneAffichee(a, definitive).encours()).isEqualByComparingTo("100");
    }

    @Test
    @DisplayName("Sous-ligne : l'encours et le disponible affichés sont ceux de la ligne mère")
    void ligneMereEtSousLigne() {
        long a = banque("EncBanqueA");
        long administrative = nature("CAUT_ADMIN", "Caution Administrative");
        long definitive = nature("CAUT_DEF", "Cautions Définitives");
        long m1 = marche(a, "M1");
        long mere = ligne(a, administrative, "5000", null);
        long sousLigne = ligne(a, definitive, "2000", mere);

        cautionService.creer(creation(a, definitive, m1, "500"));

        LigneFonctionnelleResponse affichee = ligneAffichee(a, definitive);
        assertThat(affichee.plafond()).isEqualByComparingTo("5000");
        assertThat(affichee.encours()).isEqualByComparingTo("500");
        assertThat(affichee.solde()).isEqualByComparingTo("4500");
        assertThat(encoursCautionService.encoursGenerale(ligneRepository.findById(mere).orElseThrow(), LocalDate.now()))
                .isEqualByComparingTo("500");
        assertThat(encoursCautionService.encoursGenerale(ligneRepository.findById(sousLigne).orElseThrow(), LocalDate.now()))
                .as("encours interne de la sous-ligne").isEqualByComparingTo("500");
    }

    @Test
    @DisplayName("Marché doté d'une ligne spécifique : la caution consomme la spécifique, pas la générale")
    void ligneSpecifique() {
        long a = banque("EncBanqueA");
        long definitive = nature("CAUT_DEF", "Cautions Définitives");
        long m1 = marche(a, "M1");
        long m2 = marche(a, "M2");
        ligne(a, definitive, "1000", null);
        ligneSpecifique(m2, definitive, "400");

        cautionService.creer(creation(a, definitive, m1, "100"));
        cautionService.creer(creation(a, definitive, m2, "250"));

        assertThat(ligneAffichee(a, definitive).encours()).isEqualByComparingTo("100");
        // Les associations paresseuses de la ligne spécifique se lisent dans une transaction, comme dans l'application.
        BigDecimal encoursSpecifique = new TransactionTemplate(transactionManager).execute(statut -> {
            LigneFonctionnelleSpecifique specifique = specifiqueRepository.findAll().stream()
                    .filter(s -> s.getMarche().getId().equals(m2)).findFirst().orElseThrow();
            return encoursCautionService.encoursSpecifique(specifique, LocalDate.now());
        });
        assertThat(encoursSpecifique).isEqualByComparingTo("250");
    }

    @Test
    @DisplayName("Caution provisoire sans marché : elle consomme la ligne générale de sa banque et de sa nature")
    void provisoireSansMarche() {
        long a = banque("EncBanqueA");
        long provisoire = nature("CAUT_PROV", "Cautions Provisoires");
        ligne(a, provisoire, "1000", null);

        cautionService.creer(creation(a, provisoire, null, "120"));

        assertThat(ligneAffichee(a, provisoire).encours()).isEqualByComparingTo("120");
    }

    // ── Contrôles ─────────────────────────────────────────────────────────────

    @Test
    @DisplayName("Une caution provisoire ne peut pas avoir de marché")
    void provisoireAvecMarcheRefusee() {
        long a = banque("EncBanqueA");
        long provisoire = nature("CAUT_PROV", "Cautions Provisoires");
        long m1 = marche(a, "M1");
        ligne(a, provisoire, "1000", null);

        assertThatThrownBy(() -> cautionService.creer(creation(a, provisoire, m1, "120")))
                .isInstanceOf(CautionBusinessException.class)
                .hasMessageContaining("caution provisoire ne peut pas être rattachée à un marché");
    }

    @Test
    @DisplayName("Le marché doit appartenir à la banque de la caution (création et modification)")
    void marcheAutreBanqueRefuse() {
        long a = banque("EncBanqueA");
        long b = banque("EncBanqueB");
        long definitive = nature("CAUT_DEF", "Cautions Définitives");
        long marcheDeB = marche(b, "MB");
        long m1 = marche(a, "M1");
        ligne(a, definitive, "1000", null);
        ligne(b, definitive, "1000", null);

        assertThatThrownBy(() -> cautionService.creer(creation(a, definitive, marcheDeB, "100")))
                .isInstanceOf(CautionBusinessException.class)
                .hasMessageContaining("appartient à la banque « EncBanqueB », pas à la banque « EncBanqueA »");

        CautionResponseDto creee = cautionService.creer(creation(a, definitive, m1, "100"));
        CautionUpdateDto modification = new CautionUpdateDto(a, definitive, marcheDeB, LocalDate.now(), null, creee.numeroCaution(),
                "Test", "Organisme", new BigDecimal("100"), new BigDecimal("1.2"), null);
        assertThatThrownBy(() -> cautionService.modifier(creee.id(), modification))
                .isInstanceOf(CautionBusinessException.class)
                .hasMessageContaining("appartient à la banque « EncBanqueB »");
    }

    @Test
    @DisplayName("Sans ligne fonctionnelle active pour la banque et la nature, la création est bloquée")
    void sansLigneActiveRefusee() {
        long a = banque("EncBanqueA");
        long definitive = nature("CAUT_DEF", "Cautions Définitives");
        long m1 = marche(a, "M1");

        assertThatThrownBy(() -> cautionService.creer(creation(a, definitive, m1, "100")))
                .isInstanceOf(CautionBusinessException.class)
                .hasMessageContaining("Aucune ligne fonctionnelle active de nature « ")
                .hasMessageContaining(" » pour la banque « EncBanqueA » couvrant le marché « M1-")
                .hasMessageContaining("Créez d'abord cette ligne");
    }

    @Test
    @DisplayName("Dépassement du plafond : la caution est enregistrée avec un avertissement en français")
    void depassementAvertit() {
        long a = banque("EncBanqueA");
        long definitive = nature("CAUT_DEF", "Cautions Définitives");
        long m1 = marche(a, "M1");
        ligne(a, definitive, "1000", null);

        CautionResponseDto premiere = cautionService.creer(creation(a, definitive, m1, "300"));
        CautionResponseDto depassante = cautionService.creer(creation(a, definitive, m1, "800"));

        assertThat(premiere.avertissement()).isNull();
        assertThat(depassante.id()).isNotNull();
        assertThat(depassante.avertissement()).contains("fait dépasser le plafond").contains("La caution est bien enregistrée");
        assertThat(ligneAffichee(a, definitive).solde()).isEqualByComparingTo("-100");
    }

    @Test
    @DisplayName("La date de main levée ne peut pas être dans le futur (clôture et modification)")
    void mainLeveeFutureRefusee() {
        long a = banque("EncBanqueA");
        long definitive = nature("CAUT_DEF", "Cautions Définitives");
        long m1 = marche(a, "M1");
        ligne(a, definitive, "1000", null);
        CautionResponseDto creee = cautionService.creer(creation(a, definitive, m1, "100"));
        LocalDate demain = LocalDate.now().plusDays(1);

        assertThatThrownBy(() -> cautionService.cloturer(creee.id(), new CloturerCautionRequest(demain)))
                .isInstanceOf(CautionBusinessException.class)
                .hasMessageContaining("ne peut pas être postérieure à aujourd'hui");

        CautionUpdateDto modification = new CautionUpdateDto(a, definitive, m1, LocalDate.now(), demain, creee.numeroCaution(),
                "Test", "Organisme", new BigDecimal("100"), new BigDecimal("1.2"), null);
        assertThatThrownBy(() -> cautionService.modifier(creee.id(), modification))
                .isInstanceOf(CautionBusinessException.class)
                .hasMessageContaining("ne peut pas être postérieure à aujourd'hui");
    }

    // ── Réouverture d'une caution clôturée (GBAN-13) ──────────────────────────

    private void commissionCloture(long banque, long caution, String status) {
        jdbc.update("INSERT INTO commission (banque_id, caution_id, montant, operation, status, type_commission, libelle, observation, date_emission) "
                + "VALUES (" + banque + ", " + caution + ", 100, 'CAUTION', '" + status + "', 'CLOTURE', 'cloture', 'CAUTION', CURRENT_DATE)");
    }

    @Test
    @DisplayName("Réouverture : la caution redevient active, la main levée est effacée et la commission de clôture non réglée est supprimée")
    void reouvertureSupprimeCommissionPrevue() {
        long a = banque("EncBanqueA");
        long definitive = nature("CAUT_DEF", "Cautions Définitives");
        long m1 = marche(a, "M1");
        long id = cautionSql(a, definitive, m1, "100", LocalDate.now().minusDays(10), LocalDate.now().minusDays(1));
        commissionCloture(a, id, "PREVU");

        RouvrirCautionResponse reponse = cautionService.rouvrir(id, new RouvrirCautionRequest("Clôture par erreur"));

        assertThat(reponse.avertissement()).isNull();
        assertThat(jdbc.queryForObject("SELECT actif FROM cautions WHERE id = " + id, Boolean.class)).isTrue();
        assertThat(jdbc.queryForObject("SELECT date_de_main_levee FROM cautions WHERE id = " + id, java.sql.Date.class)).isNull();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM commission WHERE caution_id = " + id, Integer.class)).isZero();
    }

    @Test
    @DisplayName("Réouverture : une commission de clôture déjà réglée est conservée et la réponse porte un avertissement")
    void reouvertureConserveCommissionPayee() {
        long a = banque("EncBanqueA");
        long definitive = nature("CAUT_DEF", "Cautions Définitives");
        long m1 = marche(a, "M1");
        long id = cautionSql(a, definitive, m1, "100", LocalDate.now().minusDays(10), LocalDate.now().minusDays(1));
        commissionCloture(a, id, "PAYE");

        RouvrirCautionResponse reponse = cautionService.rouvrir(id, new RouvrirCautionRequest("Clôture par erreur"));

        assertThat(reponse.avertissement()).contains("déjà réglée").contains("conservée");
        assertThat(jdbc.queryForObject("SELECT actif FROM cautions WHERE id = " + id, Boolean.class)).isTrue();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM commission WHERE caution_id = " + id, Integer.class)).isEqualTo(1);
    }

    @Test
    @DisplayName("Réouverture refusée pour une caution déjà active")
    void reouvertureRefuseeSiActive() {
        long a = banque("EncBanqueA");
        long definitive = nature("CAUT_DEF", "Cautions Définitives");
        long m1 = marche(a, "M1");
        long id = cautionSql(a, definitive, m1, "100", LocalDate.now(), null);

        assertThatThrownBy(() -> cautionService.rouvrir(id, new RouvrirCautionRequest("x")))
                .isInstanceOf(CautionBusinessException.class)
                .hasMessageContaining("n'est pas clôturée");
    }

    // ── Détail d'une ligne de caution (GBAN-5) ───────────────────────────────

    @Test
    @DisplayName("Détail d'une ligne générale : les cautions comptées à la date D, dont la somme est l'encours ; date future refusée")
    void detailLigneGenerale() {
        long a = banque("EncBanqueA");
        long definitive = nature("CAUT_DEF", "Cautions Définitives");
        long m1 = marche(a, "M1");
        long idLigne = ligne(a, definitive, "10000", null);
        LocalDate aujourdhui = LocalDate.now();
        cautionSql(a, definitive, m1, "100", aujourdhui.minusDays(60), null);
        cautionSql(a, definitive, m1, "200", aujourdhui.minusDays(50), aujourdhui.minusDays(5));
        cautionSql(a, definitive, m1, "400", aujourdhui.plusDays(10), null);

        var aujourdhuiDetail = ligneService.getCautionsDeLaLigne(idLigne, null);
        assertThat(aujourdhuiDetail.dateReference()).isEqualTo(aujourdhui);
        assertThat(aujourdhuiDetail.cautions()).extracting(c -> c.montant().intValue()).containsExactly(100);
        assertThat(aujourdhuiDetail.encours()).isEqualByComparingTo("100");
        assertThat(aujourdhuiDetail.solde()).isEqualByComparingTo("9900");
        assertThat(aujourdhuiDetail.plafond()).isEqualByComparingTo("10000");
        assertThat(aujourdhuiDetail.banqueNom()).isEqualTo("EncBanqueA");
        assertThat(aujourdhuiDetail.marcheNumero()).as("ligne générale : pas de marché unique").isNull();

        var passe = ligneService.getCautionsDeLaLigne(idLigne, aujourdhui.minusDays(10));
        assertThat(passe.cautions()).extracting(c -> c.montant().intValue()).as("tri par date de prise").containsExactly(100, 200);
        assertThat(passe.cautions().stream().map(staport.finance.gBanque.LigneFonctionnelle.generalLignes.dtos.CautionDeLigneDto::montant)
                .reduce(BigDecimal.ZERO, BigDecimal::add)).isEqualByComparingTo(passe.encours());
        assertThat(passe.encours()).isEqualByComparingTo("300");
        assertThat(passe.cautions().get(0).marcheNumero()).startsWith("M1-");

        assertThatThrownBy(() -> ligneService.getCautionsDeLaLigne(idLigne, aujourdhui.plusDays(1)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("postérieure à aujourd'hui");
    }

    @Test
    @DisplayName("Détail d'une ligne spécifique : seules les cautions de son marché, à la date D ; la liste des spécifiques suit la date")
    void detailLigneSpecifique() throws Exception {
        long a = banque("EncBanqueA");
        long definitive = nature("CAUT_DEF", "Cautions Définitives");
        long m1 = marche(a, "M1");
        long m2 = marche(a, "M2");
        ligne(a, definitive, "10000", null);
        ligneSpecifique(m1, definitive, "5000");
        LocalDate aujourdhui = LocalDate.now();
        cautionSql(a, definitive, m1, "250", aujourdhui.minusDays(40), null);
        cautionSql(a, definitive, m1, "150", aujourdhui.minusDays(40), aujourdhui.minusDays(3));
        cautionSql(a, definitive, m2, "999", aujourdhui.minusDays(40), null);   // autre marché : consomme la ligne générale
        long idSpecifique = jdbc.queryForObject("SELECT id FROM ligne_fonctionnelle_specifique WHERE marche_id = ?", Long.class, m1);

        var detail = ligneSpecifiqueService.getCautionsDeLaLigne(idSpecifique, null);
        assertThat(detail.cautions()).extracting(c -> c.montant().intValue()).containsExactly(250);
        assertThat(detail.encours()).isEqualByComparingTo("250");
        assertThat(detail.solde()).isEqualByComparingTo("4750");
        assertThat(detail.marcheNumero()).startsWith("M1-");

        var passe = ligneSpecifiqueService.getCautionsDeLaLigne(idSpecifique, aujourdhui.minusDays(10));
        assertThat(passe.cautions()).extracting(c -> c.montant().intValue()).containsExactly(250, 150);
        assertThat(passe.encours()).isEqualByComparingTo("400");

        var criteres = new staport.finance.gBanque.LigneFonctionnelle.specifiqueLignes.dtos.LigneFonctionnelleSpecifiqueSearchCriteria(
                a, definitive, null, true, null, m1);
        var page = org.springframework.data.domain.PageRequest.of(0, 10);
        assertThat(ligneSpecifiqueService.getLignesFonctionnellesSpecifiques(criteres, page, null, false).getContent().get(0).encours())
                .isEqualByComparingTo("250");
        assertThat(ligneSpecifiqueService.getLignesFonctionnellesSpecifiques(criteres, page, aujourdhui.minusDays(10), false).getContent().get(0).encours())
                .isEqualByComparingTo("400");
        assertThatThrownBy(() -> ligneSpecifiqueService.getLignesFonctionnellesSpecifiques(criteres, page, aujourdhui.plusDays(1), false))
                .isInstanceOf(IllegalArgumentException.class);
        String libelle = "Encours des lignes au " + aujourdhui.minusDays(10).format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy"));
        assertThat(texte(ligneSpecifiqueService.exporter(criteres, aujourdhui.minusDays(10), false, FormatExport.PDF, null))).as("PDF à une date passée : mention datée").contains(libelle);
        assertThat(texte(ligneSpecifiqueService.exporter(criteres, null, false, FormatExport.PDF, null))).as("PDF sans date : pas de mention datée").doesNotContain("Encours des lignes au");
    }

    @Test
    @DisplayName("Une ligne qui n'est pas une ligne de caution n'a pas de détail de cautions")
    void detailRefuseePourUneNatureQuiNEstPasUneCaution() {
        long a = banque("EncBanqueA");
        long autre = nature("ESSAI_NON_CAUTION", "Essai non caution");
        long idLigne = ligne(a, autre, "1000", null);

        assertThatThrownBy(() -> ligneService.getCautionsDeLaLigne(idLigne, null))
                .isInstanceOf(staport.finance.gBanque.exception.customExceptions.ValidationException.class);
        assertThatThrownBy(() -> ligneService.getCautionsDeLaLigne(999_999_999L, null))
                .isInstanceOf(staport.finance.gBanque.exception.customExceptions.ResourceNotFoundException.class);
    }
}
