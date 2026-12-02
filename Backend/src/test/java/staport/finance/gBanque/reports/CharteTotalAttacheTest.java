package staport.finance.gBanque.reports;

import com.lowagie.text.Element;
import com.lowagie.text.PageSize;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfReader;
import com.lowagie.text.pdf.parser.PdfTextExtractor;
import org.junit.jupiter.api.Test;
import staport.finance.gBanque.reports.charte.Charte;
import staport.finance.gBanque.reports.service.StaportPdfReportService;

import static org.assertj.core.api.Assertions.assertThat;

/** Un total n'est jamais imprimé seul en haut d'une page : il garde la dernière ligne de données et les en-têtes. */
class CharteTotalAttacheTest {

    @Test
    void leTotalGardeLaDerniereLigneEtLesEntetesQuandIlChangeDePage() throws Exception {
        // Nombre de lignes encadrant la fin de la première page (le cas « corps qui remplit exactement la page » compris).
        for (int n = 20; n <= 30; n++) {
            final int lignes = n;
            byte[] pdf = new StaportPdfReportService().generateReport("t", PageSize.A4.rotate(), (doc, writer) -> {
                try {
                    doc.add(Charte.titre("Essai"));
                    PdfPTable table = Charte.tableau(new float[]{10, 20, 10});
                    table.setHeaderRows(1);
                    for (String h : new String[]{"Colonne A", "Colonne B", "Colonne C"}) {
                        table.addCell(Charte.entete(h, 8, Element.ALIGN_LEFT));
                    }
                    for (int i = 1; i <= lignes; i++) {
                        for (int j = 0; j < 3; j++) {
                            table.addCell(Charte.donnee("ligne " + i, Charte.police(8), Element.ALIGN_LEFT));
                        }
                    }
                    table.addCell(Charte.total("TOTAL GENERAL", Charte.gras(8), Element.ALIGN_LEFT, 3));
                    Charte.ajouterAvecTotal(doc, writer, table, 2);
                } catch (Exception e) {
                    throw new IllegalStateException(e);
                }
            });
            PdfReader reader = new PdfReader(pdf);
            String derniere = new PdfTextExtractor(reader).getTextFromPage(reader.getNumberOfPages());
            assertThat(derniere).as(lignes + " lignes").contains("TOTAL GENERAL").contains("ligne " + lignes);
            if (reader.getNumberOfPages() > 1) {
                assertThat(derniere).as(lignes + " lignes : en-têtes répétés").contains("Colonne A");
            }
            reader.close();
        }
    }
}
