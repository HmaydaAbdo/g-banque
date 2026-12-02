package staport.finance.gBanque.reports.service;

import com.lowagie.text.Document;
import com.lowagie.text.DocumentException;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import org.springframework.stereotype.Service;
import staport.finance.gBanque.marches.entities.Marche;
import staport.finance.gBanque.reports.charte.Charte;
import staport.finance.gBanque.reports.charte.Charte.Ton;
import staport.finance.gBanque.reports.utils.MontantFormatter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Chapitres PDF « état par marché » des préfinancements, droits constatés et factorings, insérés dans le
 * dossier PDF d'un marché.
 *
 * <p>Un chapitre par marché (ordre du numéro de marché) : l'en-tête des colonnes est répété à chaque
 * changement de page, les opérations sont triées par date de valeur croissante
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
    /** Nombre maximal d'opérations d'un marché imprimé d'un seul tenant sur une page A4 paysage. */
    private static final int MAX_LIGNES_INSECABLE = 16;
    /** Opérations d'un grand marché maintenues avec la ligne de totaux. */
    private static final int DERNIERES_LIGNES = 3;

    private static final float TAILLE = 8f;
    private static final Font F_CELLULE = Charte.police(TAILLE);
    private static final Font F_CREDIT = Charte.police(TAILLE, false, Ton.VERT);
    private static final Font F_DEBIT = Charte.police(TAILLE, false, Ton.ROUGE);
    private static final Font F_PAYE = Charte.police(TAILLE, true, Ton.VERT);
    private static final Font F_PREVU = Charte.police(TAILLE, true, Ton.ROUGE);
    private static final Font F_TOTAL = Charte.gras(TAILLE);

    private static final String[] ENTETES =
            {"Banque", "Type", "Débit (MAD)", "Crédit (MAD)", "Date valeur", "Date émission", "Statut"};
    private static final float[] LARGEURS = {18, 14, 15, 15, 13, 13, 12};

    private static final Comparator<Ligne> ORDRE_OPERATIONS = Comparator
            .comparing(Ligne::dateValeur, Comparator.nullsLast(Comparator.naturalOrder()))
            .thenComparing(Ligne::dateEmission, Comparator.nullsLast(Comparator.naturalOrder()))
            .thenComparing(l -> !l.deblocage());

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
        List<Ligne> triees = operations.stream().sorted(ORDRE_OPERATIONS).toList();
        BigDecimal sommeCredit = somme(triees, true);
        BigDecimal sommeDebit = somme(triees, false);

        if (triees.size() <= MAX_LIGNES_INSECABLE) {
            doc.add(tableau(triees, true, sommeDebit, sommeCredit));
            return;
        }
        // Grand marché : le corps s'étale sur plusieurs pages (en-têtes répétés) mais les dernières
        // opérations et les totaux restent groupés ; si ce bloc final ne tient pas sous le corps, il passe
        // à la page suivante avec ses propres en-têtes.
        int coupure = triees.size() - DERNIERES_LIGNES;
        doc.add(tableau(triees.subList(0, coupure), true, null, null));
        PdfPTable fin = tableau(triees.subList(coupure, triees.size()), false, sommeDebit, sommeCredit);
        fin.setTotalWidth(doc.right() - doc.left());
        fin.setLockedWidth(true);
        float disponible = writer.getVerticalPosition(true) - doc.bottom();
        if (fin.getTotalHeight() > disponible) {
            doc.newPage();
            fin = tableau(triees.subList(coupure, triees.size()), true, sommeDebit, sommeCredit);
        }
        doc.add(fin);
    }

    private static BigDecimal somme(List<Ligne> lignes, boolean deblocage) {
        return lignes.stream().filter(l -> l.deblocage() == deblocage)
                .map(l -> l.montant() == null ? BigDecimal.ZERO : l.montant())
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /**
     * @param entetes {@code true} pour imprimer l'en-tête des colonnes (répété à chaque page) ; {@code false} pour la suite directe d'un tableau déjà imprimé
     * @param sommeDebit {@code null} tant que le tableau n'est pas le dernier du marché (pas de totaux)
     */
    private static PdfPTable tableau(List<Ligne> operations, boolean entetes,
                                     BigDecimal sommeDebit, BigDecimal sommeCredit) throws DocumentException {
        PdfPTable table = new PdfPTable(LARGEURS);
        table.setWidthPercentage(100);
        table.setSpacingBefore(entetes ? 10f : 0f);
        table.setSplitLate(false);
        table.setKeepTogether(operations.size() <= MAX_LIGNES_INSECABLE || sommeDebit != null);

        if (entetes) {
            table.setHeaderRows(1);
            for (int i = 0; i < ENTETES.length; i++) {
                table.addCell(Charte.entete(ENTETES[i], TAILLE,
                        i == 2 || i == 3 ? Element.ALIGN_RIGHT : i >= 4 ? Element.ALIGN_CENTER : Element.ALIGN_LEFT));
            }
        }

        for (Ligne l : operations) {
            BigDecimal montant = l.montant() == null ? BigDecimal.ZERO : l.montant();
            table.addCell(cellule(l.banque(), F_CELLULE, Element.ALIGN_LEFT));
            table.addCell(cellule(l.deblocage() ? "Déblocage" : "Remboursement", F_CELLULE, Element.ALIGN_LEFT));
            table.addCell(cellule(l.deblocage() ? null : MontantFormatter.format(montant), F_DEBIT, Element.ALIGN_RIGHT));
            table.addCell(cellule(l.deblocage() ? MontantFormatter.format(montant) : null, F_CREDIT, Element.ALIGN_RIGHT));
            table.addCell(cellule(l.dateValeur() == null ? null : l.dateValeur().format(DATE_FMT), F_CELLULE, Element.ALIGN_CENTER));
            table.addCell(cellule(l.dateEmission() == null ? null : l.dateEmission().format(DATE_FMT), F_CELLULE, Element.ALIGN_CENTER));
            table.addCell(cellule(l.paye() ? "Payé" : "Prévu", l.paye() ? F_PAYE : F_PREVU, Element.ALIGN_CENTER));
        }

        if (sommeDebit != null) {
            BigDecimal reste = sommeCredit.subtract(sommeDebit);
            table.addCell(Charte.total("Totaux du marché", F_TOTAL, Element.ALIGN_LEFT, 2));
            table.addCell(Charte.total(MontantFormatter.format(sommeDebit), F_TOTAL, Element.ALIGN_RIGHT, 1));
            table.addCell(Charte.total(MontantFormatter.format(sommeCredit), F_TOTAL, Element.ALIGN_RIGHT, 1));
            table.addCell(Charte.total("Reste à payer : " + MontantFormatter.format(reste) + " MAD",
                    Charte.police(TAILLE, true, Ton.duSigne(reste)), Element.ALIGN_RIGHT, 3));
        }
        return table;
    }

    private static PdfPCell cellule(String texte, Font police, int alignement) {
        PdfPCell cell = Charte.donnee(texte, texte == null ? Charte.discrete(TAILLE) : police, alignement);
        cell.setNoWrap(true);
        return cell;
    }
}
