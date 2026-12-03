package staport.finance.gBanque.marches;

import com.lowagie.text.pdf.PdfReader;
import com.lowagie.text.pdf.parser.PdfTextExtractor;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Sort;
import org.springframework.test.util.ReflectionTestUtils;
import staport.finance.gBanque.decomptes.entities.Decompte;
import staport.finance.gBanque.decomptes.repositories.DecompteRepository;
import staport.finance.gBanque.droitConstate.service.IDroitConstateService;
import staport.finance.gBanque.factoring.service.IFactoringService;
import staport.finance.gBanque.marches.entities.Marche;
import staport.finance.gBanque.marches.repositories.MarcheRepository;
import staport.finance.gBanque.marches.service.IMarcheService;
import staport.finance.gBanque.marches.service.MarcheDossierPdfService;
import staport.finance.gBanque.prefinancement.enums.Status;
import staport.finance.gBanque.prefinancement.services.IPrefinancementService;
import staport.finance.gBanque.reports.service.EtatParMarchePdfService;
import staport.finance.gBanque.reports.service.EtatParMarchePdfService.Ligne;
import staport.finance.gBanque.reports.service.StaportPdfReportService;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Dossier PDF d'un marché : une section par page, sections vides omises. */
class MarcheDossierPdfServiceTest {

    private final IMarcheService marcheService = mock(IMarcheService.class);
    private final IPrefinancementService prefinancements = mock(IPrefinancementService.class);
    private final IDroitConstateService droitsConstates = mock(IDroitConstateService.class);
    private final IFactoringService factorings = mock(IFactoringService.class);
    private final DecompteRepository decomptes = mock(DecompteRepository.class);
    private final MarcheRepository marcheRepository = mock(MarcheRepository.class);
    private final StaportPdfReportService report = new StaportPdfReportService();
    private final MarcheDossierPdfService service = new MarcheDossierPdfService(marcheService, prefinancements,
            droitsConstates, factorings, decomptes, marcheRepository, new EtatParMarchePdfService(), report);

    private static Marche marche() {
        Marche m = new Marche();
        ReflectionTestUtils.setField(m, "id", 7L);
        m.setNumero("04/2023/DRETLO");
        m.setNom("GUERCIF-NADOR");
        m.setMaitreDouvrage("DRETLO");
        m.setMontant(new BigDecimal("12500000.00"));
        m.setActif(true);
        return m;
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

    private void donnees(boolean prefi, boolean droits, boolean factoring, boolean decompte) {
        Marche m = marche();
        when(marcheService.findOrThrow(7L)).thenReturn(m);
        LocalDate d = LocalDate.of(2026, 3, 1);
        List<Ligne> une = List.of(new Ligne(m, "BMCI", true, new BigDecimal("100.00"), d, d, true));
        when(prefinancements.lignesEtatMarche(7L)).thenReturn(prefi ? une : List.of());
        when(droitsConstates.lignesEtatMarche(7L)).thenReturn(droits ? une : List.of());
        when(factorings.lignesEtatMarche(7L)).thenReturn(factoring ? une : List.of());
        Decompte dec = new Decompte(m, d, new BigDecimal("999.00"), "obs", d, d, Status.PAYE);
        dec.setLibelle("DECOMPTE 1");
        when(decomptes.findByMarcheId(eq(7L), any(Sort.class))).thenReturn(decompte ? List.of(dec) : List.of());
    }

    @Test
    void laFicheEtLesSectionsSEnchainentSansPageVide() throws Exception {
        donnees(true, true, true, true);

        byte[] pdf = service.exporterDossier(7L);
        java.nio.file.Files.createDirectories(java.nio.file.Path.of("target", "apercu"));
        java.nio.file.Files.write(java.nio.file.Path.of("target", "apercu", "dossier-marche.pdf"), pdf);
        List<String> pages = pages(pdf);

        assertThat(pages).as("sections à la suite, sans page par section").hasSizeLessThanOrEqualTo(2);
        String texte = String.join(" ", pages);
        assertThat(texte).contains("Dossier du marché 04/2023/DRETLO").contains("12 500 000,00 MAD").contains("Actif")
                .contains("DECOMPTE 1").contains("999,00").contains("TOTAL — 1 décompte(s)");
        assertThat(texte.indexOf("Préfinancements")).isLessThan(texte.indexOf("Droits constatés"));
        assertThat(texte.indexOf("Droits constatés")).isLessThan(texte.indexOf("Factoring"));
        assertThat(texte.indexOf("Factoring")).isLessThan(texte.indexOf("Décomptes"));
    }

    @Test
    void uneSectionSansDonneeEstOmise() throws Exception {
        donnees(false, true, false, false);

        String texte = String.join(" ", pages(service.exporterDossier(7L)));

        assertThat(texte).contains("Droits constatés").doesNotContain("Préfinancements").doesNotContain("Factoring")
                .doesNotContain("Décomptes");
    }

    @Test
    void lExportGlobalCommenceParLeSommaireEtChaqueDossierDemarreSurUneNouvellePage() throws Exception {
        donnees(true, false, false, true);
        Marche autre = new Marche();
        ReflectionTestUtils.setField(autre, "id", 8L);
        autre.setNumero("20/2025/AREPGON");
        autre.setNom("ASSAZAG");
        autre.setMontant(new BigDecimal("500.00"));
        autre.setActif(true);
        when(prefinancements.lignesEtatMarche(8L)).thenReturn(List.of());
        when(droitsConstates.lignesEtatMarche(8L)).thenReturn(List.of());
        when(factorings.lignesEtatMarche(8L)).thenReturn(List.of());
        when(decomptes.findByMarcheId(eq(8L), any(Sort.class))).thenReturn(List.of());
        when(marcheRepository.findAll(any(org.springframework.data.jpa.domain.Specification.class), any(Sort.class)))
                .thenReturn(List.of(marche(), autre));

        byte[] pdf = service.exporterDossiersMarchesActifs();
        java.nio.file.Files.createDirectories(java.nio.file.Path.of("target", "apercu"));
        java.nio.file.Files.write(java.nio.file.Path.of("target", "apercu", "dossiers-marches-actifs.pdf"), pdf);
        List<String> pages = pages(pdf);

        // sommaire, puis un dossier par page (fiche et sections à la suite)
        assertThat(pages).hasSize(3);
        assertThat(pages.get(0)).contains("Sommaire — marchés actifs").contains("2 marché(s)")
                .contains("04/2023/DRETLO").contains("20/2025/AREPGON").contains("Reste préfinancement")
                .contains("TOTAL — 2 marché(s)").contains("déblocages - remboursements")
                .contains("Reste à encaisser").contains("montant du marché - décomptes encaissés")
                // 12 500 000 - 999 (décompte payé) et 500 - 0 ; total 12 499 501 + 500
                .contains("12 499 001,00").contains("500,00").contains("12 499 501,00");
        assertThat(pages.get(1)).contains("Dossier du marché 04/2023/DRETLO").contains("Préfinancements").contains("Décomptes");
        assertThat(pages.get(2)).contains("Dossier du marché 20/2025/AREPGON").contains("ASSAZAG");
    }
}
