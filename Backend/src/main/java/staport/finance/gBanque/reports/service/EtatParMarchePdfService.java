package staport.finance.gBanque.reports.service;

import com.lowagie.text.Document;
import com.lowagie.text.DocumentException;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.FontFactory;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.Rectangle;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import org.springframework.stereotype.Service;
import staport.finance.gBanque.marches.entities.Marche;
import staport.finance.gBanque.reports.utils.MontantFormatter;

import java.awt.Color;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Export PDF « état par marché » commun aux modules Préfinancement, Droits constatés et Factoring.
 *
 * <p>Un chapitre par marché (ordre du numéro de marché) : le titre du marché et l'en-tête des colonnes
 * sont répétés à chaque changement de page, les opérations sont triées par date de valeur croissante
 * (un déblocage avant un remboursement à date égale) et une ligne de totaux (somme débit, somme
 * crédit, reste à payer) clôt le chapitre, tous statuts confondus. Un petit marché n'est jamais coupé
 * entre deux pages, et la ligne de totaux n'est jamais isolée de la dernière opération.
 */
@Service
public class EtatParMarchePdfService {

    /**
     * Opération à imprimer, indépendante du module d'origine. {@code deblocage} vaut {@code true} pour un
     * déblocage (colonne Crédit), {@code false} pour un remboursement (colonne Débit).
     */
    public record Ligne(Marche marche, String banque, boolean deblocage, BigDecimal montant,
                        LocalDate dateValeur, LocalDate dateEmission, boolean paye) {
    }

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final String VIDE = "—";
    private static final int NB_COLONNES = 7;
    /** Nombre maximal d'opérations d'un marché imprimé d'un seul tenant sur une page A4 paysage. */
    private static final int MAX_LIGNES_INSECABLE = 16;
    /** Opérations d'un grand marché maintenues avec la ligne de totaux. */
    private static final int DERNIERES_LIGNES = 3;

    private static final Color BLEU = Color.decode("#2563eb");
    private static final Color BLEU_CLAIR = Color.decode("#dbeafe");
    private static final Color BLEU_FONCE = Color.decode("#1e3a8a");
    private static final Color GRIS_BORDURE = Color.decode("#d1d5db");
    private static final Color GRIS_TEXTE = Color.decode("#6b7280");
    private static final Color ZEBRA = Color.decode("#f8fafc");
    private static final Color ROUGE = Color.decode("#dc2626");
    private static final Color VERT = Color.decode("#16a34a");
    private static final Color ORANGE = Color.decode("#ea580c");

    private static final Font F_TITRE = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 13, Color.BLACK);
    private static final Font F_SOUS_TITRE = FontFactory.getFont(FontFactory.HELVETICA, 8, Color.decode("#374151"));
    private static final Font F_MARCHE = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 11, BLEU_FONCE);
    private static final Font F_ENTETE = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 8, Color.WHITE);
    private static final Font F_CELLULE = FontFactory.getFont(FontFactory.HELVETICA, 8, Color.BLACK);
    private static final Font F_VIDE = FontFactory.getFont(FontFactory.HELVETICA, 8, GRIS_TEXTE);
    private static final Font F_DEBIT = FontFactory.getFont(FontFactory.HELVETICA, 8, ROUGE);
    private static final Font F_CREDIT = FontFactory.getFont(FontFactory.HELVETICA, 8, VERT);
    private static final Font F_TOTAL = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 8, BLEU_FONCE);
    private static final Font F_TOTAL_DEBIT = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 8, ROUGE);
    private static final Font F_TOTAL_CREDIT = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 8, VERT);
    private static final Font F_PAYE = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 8, VERT);
    private static final Font F_PREVU = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 8, ORANGE);

    private static final String[] ENTETES =
            {"Banque", "Type", "Débit (MAD)", "Crédit (MAD)", "Date valeur", "Date émission", "Statut"};
    private static final float[] LARGEURS = {18, 14, 15, 15, 13, 13, 12};

    private static final Comparator<Ligne> ORDRE_OPERATIONS = Comparator
            .comparing(Ligne::dateValeur, Comparator.nullsLast(Comparator.naturalOrder()))
            .thenComparing(Ligne::dateEmission, Comparator.nullsLast(Comparator.naturalOrder()))
            .thenComparing(l -> !l.deblocage());

    private final StaportPdfReportService reportService;

    public EtatParMarchePdfService(StaportPdfReportService reportService) {
        this.reportService = reportService;
    }

    /**
     * @param titre   titre du document
     * @param filtres libellés des filtres appliqués (vide pour l'export global)
     * @param lignes  opérations à imprimer ; celles sans marché sont ignorées
     */
    public byte[] generer(String titre, List<String> filtres, List<Ligne> lignes) {
        List<List<Ligne>> chapitres = chapitres(lignes);
        int nbLignes = chapitres.stream().mapToInt(List::size).sum();

        try {
            return reportService.generateReport(titre, PageSize.A4.rotate(), (doc, writer) -> {
                try {
                    Paragraph titrePara = new Paragraph(titre, F_TITRE);
                    titrePara.setAlignment(Element.ALIGN_CENTER);
                    doc.add(titrePara);

                    List<String> infos = new ArrayList<>();
                    infos.add("Exporté le " + LocalDate.now().format(DATE_FMT));
                    infos.add(chapitres.size() + " marché(s)");
                    infos.add(nbLignes + " opération(s)");
                    if (!filtres.isEmpty()) {
                        infos.add("Filtres : " + String.join(" | ", filtres));
                    }
                    Paragraph sousTitre = new Paragraph(String.join("  •  ", infos), F_SOUS_TITRE);
                    sousTitre.setAlignment(Element.ALIGN_CENTER);
                    sousTitre.setSpacingAfter(6f);
                    doc.add(sousTitre);

                    if (chapitres.isEmpty()) {
                        Paragraph vide = new Paragraph("Aucune opération à afficher.", F_SOUS_TITRE);
                        vide.setAlignment(Element.ALIGN_CENTER);
                        vide.setSpacingBefore(20f);
                        doc.add(vide);
                        return;
                    }
                    for (List<Ligne> chapitre : chapitres) {
                        ajouterMarche(doc, writer, chapitre);
                    }
                } catch (DocumentException e) {
                    throw new RuntimeException("Erreur de génération du contenu PDF « état par marché »", e);
                }
            });
        } catch (DocumentException e) {
            throw new RuntimeException("Erreur de génération du PDF « état par marché »", e);
        }
    }

    /**
     * Écrit, dans un document déjà ouvert, un chapitre par marché présent dans {@code lignes} (sans titre
     * ni en-tête de document) : utilisé pour composer des documents à sections, comme le dossier d'un marché.
     */
    public void ecrire(Document doc, PdfWriter writer, List<Ligne> lignes) throws DocumentException {
        for (List<Ligne> chapitre : chapitres(lignes)) {
            ajouterMarche(doc, writer, chapitre);
        }
    }

    private static List<List<Ligne>> chapitres(List<Ligne> lignes) {
        Map<Long, List<Ligne>> parMarche = lignes.stream()
                .filter(l -> l.marche() != null)
                .collect(Collectors.groupingBy(l -> l.marche().getId(), LinkedHashMap::new, Collectors.toList()));
        return parMarche.values().stream()
                .sorted(Comparator.comparing(c -> c.get(0).marche().getNumero(),
                        Comparator.nullsLast(Comparator.naturalOrder())))
                .toList();
    }

    private void ajouterMarche(Document doc, PdfWriter writer, List<Ligne> operations) throws DocumentException {
        Marche marche = operations.get(0).marche();
        List<Ligne> triees = operations.stream().sorted(ORDRE_OPERATIONS).toList();
        BigDecimal sommeCredit = somme(triees, true);
        BigDecimal sommeDebit = somme(triees, false);

        if (triees.size() <= MAX_LIGNES_INSECABLE) {
            doc.add(tableau(marche, triees, 0, true, sommeDebit, sommeCredit));
            return;
        }
        // Grand marché : le corps s'étale sur plusieurs pages (en-têtes répétés) mais les dernières
        // opérations et les totaux restent groupés ; si ce bloc final ne tient pas sous le corps, il passe
        // à la page suivante avec ses propres en-têtes.
        int coupure = triees.size() - DERNIERES_LIGNES;
        doc.add(tableau(marche, triees.subList(0, coupure), 0, true, null, null));
        PdfPTable fin = tableau(marche, triees.subList(coupure, triees.size()), coupure, false, sommeDebit, sommeCredit);
        fin.setTotalWidth(doc.right() - doc.left());
        fin.setLockedWidth(true);
        float disponible = writer.getVerticalPosition(true) - doc.bottom();
        if (fin.getTotalHeight() > disponible) {
            doc.newPage();
            fin = tableau(marche, triees.subList(coupure, triees.size()), coupure, true, sommeDebit, sommeCredit);
        }
        doc.add(fin);
    }

    private static BigDecimal somme(List<Ligne> lignes, boolean deblocage) {
        return lignes.stream().filter(l -> l.deblocage() == deblocage)
                .map(l -> l.montant() == null ? BigDecimal.ZERO : l.montant())
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /**
     * @param entetes {@code true} pour imprimer le titre du marché et l'en-tête des colonnes (répétés
     *                à chaque page) ; {@code false} pour la suite directe d'un tableau déjà imprimé
     * @param decalage rang de la première opération dans le marché, pour la continuité des rayures
     * @param sommeDebit {@code null} tant que le tableau n'est pas le dernier du marché (pas de totaux)
     */
    private static PdfPTable tableau(Marche marche, List<Ligne> operations, int decalage, boolean entetes,
                                     BigDecimal sommeDebit, BigDecimal sommeCredit) throws DocumentException {
        PdfPTable table = new PdfPTable(LARGEURS);
        table.setWidthPercentage(100);
        table.setSpacingBefore(entetes ? 10f : 0f);
        table.setSplitLate(false);
        table.setKeepTogether(operations.size() <= MAX_LIGNES_INSECABLE || sommeDebit != null);

        if (entetes) {
            table.setHeaderRows(2);
            PdfPCell titreMarche = new PdfPCell(
                    new Phrase("Marché " + marche.getNumero() + " — " + marche.getNom(), F_MARCHE));
            titreMarche.setColspan(NB_COLONNES);
            titreMarche.setBorder(Rectangle.NO_BORDER);
            titreMarche.setPaddingLeft(0f);
            titreMarche.setPaddingBottom(4f);
            table.addCell(titreMarche);

            for (int i = 0; i < ENTETES.length; i++) {
                PdfPCell c = new PdfPCell(new Phrase(ENTETES[i], F_ENTETE));
                c.setBackgroundColor(BLEU);
                c.setBorderColor(BLEU);
                c.setPadding(4f);
                c.setHorizontalAlignment(i == 2 || i == 3 ? Element.ALIGN_RIGHT : i >= 4 ? Element.ALIGN_CENTER : Element.ALIGN_LEFT);
                table.addCell(c);
            }
        }

        for (int i = 0; i < operations.size(); i++) {
            Ligne l = operations.get(i);
            BigDecimal montant = l.montant() == null ? BigDecimal.ZERO : l.montant();
            Color fond = (decalage + i) % 2 == 0 ? Color.WHITE : ZEBRA;
            table.addCell(cellule(l.banque(), F_CELLULE, fond, Element.ALIGN_LEFT));
            table.addCell(cellule(l.deblocage() ? "Déblocage" : "Remboursement", F_CELLULE, fond, Element.ALIGN_LEFT));
            table.addCell(cellule(l.deblocage() ? null : MontantFormatter.format(montant), F_DEBIT, fond, Element.ALIGN_RIGHT));
            table.addCell(cellule(l.deblocage() ? MontantFormatter.format(montant) : null, F_CREDIT, fond, Element.ALIGN_RIGHT));
            table.addCell(cellule(l.dateValeur() == null ? null : l.dateValeur().format(DATE_FMT), F_CELLULE, fond, Element.ALIGN_CENTER));
            table.addCell(cellule(l.dateEmission() == null ? null : l.dateEmission().format(DATE_FMT), F_CELLULE, fond, Element.ALIGN_CENTER));
            table.addCell(cellule(l.paye() ? "PAYÉ" : "PRÉVU", l.paye() ? F_PAYE : F_PREVU, fond, Element.ALIGN_CENTER));
        }

        if (sommeDebit != null) {
            table.addCell(totaux("Totaux du marché", 2, F_TOTAL, Element.ALIGN_LEFT));
            table.addCell(totaux(MontantFormatter.format(sommeDebit), 1, F_TOTAL_DEBIT, Element.ALIGN_RIGHT));
            table.addCell(totaux(MontantFormatter.format(sommeCredit), 1, F_TOTAL_CREDIT, Element.ALIGN_RIGHT));
            table.addCell(totaux("Reste à payer : " + MontantFormatter.format(sommeCredit.subtract(sommeDebit)) + " MAD",
                    3, F_TOTAL, Element.ALIGN_CENTER));
        }
        return table;
    }

    private static PdfPCell cellule(String texte, Font police, Color fond, int alignement) {
        boolean vide = texte == null;
        PdfPCell cell = new PdfPCell(new Phrase(vide ? VIDE : texte, vide ? F_VIDE : police));
        cell.setBackgroundColor(fond);
        cell.setBorderColor(GRIS_BORDURE);
        cell.setBorderWidth(0.5f);
        cell.setPadding(4f);
        cell.setHorizontalAlignment(alignement);
        cell.setVerticalAlignment(Element.ALIGN_MIDDLE);
        cell.setNoWrap(true);
        return cell;
    }

    private static PdfPCell totaux(String texte, int colspan, Font police, int alignement) {
        PdfPCell cell = new PdfPCell(new Phrase(texte, police));
        cell.setColspan(colspan);
        cell.setBackgroundColor(BLEU_CLAIR);
        cell.setBorderColor(GRIS_BORDURE);
        cell.setBorderWidth(0.5f);
        cell.setPadding(5f);
        cell.setHorizontalAlignment(alignement);
        cell.setVerticalAlignment(Element.ALIGN_MIDDLE);
        return cell;
    }
}
