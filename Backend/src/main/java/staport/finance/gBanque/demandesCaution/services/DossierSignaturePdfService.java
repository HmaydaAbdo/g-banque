package staport.finance.gBanque.demandesCaution.services;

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
import org.springframework.stereotype.Service;
import staport.finance.gBanque.demandesCaution.entities.DemandeCaution;
import staport.finance.gBanque.demandesCaution.entities.DossierSignature;
import staport.finance.gBanque.demandesCaution.enums.ContexteDemandeCaution;
import staport.finance.gBanque.demandesCaution.enums.ModeDepotCaution;
import staport.finance.gBanque.demandesCaution.enums.ModeleCautionDemande;
import staport.finance.gBanque.demandesCaution.enums.TypeCautionDemande;
import staport.finance.gBanque.reports.service.StaportPdfReportService;
import staport.finance.gBanque.reports.utils.MontantFormatter;

import java.awt.Color;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;

/**
 * PDF du document interne de signature d'un dossier, généré côté serveur avec l'en-tête et le pied de page Staport
 * communs à tous les états.
 *
 * <p>Une seule demande : formulaire détaillé (portrait). Plusieurs demandes : un seul document (paysage) dont le tableau
 * porte une colonne « Banque » que la Direction financière renseigne pour chaque caution, signé une seule fois par la
 * Direction technique et par la Direction financière. Le contenu se déduit des demandes du dossier, figées à sa création.
 */
@Service
public class DossierSignaturePdfService {

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final ZoneId FUSEAU = ZoneId.of("Africa/Casablanca");
    private static final String VIDE = "—";

    private static final Color BLEU = Color.decode("#163a63");
    private static final Color BLEU_TEXTE = Color.decode("#45647e");
    private static final Color GRIS_TEXTE = Color.decode("#526170");
    private static final Color GRIS_BORDURE = Color.decode("#d3dce4");
    private static final Color GRIS_CADRE = Color.decode("#aab6c2");
    private static final Color FOND_BANQUE = Color.decode("#f7f9fb");
    private static final Color FOND_NOTE = Color.decode("#eef4f8");

    private static final Font F_ETIQUETTE = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 8, BLEU_TEXTE);
    private static final Font F_TITRE = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 16, Color.decode("#18212b"));
    private static final Font F_REFERENCE = FontFactory.getFont(FontFactory.HELVETICA, 9, GRIS_TEXTE);
    private static final Font F_ENTETE = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 7.5f, BLEU_TEXTE);
    private static final Font F_CELLULE = FontFactory.getFont(FontFactory.HELVETICA, 8, Color.decode("#18212b"));
    private static final Font F_CELLULE_GRAS = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 8, Color.decode("#18212b"));
    private static final Font F_NOTE = FontFactory.getFont(FontFactory.HELVETICA, 9, Color.decode("#18212b"));
    private static final Font F_SECTION = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 11, Color.decode("#18212b"));
    private static final Font F_CADRE_TITRE = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 10, Color.decode("#18212b"));
    private static final Font F_CADRE_TEXTE = FontFactory.getFont(FontFactory.HELVETICA, 8.5f, GRIS_TEXTE);
    private static final Font F_PIED = FontFactory.getFont(FontFactory.HELVETICA, 8, GRIS_TEXTE);
    private static final Font F_LIBELLE = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 9, GRIS_TEXTE);
    private static final Font F_VALEUR = FontFactory.getFont(FontFactory.HELVETICA, 9.5f, Color.decode("#18212b"));

    private static final String[] ENTETES = {"N°", "Objet", "Ville", "Nature", "Montant (MAD)", "Date d’ouverture", "Date souhaitée", "Dépôt", "Banque"};
    private static final float[] LARGEURS = {11, 23, 9, 10, 10, 9, 9, 8, 11};

    private final StaportPdfReportService reportService;

    public DossierSignaturePdfService(StaportPdfReportService reportService) {
        this.reportService = reportService;
    }

    /** Nom du fichier téléchargé pour ce dossier. */
    public static String nomFichier(Long dossierId) {
        return "demandes-caution-" + dossierId + ".pdf";
    }

    public byte[] generer(DossierSignature dossier) {
        List<DemandeCaution> demandes = dossier.getDemandes().stream().sorted(Comparator.comparing(DemandeCaution::getId)).toList();
        boolean unique = demandes.size() == 1;
        try {
            return reportService.generateReport("Demandes de caution", unique ? PageSize.A4 : PageSize.A4.rotate(), (doc, writer) -> {
                try {
                    if (unique) {
                        ajouterFormulaire(doc, dossier, demandes.get(0));
                    } else {
                        ajouterTableau(doc, dossier, demandes);
                    }
                } catch (DocumentException e) {
                    throw new IllegalStateException("Erreur de génération du contenu du document DS-" + dossier.getId(), e);
                }
            });
        } catch (DocumentException e) {
            throw new IllegalStateException("Erreur de génération du PDF du document DS-" + dossier.getId(), e);
        }
    }

    // ── Plusieurs demandes : un tableau, une colonne par information ─────────

    private void ajouterTableau(Document doc, DossierSignature dossier, List<DemandeCaution> demandes) throws DocumentException {
        entete(doc, "Demande d’émission de cautions bancaires",
                demandes.size() + " cautions · Émis le " + date(dossier));

        PdfPTable table = new PdfPTable(LARGEURS.length);
        table.setWidthPercentage(100);
        table.setWidths(LARGEURS);
        table.setSpacingBefore(8f);
        table.setHeaderRows(1);
        table.setSplitRows(false);
        for (int i = 0; i < ENTETES.length; i++) {
            PdfPCell cellule = new PdfPCell(new Phrase(ENTETES[i], F_ENTETE));
            cellule.setBorder(Rectangle.BOTTOM);
            cellule.setBorderWidthBottom(1.5f);
            cellule.setBorderColorBottom(BLEU);
            cellule.setPadding(4f);
            cellule.setHorizontalAlignment(i == 4 ? Element.ALIGN_RIGHT : Element.ALIGN_LEFT);
            table.addCell(cellule);
        }

        BigDecimal total = BigDecimal.ZERO;
        for (DemandeCaution d : demandes) {
            total = total.add(d.getMontantCaution());
            table.addCell(ligne(d.getReferenceContexte(), F_CELLULE_GRAS, Element.ALIGN_LEFT));
            table.addCell(ligne(d.getNomMarche(), F_CELLULE, Element.ALIGN_LEFT));
            table.addCell(ligne(valeur(d.getVilleExecution()), F_CELLULE, Element.ALIGN_LEFT));
            table.addCell(ligne(natureCourte(d.getTypeCaution()), F_CELLULE, Element.ALIGN_LEFT));
            table.addCell(ligne(MontantFormatter.format(d.getMontantCaution()), F_CELLULE, Element.ALIGN_RIGHT));
            table.addCell(ligne(d.getDateOuverture() == null ? VIDE : d.getDateOuverture().format(DATE_FMT), F_CELLULE, Element.ALIGN_LEFT));
            table.addCell(ligne(d.getDateSouhaitee().format(DATE_FMT), F_CELLULE, Element.ALIGN_LEFT));
            table.addCell(ligne(modeDepotCourt(d.getModeDepot()), F_CELLULE, Element.ALIGN_LEFT));
            PdfPCell banque = ligne("", F_CELLULE, Element.ALIGN_LEFT);
            banque.setBackgroundColor(FOND_BANQUE);
            banque.setMinimumHeight(30f);
            table.addCell(banque);
        }

        PdfPCell libelleTotal = new PdfPCell(new Phrase("Total des cautions demandées", F_CELLULE_GRAS));
        libelleTotal.setColspan(4);
        pied(libelleTotal);
        table.addCell(libelleTotal);
        PdfPCell montantTotal = new PdfPCell(new Phrase(MontantFormatter.format(total), F_CELLULE_GRAS));
        montantTotal.setHorizontalAlignment(Element.ALIGN_RIGHT);
        pied(montantTotal);
        table.addCell(montantTotal);
        PdfPCell reste = new PdfPCell(new Phrase(""));
        reste.setColspan(LARGEURS.length - 5);
        pied(reste);
        table.addCell(reste);
        doc.add(table);

        note(doc, "Après signature de la Direction technique, le service Marchés numérise ce document et le dépose dans G-Banque ; la Direction financière indique ensuite la banque de chaque caution, signe à son tour, et le document signé par les deux directions est déposé à nouveau.");
        signatures(doc, "Bon pour demande d’émission des " + demandes.size() + " cautions ci-dessus",
                "Banque indiquée pour chaque caution et validation financière", false);
        doc.add(piedDePage("Document interne G-Banque"));
    }

    // ── Une seule demande : formulaire détaillé ──────────────────────────────

    private void ajouterFormulaire(Document doc, DossierSignature dossier, DemandeCaution d) throws DocumentException {
        entete(doc, "Demande d’émission d’une caution bancaire",
                "Émise le " + date(dossier));

        boolean appelOffres = d.getContexte() == ContexteDemandeCaution.APPEL_OFFRES;
        section(doc, "1. " + (appelOffres ? "Appel d’offres concerné" : "Marché concerné"));
        PdfPTable contexte = champs();
        champ(contexte, "Contexte", appelOffres ? "Appel d’offres" : "Marché acquis");
        champ(contexte, appelOffres ? "N° de l’appel d’offres" : "Numéro du marché", d.getReferenceContexte());
        if (d.getDateOuverture() != null) {
            champ(contexte, "Date d’ouverture", d.getDateOuverture().format(DATE_FMT));
        }
        champ(contexte, appelOffres ? "Objet de l’appel d’offres" : "Nom du marché", d.getNomMarche());
        champ(contexte, "Ville d’exécution", valeur(d.getVilleExecution()));
        champ(contexte, appelOffres ? "Budget" : "Montant du marché", MontantFormatter.format(d.getMontantMarche()) + " MAD");
        champ(contexte, "Maître d’ouvrage / bénéficiaire", d.getMaitreOuvrage());
        doc.add(contexte);

        section(doc, "2. Caution demandée");
        PdfPTable caution = champs();
        champ(caution, "Nature", natureLongue(d.getTypeCaution()));
        champ(caution, "Montant demandé", MontantFormatter.format(d.getMontantCaution()) + " MAD");
        champ(caution, "Date souhaitée", d.getDateSouhaitee().format(DATE_FMT));
        champ(caution, "Modèle", d.getModeleCaution() == ModeleCautionDemande.STANDARD
                ? "Modèle standard de la banque" : "Modèle spécifique — exemple joint à la demande");
        champ(caution, "Mode de dépôt", modeDepotLong(d.getModeDepot()));
        champ(caution, "Banque émettrice", "À compléter par la Direction financière");
        doc.add(caution);

        note(doc, "Après signature de la Direction technique, le service Marchés numérise ce document signé et le rattache à la demande dans G-Banque.");
        signatures(doc, "Bon pour demande d’émission", "Banque choisie et validation financière", true);
        doc.add(piedDePage("Document interne G-Banque"));
    }

    // ── Éléments communs ─────────────────────────────────────────────────────

    private static String modeDepotCourt(ModeDepotCaution mode) {
        return mode == ModeDepotCaution.ELECTRONIQUE ? "Électronique" : "Physique";
    }

    private static String modeDepotLong(ModeDepotCaution mode) {
        return mode == ModeDepotCaution.ELECTRONIQUE ? "Électronique — via le portail des marchés publics"
                : "Physique — dépôt à la banque";
    }

    private void entete(Document doc, String titre, String reference) throws DocumentException {
        doc.add(new Paragraph("DIRECTION · DEMANDE INTERNE", F_ETIQUETTE));
        Paragraph paragrapheTitre = new Paragraph(titre, F_TITRE);
        paragrapheTitre.setSpacingBefore(4f);
        doc.add(paragrapheTitre);
        Paragraph paragrapheReference = new Paragraph(reference, F_REFERENCE);
        paragrapheReference.setSpacingBefore(2f);
        doc.add(paragrapheReference);
    }

    private void section(Document doc, String titre) throws DocumentException {
        Paragraph paragraphe = new Paragraph(titre, F_SECTION);
        paragraphe.setSpacingBefore(14f);
        paragraphe.setSpacingAfter(4f);
        doc.add(paragraphe);
    }

    private PdfPTable champs() throws DocumentException {
        PdfPTable table = new PdfPTable(2);
        table.setWidthPercentage(100);
        table.setWidths(new float[]{35, 65});
        return table;
    }

    private void champ(PdfPTable table, String libelle, String valeur) {
        for (String[] texte : new String[][]{{libelle}, {valeur}}) {
            boolean estLibelle = texte[0] == libelle;
            PdfPCell cellule = new PdfPCell(new Phrase(texte[0], estLibelle ? F_LIBELLE : F_VALEUR));
            cellule.setBorder(Rectangle.BOTTOM);
            cellule.setBorderColorBottom(GRIS_BORDURE);
            cellule.setPaddingTop(5f);
            cellule.setPaddingBottom(5f);
            table.addCell(cellule);
        }
    }

    private void note(Document doc, String texte) throws DocumentException {
        PdfPTable table = new PdfPTable(1);
        table.setWidthPercentage(100);
        table.setSpacingBefore(14f);
        PdfPCell cellule = new PdfPCell(new Phrase(texte, F_NOTE));
        cellule.setBackgroundColor(FOND_NOTE);
        cellule.setBorder(Rectangle.LEFT);
        cellule.setBorderWidthLeft(3f);
        cellule.setBorderColorLeft(Color.decode("#39719b"));
        cellule.setPadding(8f);
        table.addCell(cellule);
        doc.add(table);
    }

    /** Deux cadres côte à côte, jamais coupés entre deux pages. */
    private void signatures(Document doc, String texteDt, String texteDf, boolean ligneBanque) throws DocumentException {
        PdfPTable table = new PdfPTable(2);
        table.setWidthPercentage(100);
        table.setSpacingBefore(14f);
        table.setKeepTogether(true);
        table.setWidths(new float[]{50, 50});
        table.addCell(cadre("Direction technique (DT)", texteDt, false));
        table.addCell(cadre("Direction financière (DF)", texteDf, ligneBanque));
        doc.add(table);
    }

    private PdfPCell cadre(String titre, String texte, boolean ligneBanque) {
        PdfPCell cellule = new PdfPCell();
        cellule.setBorderColor(GRIS_CADRE);
        cellule.setPadding(10f);
        cellule.setMinimumHeight(ligneBanque ? 130f : 120f);
        cellule.addElement(new Paragraph(titre, F_CADRE_TITRE));
        Paragraph description = new Paragraph(texte, F_CADRE_TEXTE);
        description.setSpacingBefore(3f);
        cellule.addElement(description);
        Paragraph espace = new Paragraph(" ", F_CADRE_TEXTE);
        espace.setLeading(ligneBanque ? 36f : 50f);
        cellule.addElement(espace);
        if (ligneBanque) {
            cellule.addElement(new Paragraph("Banque : ____________________", F_CADRE_TEXTE));
        }
        cellule.addElement(new Paragraph("Nom, date et signature", F_CADRE_TEXTE));
        return cellule;
    }

    private Paragraph piedDePage(String texte) {
        Paragraph paragraphe = new Paragraph(texte, F_PIED);
        paragraphe.setSpacingBefore(12f);
        return paragraphe;
    }

    private PdfPCell ligne(String texte, Font police, int alignement) {
        PdfPCell cellule = new PdfPCell(new Phrase(texte, police));
        cellule.setBorder(Rectangle.BOTTOM);
        cellule.setBorderColorBottom(GRIS_BORDURE);
        cellule.setPadding(4f);
        cellule.setHorizontalAlignment(alignement);
        return cellule;
    }

    private void pied(PdfPCell cellule) {
        cellule.setBorder(Rectangle.TOP);
        cellule.setBorderWidthTop(1.5f);
        cellule.setBorderColorTop(BLEU);
        cellule.setPadding(5f);
    }

    private static String date(DossierSignature dossier) {
        return LocalDate.ofInstant(dossier.getCreatedAt(), FUSEAU).format(DATE_FMT);
    }

    private static String valeur(String texte) {
        return texte == null || texte.isBlank() ? VIDE : texte;
    }

    private static String natureCourte(TypeCautionDemande type) {
        return switch (type) {
            case PROVISOIRE -> "Provisoire";
            case DEFINITIVE -> "Définitive";
            case AVANCE -> "Restitution d’avance";
            case RETENUE_GARANTIE -> "Retenue de garantie";
        };
    }

    private static String natureLongue(TypeCautionDemande type) {
        return switch (type) {
            case PROVISOIRE -> "Caution provisoire";
            case DEFINITIVE -> "Caution définitive";
            case AVANCE -> "Caution de restitution d’avance";
            case RETENUE_GARANTIE -> "Retenue de garantie";
        };
    }
}
