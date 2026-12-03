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
import staport.finance.gBanque.demandesCaution.enums.ContexteDemandeCaution;
import staport.finance.gBanque.demandesCaution.enums.ModeDepotCaution;
import staport.finance.gBanque.demandesCaution.enums.ModeleCautionDemande;
import staport.finance.gBanque.demandesCaution.enums.StatutDemandeCaution;
import staport.finance.gBanque.reports.charte.Charte;
import staport.finance.gBanque.reports.service.StaportPdfReportService;
import staport.finance.gBanque.reports.utils.MontantFormatter;

import java.awt.Color;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * PDF du document interne d'une ou plusieurs demandes de caution, généré à la demande, à tout état du circuit, avec
 * l'en-tête et le pied de page Staport communs à tous les états. Rien n'est enregistré : le regroupement n'existe que le
 * temps de l'impression. Le document reste interne : il n'est jamais envoyé à la banque.
 *
 * <p>Une seule demande : formulaire détaillé (portrait) avec les cadres de validation de la Direction technique et de la
 * Direction financière. Plusieurs demandes : un tableau (paysage) avec, pour chaque demande, sa banque et ses deux
 * validations. Une validation acquise s'imprime comme un cachet « Validée électroniquement par … le … » ; une
 * validation attendue reste vide ; un refus porte son auteur, sa date et son motif.
 */
@Service
public class DemandeCautionPdfService {

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter HEURE_FMT = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter FICHIER_FMT = DateTimeFormatter.ofPattern("yyyyMMdd");
    private static final ZoneId FUSEAU = ZoneId.of("Africa/Casablanca");
    private static final String VIDE = "—";

    // Charte commune : noir sur blanc, gris pour les libellés et les filets, aucun aplat de couleur.
    private static final Color GRIS_TEXTE = Charte.GRIS_TEXTE;
    private static final Color GRIS_BORDURE = Charte.GRIS_FILET;

    private static final Font F_ETIQUETTE = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 8, GRIS_TEXTE);
    private static final Font F_TITRE = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 16, Charte.NOIR);
    private static final Font F_REFERENCE = FontFactory.getFont(FontFactory.HELVETICA, 9, GRIS_TEXTE);
    private static final Font F_ENTETE = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 7.5f, GRIS_TEXTE);
    private static final Font F_CELLULE = FontFactory.getFont(FontFactory.HELVETICA, 8, Charte.NOIR);
    private static final Font F_CELLULE_GRAS = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 8, Charte.NOIR);
    private static final Font F_CELLULE_DISCRETE = FontFactory.getFont(FontFactory.HELVETICA, 7, GRIS_TEXTE);
    private static final Font F_NOTE = FontFactory.getFont(FontFactory.HELVETICA, 9, Charte.NOIR);
    private static final Font F_SECTION = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 11, Charte.NOIR);
    private static final Font F_CADRE_TITRE = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 10, Charte.NOIR);
    private static final Font F_CADRE_TEXTE = FontFactory.getFont(FontFactory.HELVETICA, 8.5f, GRIS_TEXTE);
    private static final Font F_CACHET = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 9.5f, Charte.NOIR);
    private static final Font F_PIED = FontFactory.getFont(FontFactory.HELVETICA, 8, GRIS_TEXTE);
    private static final Font F_LIBELLE = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 9, GRIS_TEXTE);
    private static final Font F_VALEUR = FontFactory.getFont(FontFactory.HELVETICA, 9.5f, Charte.NOIR);

    private static final String[] ENTETES = {"Réf.", "N°", "Objet", "Nature", "Montant (MAD)", "Ouverture", "Souhaitée",
            "Dépôt", "Banque", "Validation DT", "Validation DAF"};
    private static final float[] LARGEURS = {6, 10, 20, 8, 9, 7, 7, 7, 9, 8.5f, 8.5f};
    private static final int COLONNE_MONTANT = 4;

    private final StaportPdfReportService reportService;

    public DemandeCautionPdfService(StaportPdfReportService reportService) {
        this.reportService = reportService;
    }

    /** Nom du fichier téléchargé : celui de la demande, ou le nombre de demandes et la date d'impression. */
    public static String nomFichier(List<DemandeCaution> demandes) {
        return demandes.size() == 1 ? "demande-caution-DC-" + demandes.get(0).getId() + ".pdf"
                : "demandes-caution-" + demandes.size() + "-" + LocalDate.now(FUSEAU).format(FICHIER_FMT) + ".pdf";
    }

    /** @param demandes demandes à imprimer, dans l'ordre d'affichage */
    public byte[] generer(List<DemandeCaution> demandes) {
        boolean unique = demandes.size() == 1;
        try {
            return reportService.generateReport("Demandes de caution", unique ? PageSize.A4 : PageSize.A4.rotate(), (doc, writer) -> {
                try {
                    if (unique) {
                        ajouterFormulaire(doc, demandes.get(0));
                    } else {
                        ajouterTableau(doc, demandes);
                    }
                } catch (DocumentException e) {
                    throw new IllegalStateException("Erreur de génération du contenu du document des demandes de caution", e);
                }
            });
        } catch (DocumentException e) {
            throw new IllegalStateException("Erreur de génération du PDF des demandes de caution", e);
        }
    }

    // ── Plusieurs demandes : un tableau, une colonne par information ─────────

    private void ajouterTableau(Document doc, List<DemandeCaution> demandes) throws DocumentException {
        entete(doc, "Demandes d’émission de cautions bancaires", demandes.size() + " demandes · Imprimé le " + aujourdhui());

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
            cellule.setBorderColorBottom(Charte.NOIR);
            cellule.setPadding(4f);
            cellule.setHorizontalAlignment(i == COLONNE_MONTANT ? Element.ALIGN_RIGHT : Element.ALIGN_LEFT);
            table.addCell(cellule);
        }

        BigDecimal total = BigDecimal.ZERO;
        boolean refus = false;
        for (DemandeCaution d : demandes) {
            total = total.add(d.getMontantCaution());
            refus |= d.getStatut() == StatutDemandeCaution.REFUSEE;
            table.addCell(ligne("DC-" + d.getId(), F_CELLULE_GRAS, Element.ALIGN_LEFT));
            table.addCell(ligne(d.getReferenceContexte(), F_CELLULE_GRAS, Element.ALIGN_LEFT));
            table.addCell(deuxLignes(d.getNomMarche(), complementObjet(d)));
            table.addCell(ligne(d.getTypeCaution().libelleCourt(), F_CELLULE, Element.ALIGN_LEFT));
            table.addCell(ligne(MontantFormatter.format(d.getMontantCaution()), F_CELLULE, Element.ALIGN_RIGHT));
            table.addCell(ligne(d.getDateOuverture() == null ? VIDE : d.getDateOuverture().format(DATE_FMT), F_CELLULE, Element.ALIGN_LEFT));
            table.addCell(ligne(d.getDateSouhaitee().format(DATE_FMT), F_CELLULE, Element.ALIGN_LEFT));
            table.addCell(ligne(modeDepotCourt(d.getModeDepot()), F_CELLULE, Element.ALIGN_LEFT));
            table.addCell(ligne(d.getBanque() == null ? VIDE : d.getBanque().getNom(), F_CELLULE, Element.ALIGN_LEFT));
            table.addCell(validationCourte(d, true));
            table.addCell(validationCourte(d, false));
        }

        PdfPCell libelleTotal = new PdfPCell(new Phrase("Total des cautions demandées", F_CELLULE_GRAS));
        libelleTotal.setColspan(COLONNE_MONTANT);
        pied(libelleTotal);
        table.addCell(libelleTotal);
        PdfPCell montantTotal = new PdfPCell(new Phrase(MontantFormatter.format(total), F_CELLULE_GRAS));
        montantTotal.setHorizontalAlignment(Element.ALIGN_RIGHT);
        pied(montantTotal);
        table.addCell(montantTotal);
        PdfPCell reste = new PdfPCell(new Phrase(""));
        reste.setColspan(LARGEURS.length - COLONNE_MONTANT - 1);
        pied(reste);
        table.addCell(reste);
        doc.add(table);

        if (refus) {
            section(doc, "Motifs de refus");
            PdfPTable motifs = champs();
            for (DemandeCaution d : demandes) {
                if (d.getStatut() == StatutDemandeCaution.REFUSEE) {
                    champ(motifs, "DC-" + d.getId() + " · " + d.getReferenceContexte(), d.getMotifRefus());
                }
            }
            doc.add(motifs);
        }

        note(doc, "Les validations de la Direction technique et de la Direction financière sont électroniques : elles sont "
                + "enregistrées dans G-Banque avec leur auteur et leur date. Une case « En attente » sera remplie à la validation.");
        doc.add(piedDePage("Document interne G-Banque — ne pas transmettre à la banque"));
    }

    // ── Une seule demande : formulaire détaillé ──────────────────────────────

    private void ajouterFormulaire(Document doc, DemandeCaution d) throws DocumentException {
        entete(doc, "Demande d’émission d’une caution bancaire",
                "DC-" + d.getId() + " · " + d.getStatut().libelle() + " · Imprimée le " + aujourdhui());

        ContexteDemandeCaution contexte = d.getContexte();
        section(doc, "1. " + switch (contexte) {
            case APPEL_OFFRES -> "Appel d’offres concerné";
            case MARCHE_ACQUIS -> "Marché concerné";
            case FOURNISSEUR -> "Fournisseur concerné";
        });
        PdfPTable tableContexte = champs();
        champ(tableContexte, "Contexte", switch (contexte) {
            case APPEL_OFFRES -> "Appel d’offres";
            case MARCHE_ACQUIS -> "Marché acquis";
            case FOURNISSEUR -> "Caution diverse (fournisseur)";
        });
        if (contexte == ContexteDemandeCaution.FOURNISSEUR) {
            champ(tableContexte, "Fournisseur", d.getFournisseur());
        }
        champ(tableContexte, switch (contexte) {
            case APPEL_OFFRES -> "N° de l’appel d’offres";
            case MARCHE_ACQUIS -> "Numéro du marché";
            case FOURNISSEUR -> "Référence";
        }, d.getReferenceContexte());
        if (d.getDateOuverture() != null) {
            champ(tableContexte, "Date d’ouverture", d.getDateOuverture().format(DATE_FMT));
        }
        champ(tableContexte, switch (contexte) {
            case APPEL_OFFRES -> "Objet de l’appel d’offres";
            case MARCHE_ACQUIS -> "Nom du marché";
            case FOURNISSEUR -> "Objet";
        }, d.getNomMarche());
        champ(tableContexte, "Ville d’exécution", valeur(d.getVilleExecution()));
        if (d.getMontantMarche() != null) {
            champ(tableContexte, contexte == ContexteDemandeCaution.APPEL_OFFRES ? "Budget" : "Montant du marché",
                    MontantFormatter.format(d.getMontantMarche()) + " MAD");
        }
        champ(tableContexte, contexte == ContexteDemandeCaution.FOURNISSEUR ? "Bénéficiaire" : "Maître d’ouvrage / bénéficiaire",
                d.getMaitreOuvrage());
        doc.add(tableContexte);

        section(doc, "2. Caution demandée");
        PdfPTable caution = champs();
        champ(caution, "Nature", d.getTypeCaution().libelleLong());
        champ(caution, "Montant demandé", MontantFormatter.format(d.getMontantCaution()) + " MAD");
        champ(caution, "Date souhaitée", d.getDateSouhaitee().format(DATE_FMT));
        champ(caution, "Modèle", d.getModeleCaution() == ModeleCautionDemande.STANDARD
                ? "Modèle standard de la banque" : "Modèle spécifique — exemple joint à la demande");
        champ(caution, "Mode de dépôt", modeDepotLong(d.getModeDepot()));
        champ(caution, "Banque émettrice", d.getBanque() != null ? d.getBanque().getNom()
                : d.getStatut() == StatutDemandeCaution.REFUSEE ? VIDE : "Choisie par la Direction financière lors de sa validation");
        champ(caution, "Demandée par", d.getCreePar() + " le " + date(d.getCreatedAt()));
        doc.add(caution);

        section(doc, "3. Validations");
        PdfPTable cadres = new PdfPTable(2);
        cadres.setWidthPercentage(100);
        cadres.setKeepTogether(true);
        cadres.setWidths(new float[]{50, 50});
        cadres.addCell(cadre("Direction technique (DT)", d, true));
        cadres.addCell(cadre("Direction financière (DAF)", d, false));
        doc.add(cadres);

        doc.add(piedDePage("Document interne G-Banque — ne pas transmettre à la banque"));
    }

    // ── Validations ──────────────────────────────────────────────────────────

    /** Refus prononcé à cette étape : avant la validation DT pour la DT, après elle pour la DAF. */
    private static boolean refuseeA(DemandeCaution d, boolean dt) {
        return d.getStatut() == StatutDemandeCaution.REFUSEE && (d.getValidationDtLe() == null) == dt;
    }

    private PdfPCell validationCourte(DemandeCaution d, boolean dt) {
        String par = dt ? d.getValidationDtPar() : d.getValidationDafPar();
        Instant le = dt ? d.getValidationDtLe() : d.getValidationDafLe();
        if (le != null) {
            return deuxLignes("Validée", par + " · " + date(le));
        }
        if (refuseeA(d, dt)) {
            return deuxLignes("Refusée", d.getRefusPar() + " · " + date(d.getRefusLe()));
        }
        boolean enCours = d.getStatut() == (dt ? StatutDemandeCaution.A_VALIDER_DT : StatutDemandeCaution.A_VALIDER_DAF);
        return ligne(enCours ? "En attente" : VIDE, F_CELLULE_DISCRETE, Element.ALIGN_LEFT);
    }

    private PdfPCell cadre(String titre, DemandeCaution d, boolean dt) {
        PdfPCell cellule = new PdfPCell();
        cellule.setBorderColor(GRIS_BORDURE);
        cellule.setPadding(10f);
        cellule.setMinimumHeight(110f);
        cellule.addElement(new Paragraph(titre, F_CADRE_TITRE));
        String par = dt ? d.getValidationDtPar() : d.getValidationDafPar();
        Instant le = dt ? d.getValidationDtLe() : d.getValidationDafLe();
        if (le != null) {
            cellule.addElement(espace(10f));
            cellule.addElement(new Paragraph("Validée électroniquement", F_CACHET));
            cellule.addElement(new Paragraph("par " + par + " le " + date(le) + " à " + heure(le), F_CADRE_TEXTE));
            if (!dt && d.getBanque() != null) {
                cellule.addElement(new Paragraph("Banque choisie : " + d.getBanque().getNom(), F_CADRE_TEXTE));
            }
        } else if (refuseeA(d, dt)) {
            cellule.addElement(espace(10f));
            cellule.addElement(new Paragraph("Refusée", F_CACHET));
            cellule.addElement(new Paragraph("par " + d.getRefusPar() + " le " + date(d.getRefusLe()) + " à " + heure(d.getRefusLe()), F_CADRE_TEXTE));
            cellule.addElement(new Paragraph("Motif : " + d.getMotifRefus(), F_CADRE_TEXTE));
        } else if (d.getStatut() == StatutDemandeCaution.REFUSEE) {
            cellule.addElement(espace(10f));
            cellule.addElement(new Paragraph("Sans objet : demande refusée par la Direction technique.", F_CADRE_TEXTE));
        } else {
            Paragraph attente = new Paragraph(dt ? "En attente de validation dans G-Banque."
                    : "En attente : la Direction financière choisit la banque et valide dans G-Banque.", F_CADRE_TEXTE);
            attente.setSpacingBefore(3f);
            cellule.addElement(attente);
        }
        return cellule;
    }

    // ── Éléments communs ─────────────────────────────────────────────────────

    private static String complementObjet(DemandeCaution d) {
        String ville = valeur(d.getVilleExecution());
        return d.getFournisseur() == null ? ville : "Fournisseur : " + d.getFournisseur() + " · " + ville;
    }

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
        table.addCell(champCellule(libelle, F_LIBELLE));
        table.addCell(champCellule(valeur, F_VALEUR));
    }

    private static PdfPCell champCellule(String texte, Font police) {
        PdfPCell cellule = new PdfPCell(new Phrase(texte, police));
        cellule.setBorder(Rectangle.BOTTOM);
        cellule.setBorderColorBottom(GRIS_BORDURE);
        cellule.setPaddingTop(5f);
        cellule.setPaddingBottom(5f);
        return cellule;
    }

    private void note(Document doc, String texte) throws DocumentException {
        PdfPTable table = new PdfPTable(1);
        table.setWidthPercentage(100);
        table.setSpacingBefore(14f);
        PdfPCell cellule = new PdfPCell(new Phrase(texte, F_NOTE));
        cellule.setBorder(Rectangle.LEFT);
        cellule.setBorderWidthLeft(2f);
        cellule.setBorderColorLeft(Charte.NOIR);
        cellule.setPadding(8f);
        table.addCell(cellule);
        doc.add(table);
    }

    private static Paragraph espace(float hauteur) {
        Paragraph espace = new Paragraph(" ", F_CADRE_TEXTE);
        espace.setLeading(hauteur);
        return espace;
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

    /** Cellule à deux lignes : le texte principal, puis un complément en petit et en gris. */
    private PdfPCell deuxLignes(String principal, String complement) {
        Phrase phrase = new Phrase(principal, F_CELLULE);
        phrase.add(new Phrase("\n" + complement, F_CELLULE_DISCRETE));
        PdfPCell cellule = new PdfPCell(phrase);
        cellule.setBorder(Rectangle.BOTTOM);
        cellule.setBorderColorBottom(GRIS_BORDURE);
        cellule.setPadding(4f);
        return cellule;
    }

    private void pied(PdfPCell cellule) {
        cellule.setBorder(Rectangle.TOP);
        cellule.setBorderWidthTop(1.5f);
        cellule.setBorderColorTop(Charte.NOIR);
        cellule.setPadding(5f);
    }

    private static String aujourdhui() {
        return LocalDate.now(FUSEAU).format(DATE_FMT);
    }

    private static String date(Instant instant) {
        return LocalDate.ofInstant(instant, FUSEAU).format(DATE_FMT);
    }

    private static String heure(Instant instant) {
        return instant.atZone(FUSEAU).format(HEURE_FMT);
    }

    private static String valeur(String texte) {
        return texte == null || texte.isBlank() ? VIDE : texte;
    }
}
