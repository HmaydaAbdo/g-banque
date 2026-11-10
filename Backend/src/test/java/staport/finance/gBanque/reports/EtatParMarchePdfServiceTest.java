package staport.finance.gBanque.reports;

import com.lowagie.text.pdf.PdfReader;
import com.lowagie.text.pdf.parser.PdfTextExtractor;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import staport.finance.gBanque.marches.entities.Marche;
import staport.finance.gBanque.reports.service.EtatParMarchePdfService;
import staport.finance.gBanque.reports.service.EtatParMarchePdfService.Ligne;
import staport.finance.gBanque.reports.service.StaportPdfReportService;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Garde-fous de l'export PDF « état par marché » (Préfinancement, Droits constatés, Factoring). */
class EtatParMarchePdfServiceTest {

    private final EtatParMarchePdfService service = new EtatParMarchePdfService(new StaportPdfReportService());

    private static Marche marche(long id, String numero, String nom) {
        Marche m = new Marche();
        ReflectionTestUtils.setField(m, "id", id);
        m.setNumero(numero);
        m.setNom(nom);
        return m;
    }

    private static Ligne ligne(Marche m, boolean deblocage, String montant, LocalDate valeur) {
        return new Ligne(m, "BMCI", deblocage, new BigDecimal(montant), valeur, valeur, true);
    }

    private static List<String> pages(byte[] pdf) throws Exception {
        PdfReader reader = new PdfReader(pdf);
        PdfTextExtractor extractor = new PdfTextExtractor(reader);
        List<String> pages = new ArrayList<>();
        for (int i = 1; i <= reader.getNumberOfPages(); i++) {
            pages.add(extractor.getTextFromPage(i));
        }
        return pages;
    }

    private static String texte(byte[] pdf) throws Exception {
        return String.join("\n", pages(pdf));
    }

    private static int occurrences(String texte, String motif) {
        int n = 0;
        for (int i = texte.indexOf(motif); i >= 0; i = texte.indexOf(motif, i + 1)) {
            n++;
        }
        return n;
    }

    @Test
    void chaqueOperationApparaitUneSeuleFoisEtLesTotauxSontParMarche() throws Exception {
        Marche a = marche(1, "04/2023/DRETLO", "GUERCIF-NADOR");
        Marche b = marche(2, "20/2025/AREPGON", "ASSAZAG");
        byte[] pdf = service.generer("État global des Factorings", List.of(), List.of(
                ligne(b, false, "430847.78", LocalDate.of(2025, 12, 31)),
                ligne(a, true, "7387315.67", LocalDate.of(2024, 5, 7)),
                ligne(b, true, "4470000.00", LocalDate.of(2025, 12, 3)),
                ligne(a, false, "6363999.56", LocalDate.of(2024, 7, 19))));

        String texte = texte(pdf);
        assertThat(occurrences(texte, "7 387 315,67")).isEqualTo(2); // ligne + somme crédit
        assertThat(occurrences(texte, "430 847,78")).isEqualTo(2);   // ligne + somme débit
        assertThat(occurrences(texte, "Marché 04/2023/DRETLO — GUERCIF-NADOR")).isEqualTo(1);
        assertThat(texte).contains("Reste à payer : 1 023 316,11 MAD");
        assertThat(texte).contains("Reste à payer : 4 039 152,22 MAD");
        assertThat(texte.indexOf("GUERCIF-NADOR")).isLessThan(texte.indexOf("ASSAZAG"));
    }

    @Test
    void lesOperationsSontTrieesParDateDeValeurPuisDeblocageAvantRemboursement() throws Exception {
        Marche a = marche(1, "M1", "TRI");
        byte[] pdf = service.generer("t", List.of(), List.of(
                ligne(a, false, "111.00", LocalDate.of(2025, 2, 1)),
                ligne(a, true, "222.00", LocalDate.of(2025, 2, 1)),
                ligne(a, true, "333.00", LocalDate.of(2025, 1, 1))));

        String texte = texte(pdf);
        assertThat(texte.indexOf("333,00")).isLessThan(texte.indexOf("222,00"));
        assertThat(texte.indexOf("222,00")).isLessThan(texte.indexOf("111,00"));
    }

    @Test
    void unGrandMarcheRepeteSonTitreEtGardeSesTotauxAvecLesDernieresOperations() throws Exception {
        Marche grand = marche(1, "04/2023/DRETLO", "GUERCIF-NADOR");
        List<Ligne> lignes = new ArrayList<>();
        for (int i = 0; i < 90; i++) {
            lignes.add(ligne(grand, i % 2 == 0, "1000.00", LocalDate.of(2024, 1, 1).plusDays(i)));
        }
        byte[] pdf = service.generer("État global des Factorings", List.of(), lignes);

        List<String> pages = pages(pdf);
        assertThat(pages.size()).isGreaterThan(2);
        for (String page : pages) {
            assertThat(page).contains("Marché 04/2023/DRETLO — GUERCIF-NADOR");
            assertThat(page).contains("Date valeur");
        }
        String derniere = pages.get(pages.size() - 1);
        assertThat(derniere).contains("Totaux du marché");
        assertThat(derniere).contains("Reste à payer : 0,00 MAD");
        assertThat(occurrences(String.join("\n", pages), "Totaux du marché")).isEqualTo(1);
        Files.write(Path.of("target", "etat-par-marche-grand-marche.pdf"), pdf);
    }

    @Test
    void lesFiltresEtLeNombreDOperationsFigurentEnSousTitre() throws Exception {
        Marche a = marche(1, "M1", "UN");
        byte[] pdf = service.generer("État des Droits Constatés — filtres appliqués",
                List.of("Banque : BMCI", "Statut : Payé"), List.of(ligne(a, true, "10.00", LocalDate.of(2025, 1, 1))));

        String texte = texte(pdf);
        assertThat(texte).contains("1 marché(s)").contains("1 opération(s)").contains("Filtres : Banque : BMCI | Statut : Payé");
    }

    @Test
    void sansOperationLeDocumentLeDit() throws Exception {
        String texte = texte(service.generer("t", List.of(), List.of()));
        assertThat(texte).contains("Aucune opération à afficher.");
    }
}
