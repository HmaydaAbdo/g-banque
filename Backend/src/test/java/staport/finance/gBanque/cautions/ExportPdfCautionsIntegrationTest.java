package staport.finance.gBanque.cautions;

import com.lowagie.text.pdf.PdfReader;
import com.lowagie.text.pdf.parser.PdfTextExtractor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import staport.finance.gBanque.AbstractIntegrationTest;
import staport.finance.gBanque.cautions.dtos.request.CautionSearchCriteria;
import staport.finance.gBanque.cautions.services.ICautionService;

import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Export PDF des cautions sur PostgreSQL réel : synthèse « où diriger une nouvelle demande », une section par banque,
 * un tableau par nature avec son total, et la disponibilité de la ligne fonctionnelle active.
 */
class ExportPdfCautionsIntegrationTest extends AbstractIntegrationTest {

    private static final AtomicLong UNICITE = new AtomicLong(900_000);

    @Autowired private ICautionService cautionService;
    @Autowired private JdbcTemplate jdbc;

    @BeforeEach
    void nettoyer() {
        jdbc.update("DELETE FROM commission WHERE caution_id IS NOT NULL");
        jdbc.update("DELETE FROM cautions");
        jdbc.update("DELETE FROM ligne_fonctionnelle WHERE banque_id IN (SELECT id FROM banque WHERE nom IN ('BanqueAlpha', 'BanqueBeta'))");
        jdbc.update("DELETE FROM nature_ligne_fonctionnelle WHERE code LIKE 'EXP%'");
        jdbc.update("DELETE FROM banque WHERE nom IN ('BanqueAlpha', 'BanqueBeta')");
    }

    private long banque(String nom) {
        long n = UNICITE.incrementAndGet();
        return jdbc.queryForObject("INSERT INTO banque (date_creation, date_modification, numero_compte, agence, nom, address, devise, "
                + "logo_data) VALUES (CURRENT_DATE, CURRENT_DATE, 'EX" + n + "', 'Agence', '" + nom + "', 'Adresse', 'MAD', "
                + "decode('00', 'hex')) RETURNING id", Long.class);
    }

    private long nature(String label) {
        long n = UNICITE.incrementAndGet();
        return jdbc.queryForObject("INSERT INTO nature_ligne_fonctionnelle (date_creation, date_modification, code, portee, description, label) "
                + "VALUES (CURRENT_DATE, CURRENT_DATE, 'EXP" + n + "', 'GENERALE', '" + label + "', '" + label + "') RETURNING id", Long.class);
    }

    private void ligne(long banque, long nature, String plafond) {
        jdbc.update("INSERT INTO ligne_fonctionnelle (banque_id, nature_ligne_id, actif, date_depart, date_fin, taux, plafond, "
                + "date_creation, date_modification) VALUES (" + banque + ", " + nature + ", true, DATE '2026-01-01', DATE '2027-12-31', "
                + "1.25, " + plafond + ", now(), now())");
    }

    private void caution(long banque, long nature, String montant) {
        jdbc.update("INSERT INTO cautions (created_at, updated_at, date_de_prise, montant, taux, banque_id, nature_id, designation, "
                + "numero_caution, organisme, actif) VALUES (CURRENT_DATE, CURRENT_DATE, DATE '2026-03-10', " + montant + ", 1.2, " + banque
                + ", " + nature + ", 'Test', 'EXC" + UNICITE.incrementAndGet() + "', 'Organisme', true)");
    }

    private String texte(byte[] pdf) throws Exception {
        PdfReader reader = new PdfReader(pdf);
        PdfTextExtractor extracteur = new PdfTextExtractor(reader);
        StringBuilder sb = new StringBuilder();
        for (int page = 1; page <= reader.getNumberOfPages(); page++) {
            sb.append(extracteur.getTextFromPage(page)).append('\n');
        }
        return sb.toString();
    }

    @Test
    @DisplayName("Plusieurs banques : synthèse d'orientation, section par banque, tableau par nature avec total et disponibilité, sans mention MAD")
    void exportMultiBanques() throws Exception {
        long alpha = banque("BanqueAlpha");
        long beta = banque("BanqueBeta");
        long definitive = nature("NatureDefinitive");
        long provisoire = nature("NatureProvisoire");
        ligne(alpha, definitive, "5000000");
        ligne(beta, definitive, "3000000");
        caution(alpha, definitive, "100000");
        caution(alpha, definitive, "200000");
        caution(alpha, provisoire, "50000");
        caution(beta, definitive, "70000");

        byte[] pdf = cautionService.exporterPdf(new CautionSearchCriteria(null, null, null, null, null, null, null, null, null, null, null), null);
        String texte = texte(pdf);

        assertThat(texte).contains("Où diriger une nouvelle demande de caution");
        assertThat(texte).contains("BanqueAlpha").contains("BanqueBeta");
        assertThat(texte).contains("NatureDefinitive").contains("NatureProvisoire");
        assertThat(texte).contains("4 caution(s) active(s)");
        assertThat(texte).contains("TOTAL — 2 caution(s)");     // Alpha / définitive
        assertThat(texte).contains("Ligne fonctionnelle active");
        assertThat(texte).contains("aucune ligne active pour cette banque et cette nature");   // Alpha / provisoire
        assertThat(texte).doesNotContain("MAD");
    }

    @Test
    @DisplayName("Le N° d'appel d'offres figure dans une colonne « N° AO » (« — » quand la caution n'en porte pas)")
    void exportNumeroAppelOffres() throws Exception {
        long alpha = banque("BanqueAlpha");
        long provisoire = nature("NatureProvisoire");
        ligne(alpha, provisoire, "5000000");
        jdbc.update("INSERT INTO cautions (created_at, updated_at, date_de_prise, montant, taux, banque_id, nature_id, designation, "
                + "numero_caution, organisme, actif, numero_appel_offres) VALUES (CURRENT_DATE, CURRENT_DATE, DATE '2026-03-10', 80000, 1.2, "
                + alpha + ", " + provisoire + ", 'Test', 'EXC" + UNICITE.incrementAndGet() + "', 'Organisme', true, 'AO-777')");
        caution(alpha, provisoire, "50000");

        String texte = texte(cautionService.exporterPdf(new CautionSearchCriteria(null, null, null, null, null, null, null, null, null, null, null), null));

        assertThat(texte).contains("N° AO").contains("AO-777");
    }

    @Test
    @DisplayName("Seules les cautions actives figurent dans les tableaux et dans les totaux")
    void exportCautionsActivesSeulement() throws Exception {
        long alpha = banque("BanqueAlpha");
        long definitive = nature("NatureDefinitive");
        ligne(alpha, definitive, "5000000");
        caution(alpha, definitive, "100000");
        caution(alpha, definitive, "300000");
        jdbc.update("INSERT INTO cautions (created_at, updated_at, date_de_prise, date_de_main_levee, montant, taux, banque_id, nature_id, "
                + "designation, numero_caution, organisme, actif) VALUES (CURRENT_DATE, CURRENT_DATE, DATE '2026-01-10', DATE '2026-02-10', 999000, 1.2, "
                + alpha + ", " + definitive + ", 'Cloturee', 'CLOTUREE1', 'Organisme', false)");

        String texte = texte(cautionService.exporterPdf(
                new CautionSearchCriteria(null, null, null, null, null, null, null, null, null, null, null), null));

        assertThat(texte).contains("2 caution(s) active(s)").contains("TOTAL — 2 caution(s)");
        assertThat(texte).doesNotContain("CLOTUREE1").doesNotContain("INACTIVE");
    }

    @Test
    @DisplayName("Une seule banque : aucune page vide, les cautions suivent directement la synthèse (avec ou sans ligne active)")
    void exportUneBanque_pasDePageVide() throws Exception {
        long alpha = banque("BanqueAlpha");
        long beta = banque("BanqueBeta");
        long definitive = nature("NatureDefinitive");
        ligne(beta, definitive, "3000000");          // Alpha n'a aucune ligne active : pas de synthèse pour elle
        caution(alpha, definitive, "100000");
        caution(beta, definitive, "40000");

        for (long banque : new long[] {alpha, beta}) {
            byte[] pdf = cautionService.exporterPdf(
                    new CautionSearchCriteria(null, banque, null, null, null, null, null, null, null, null, null), null);
            PdfReader reader = new PdfReader(pdf);
            assertThat(reader.getNumberOfPages()).isEqualTo(1);
            assertThat(new PdfTextExtractor(reader).getTextFromPage(1)).contains("TOTAL — 1 caution(s)");
        }
    }

    @Test
    @DisplayName("Filtre banque : la synthèse ne présente que la banque filtrée")
    void exportFiltreBanque() throws Exception {
        long alpha = banque("BanqueAlpha");
        long beta = banque("BanqueBeta");
        long definitive = nature("NatureDefinitive");
        ligne(alpha, definitive, "5000000");
        ligne(beta, definitive, "3000000");
        caution(alpha, definitive, "100000");
        caution(beta, definitive, "40000");

        byte[] pdf = cautionService.exporterPdf(
                new CautionSearchCriteria(null, beta, null, null, null, null, null, null, null, null, null), null);

        assertThat(texte(pdf)).contains("BanqueBeta").doesNotContain("BanqueAlpha");
    }
}
