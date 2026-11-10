package staport.finance.gBanque.marches.service;

import com.lowagie.text.Document;
import com.lowagie.text.DocumentException;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.FontFactory;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import staport.finance.gBanque.decomptes.entities.Decompte;
import staport.finance.gBanque.decomptes.repositories.DecompteRepository;
import staport.finance.gBanque.droitConstate.service.IDroitConstateService;
import staport.finance.gBanque.factoring.service.IFactoringService;
import staport.finance.gBanque.marches.entities.Marche;
import staport.finance.gBanque.marches.repositories.MarcheRepository;
import staport.finance.gBanque.prefinancement.enums.Status;
import staport.finance.gBanque.prefinancement.services.IPrefinancementService;
import staport.finance.gBanque.reports.service.EtatParMarchePdfService;
import staport.finance.gBanque.reports.service.StaportPdfReportService;
import staport.finance.gBanque.reports.utils.MontantFormatter;

import java.awt.Color;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;

/**
 * Dossier PDF d'un marché : une section par page — fiche du marché, préfinancements, droits constatés,
 * factoring, décomptes. Une section sans donnée pour le marché est omise (pas de page vide).
 *
 * <p>Ce service n'est référencé que par le contrôleur : il peut donc dépendre des services des autres
 * modules sans créer de cycle de beans avec {@code MarcheService}.
 */
@Service
public class MarcheDossierPdfService {

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final String VIDE = "—";

    private static final Color BLEU = Color.decode("#2563eb");
    private static final Color BLEU_CLAIR = Color.decode("#dbeafe");
    private static final Color GRIS_BORDURE = Color.decode("#d1d5db");
    private static final Color GRIS_FOND = Color.decode("#f1f5f9");
    private static final Color ZEBRA = Color.decode("#f8fafc");

    private static final Font F_TITRE = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 14, Color.BLACK);
    private static final Font F_SOUS_TITRE = FontFactory.getFont(FontFactory.HELVETICA, 8, Color.decode("#374151"));
    private static final Font F_SECTION = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 12, Color.decode("#1e3a8a"));
    private static final Font F_ENTETE = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 8, Color.WHITE);
    private static final Font F_CELLULE = FontFactory.getFont(FontFactory.HELVETICA, 8, Color.BLACK);
    private static final Font F_LIBELLE = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 9, Color.decode("#374151"));
    private static final Font F_VALEUR = FontFactory.getFont(FontFactory.HELVETICA, 9, Color.BLACK);
    private static final Font F_TOTAL = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 8, Color.decode("#1e3a8a"));
    private static final Font F_PAYE = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 8, Color.decode("#16a34a"));
    private static final Font F_PREVU = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 8, Color.decode("#ea580c"));

    private static final String[] ENTETES_DECOMPTES =
            {"Libellé", "Observation", "Banque d'encaissement", "Montant (MAD)", "Date émission", "Date opération", "Date valeur", "Statut"};
    private static final String[] ENTETES_SOMMAIRE = {"N° marché", "Nom", "Banque", "Montant du marché (MAD)",
            "Reste préfinancement (MAD)", "Reste droits constatés (MAD)", "Reste factoring (MAD)"};
    private static final float[] LARGEURS_SOMMAIRE = {14, 22, 11, 14, 13, 13, 13};
    private static final float[] LARGEURS_DECOMPTES = {18, 20, 14, 12, 9, 9, 9, 9};

    private final IMarcheService marcheService;
    private final IPrefinancementService prefinancementService;
    private final IDroitConstateService droitConstateService;
    private final IFactoringService factoringService;
    private final DecompteRepository decompteRepository;
    private final MarcheRepository marcheRepository;
    private final EtatParMarchePdfService etatParMarchePdfService;
    private final StaportPdfReportService reportService;

    public MarcheDossierPdfService(IMarcheService marcheService,
                                   IPrefinancementService prefinancementService,
                                   IDroitConstateService droitConstateService,
                                   IFactoringService factoringService,
                                   DecompteRepository decompteRepository,
                                   MarcheRepository marcheRepository,
                                   EtatParMarchePdfService etatParMarchePdfService,
                                   StaportPdfReportService reportService) {
        this.marcheService = marcheService;
        this.prefinancementService = prefinancementService;
        this.droitConstateService = droitConstateService;
        this.factoringService = factoringService;
        this.decompteRepository = decompteRepository;
        this.marcheRepository = marcheRepository;
        this.etatParMarchePdfService = etatParMarchePdfService;
        this.reportService = reportService;
    }

    /** Dossier d'un seul marché (actif ou archivé). */
    @Transactional(readOnly = true)
    public byte[] exporterDossier(Long marcheId) {
        Donnees donnees = charger(marcheService.findOrThrow(marcheId));
        return generer("Dossier du marché " + donnees.marche().getNumero(), (doc, writer) -> ecrireDossier(doc, writer, donnees));
    }

    /**
     * Export global : un sommaire (reste à payer de chaque marché actif) puis le dossier de chaque marché
     * actif, par numéro de marché, chaque dossier commençant sur une nouvelle page.
     */
    @Transactional(readOnly = true)
    public byte[] exporterDossiersMarchesActifs() {
        List<Donnees> dossiers = marcheRepository
                .findAll((root, query, cb) -> cb.isTrue(root.get("actif")), Sort.by("numero")).stream()
                .map(this::charger)
                .toList();
        return generer("Dossiers des marchés actifs", (doc, writer) -> {
            ecrireSommaire(doc, dossiers);
            for (Donnees dossier : dossiers) {
                doc.newPage();
                ecrireDossier(doc, writer, dossier);
            }
        });
    }

    private record Donnees(Marche marche, List<EtatParMarchePdfService.Ligne> prefinancements,
                           List<EtatParMarchePdfService.Ligne> droitsConstates,
                           List<EtatParMarchePdfService.Ligne> factorings, List<Decompte> decomptes) {
    }

    private Donnees charger(Marche marche) {
        Long id = marche.getId();
        return new Donnees(marche,
                prefinancementService.lignesEtatMarche(id),
                droitConstateService.lignesEtatMarche(id),
                factoringService.lignesEtatMarche(id),
                decompteRepository.findByMarcheId(id, Sort.by("dateValeur", "dateEmission")));
    }

    @FunctionalInterface
    private interface Corps {
        void ecrire(Document doc, PdfWriter writer) throws DocumentException;
    }

    private byte[] generer(String titre, Corps corps) {
        try {
            return reportService.generateReport(titre, PageSize.A4.rotate(), (doc, writer) -> {
                try {
                    corps.ecrire(doc, writer);
                } catch (DocumentException e) {
                    throw new RuntimeException("Erreur de génération du contenu du dossier PDF", e);
                }
            });
        } catch (DocumentException e) {
            throw new RuntimeException("Erreur de génération du dossier PDF", e);
        }
    }

    /** Fiche puis une section par page ; une section sans donnée est omise. */
    private void ecrireDossier(Document doc, PdfWriter writer, Donnees d) throws DocumentException {
        ecrireFiche(doc, d.marche());
        section(doc, "Préfinancements", d.prefinancements().isEmpty(),
                () -> etatParMarchePdfService.ecrire(doc, writer, d.prefinancements()));
        section(doc, "Droits constatés", d.droitsConstates().isEmpty(),
                () -> etatParMarchePdfService.ecrire(doc, writer, d.droitsConstates()));
        section(doc, "Factoring", d.factorings().isEmpty(),
                () -> etatParMarchePdfService.ecrire(doc, writer, d.factorings()));
        section(doc, "Décomptes", d.decomptes().isEmpty(), () -> ecrireDecomptes(doc, d.decomptes()));
    }

    private static BigDecimal reste(List<EtatParMarchePdfService.Ligne> lignes) {
        return lignes.stream()
                .map(l -> (l.montant() == null ? BigDecimal.ZERO : l.montant()).multiply(BigDecimal.valueOf(l.deblocage() ? 1 : -1)))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private static void ecrireSommaire(Document doc, List<Donnees> dossiers) throws DocumentException {
        Paragraph titre = new Paragraph("Sommaire — marchés actifs", F_TITRE);
        titre.setAlignment(Element.ALIGN_CENTER);
        doc.add(titre);
        Paragraph sous = new Paragraph("Exporté le " + LocalDate.now().format(DATE_FMT) + "  •  " + dossiers.size()
                + " marché(s)  •  Reste à payer = déblocages − remboursements, tous statuts compris", F_SOUS_TITRE);
        sous.setAlignment(Element.ALIGN_CENTER);
        sous.setSpacingAfter(10f);
        doc.add(sous);

        if (dossiers.isEmpty()) {
            doc.add(new Paragraph("Aucun marché actif.", F_SOUS_TITRE));
            return;
        }
        PdfPTable table = new PdfPTable(LARGEURS_SOMMAIRE);
        table.setWidthPercentage(100);
        table.setHeaderRows(1);
        table.setSplitLate(false);
        for (int i = 0; i < ENTETES_SOMMAIRE.length; i++) {
            PdfPCell c = new PdfPCell(new Phrase(ENTETES_SOMMAIRE[i], F_ENTETE));
            c.setBackgroundColor(BLEU);
            c.setBorderColor(BLEU);
            c.setPadding(4f);
            c.setHorizontalAlignment(i >= 3 ? Element.ALIGN_RIGHT : Element.ALIGN_LEFT);
            table.addCell(c);
        }
        BigDecimal totalPrefi = BigDecimal.ZERO;
        BigDecimal totalDroits = BigDecimal.ZERO;
        BigDecimal totalFactoring = BigDecimal.ZERO;
        for (int i = 0; i < dossiers.size(); i++) {
            Donnees d = dossiers.get(i);
            Marche m = d.marche();
            BigDecimal prefi = reste(d.prefinancements());
            BigDecimal droits = reste(d.droitsConstates());
            BigDecimal factoring = reste(d.factorings());
            totalPrefi = totalPrefi.add(prefi);
            totalDroits = totalDroits.add(droits);
            totalFactoring = totalFactoring.add(factoring);
            Color fond = i % 2 == 0 ? Color.WHITE : ZEBRA;
            table.addCell(cellule(m.getNumero(), F_CELLULE, fond, Element.ALIGN_LEFT, false));
            table.addCell(cellule(m.getNom(), F_CELLULE, fond, Element.ALIGN_LEFT, false));
            table.addCell(cellule(m.getBanque() == null ? null : m.getBanque().getNom(), F_CELLULE, fond, Element.ALIGN_LEFT, false));
            table.addCell(cellule(m.getMontant() == null ? null : MontantFormatter.format(m.getMontant()), F_CELLULE, fond, Element.ALIGN_RIGHT, true));
            table.addCell(cellule(MontantFormatter.format(prefi), F_CELLULE, fond, Element.ALIGN_RIGHT, true));
            table.addCell(cellule(MontantFormatter.format(droits), F_CELLULE, fond, Element.ALIGN_RIGHT, true));
            table.addCell(cellule(MontantFormatter.format(factoring), F_CELLULE, fond, Element.ALIGN_RIGHT, true));
        }
        PdfPCell total = new PdfPCell(new Phrase("Total", F_TOTAL));
        total.setColspan(4);
        for (PdfPCell c : List.of(total, celluleTotal(totalPrefi), celluleTotal(totalDroits), celluleTotal(totalFactoring))) {
            c.setBackgroundColor(BLEU_CLAIR);
            c.setBorderColor(GRIS_BORDURE);
            c.setBorderWidth(0.5f);
            c.setPadding(5f);
            table.addCell(c);
        }
        doc.add(table);
    }

    private static PdfPCell celluleTotal(BigDecimal montant) {
        PdfPCell c = new PdfPCell(new Phrase(MontantFormatter.format(montant), F_TOTAL));
        c.setHorizontalAlignment(Element.ALIGN_RIGHT);
        return c;
    }

    @FunctionalInterface
    private interface Contenu {
        void ecrire() throws DocumentException;
    }

    /** Nouvelle page, titre de section puis contenu ; rien n'est écrit si la section est vide. */
    private static void section(Document doc, String titre, boolean vide, Contenu contenu)
            throws DocumentException {
        if (vide) {
            return;
        }
        doc.newPage();
        Paragraph p = new Paragraph(titre, F_SECTION);
        p.setSpacingAfter(2f);
        doc.add(p);
        contenu.ecrire();
    }

    private static void ecrireFiche(Document doc, Marche marche) throws DocumentException {
        Paragraph titre = new Paragraph("Dossier du marché " + marche.getNumero() + " — " + marche.getNom(), F_TITRE);
        titre.setAlignment(Element.ALIGN_CENTER);
        doc.add(titre);
        Paragraph sous = new Paragraph("Exporté le " + LocalDate.now().format(DATE_FMT), F_SOUS_TITRE);
        sous.setAlignment(Element.ALIGN_CENTER);
        sous.setSpacingAfter(12f);
        doc.add(sous);

        Paragraph section = new Paragraph("Fiche du marché", F_SECTION);
        section.setSpacingAfter(6f);
        doc.add(section);

        PdfPTable table = new PdfPTable(new float[]{30, 70});
        table.setWidthPercentage(60);
        table.setHorizontalAlignment(Element.ALIGN_LEFT);
        ligneFiche(table, "Numéro", marche.getNumero());
        ligneFiche(table, "Nom", marche.getNom());
        ligneFiche(table, "Maître d'ouvrage", marche.getMaitreDouvrage());
        ligneFiche(table, "Banque", marche.getBanque() == null ? null : marche.getBanque().getNom());
        ligneFiche(table, "Montant du marché", marche.getMontant() == null ? null : MontantFormatter.format(marche.getMontant()) + " MAD");
        ligneFiche(table, "Début des travaux", date(marche.getDateDebutDesTravaux()));
        ligneFiche(table, "Achèvement des travaux", date(marche.getDateDAchievementDesTravaux()));
        ligneFiche(table, "Statut", marche.isActif() ? "Actif" : "Archivé");
        doc.add(table);
    }

    private static void ligneFiche(PdfPTable table, String libelle, String valeur) {
        PdfPCell l = new PdfPCell(new Phrase(libelle, F_LIBELLE));
        l.setBackgroundColor(GRIS_FOND);
        l.setBorderColor(GRIS_BORDURE);
        l.setPadding(6f);
        table.addCell(l);
        PdfPCell v = new PdfPCell(new Phrase(valeur == null || valeur.isBlank() ? VIDE : valeur, F_VALEUR));
        v.setBorderColor(GRIS_BORDURE);
        v.setPadding(6f);
        table.addCell(v);
    }

    private static void ecrireDecomptes(Document doc, List<Decompte> decomptes) throws DocumentException {
        PdfPTable table = new PdfPTable(LARGEURS_DECOMPTES);
        table.setWidthPercentage(100);
        table.setSpacingBefore(8f);
        table.setHeaderRows(1);
        table.setSplitLate(false);

        for (int i = 0; i < ENTETES_DECOMPTES.length; i++) {
            PdfPCell c = new PdfPCell(new Phrase(ENTETES_DECOMPTES[i], F_ENTETE));
            c.setBackgroundColor(BLEU);
            c.setBorderColor(BLEU);
            c.setPadding(4f);
            c.setHorizontalAlignment(i == 3 ? Element.ALIGN_RIGHT : i >= 4 ? Element.ALIGN_CENTER : Element.ALIGN_LEFT);
            table.addCell(c);
        }

        List<Decompte> triees = decomptes.stream()
                .sorted(Comparator.comparing(Decompte::getDateValeur, Comparator.nullsLast(Comparator.naturalOrder()))
                        .thenComparing(Decompte::getDateEmission, Comparator.nullsLast(Comparator.naturalOrder())))
                .toList();
        BigDecimal total = BigDecimal.ZERO;
        for (int i = 0; i < triees.size(); i++) {
            Decompte d = triees.get(i);
            total = total.add(d.getMontant() == null ? BigDecimal.ZERO : d.getMontant());
            Color fond = i % 2 == 0 ? Color.WHITE : ZEBRA;
            boolean paye = d.getStatus() == Status.PAYE;
            table.addCell(cellule(d.getLibelle(), F_CELLULE, fond, Element.ALIGN_LEFT, false));
            table.addCell(cellule(d.getObservation(), F_CELLULE, fond, Element.ALIGN_LEFT, false));
            table.addCell(cellule(d.getBanqueEncaissement() == null ? null : d.getBanqueEncaissement().getNom(), F_CELLULE, fond, Element.ALIGN_LEFT, false));
            table.addCell(cellule(d.getMontant() == null ? null : MontantFormatter.format(d.getMontant()), F_CELLULE, fond, Element.ALIGN_RIGHT, true));
            table.addCell(cellule(date(d.getDateEmission()), F_CELLULE, fond, Element.ALIGN_CENTER, true));
            table.addCell(cellule(date(d.getDateOperation()), F_CELLULE, fond, Element.ALIGN_CENTER, true));
            table.addCell(cellule(date(d.getDateValeur()), F_CELLULE, fond, Element.ALIGN_CENTER, true));
            table.addCell(cellule(paye ? "PAYÉ" : "PRÉVU", paye ? F_PAYE : F_PREVU, fond, Element.ALIGN_CENTER, true));
        }

        PdfPCell libelleTotal = new PdfPCell(new Phrase("Total — " + triees.size() + " décompte(s)", F_TOTAL));
        libelleTotal.setColspan(3);
        PdfPCell montantTotal = new PdfPCell(new Phrase(MontantFormatter.format(total), F_TOTAL));
        montantTotal.setHorizontalAlignment(Element.ALIGN_RIGHT);
        PdfPCell reste = new PdfPCell(new Phrase(""));
        reste.setColspan(4);
        for (PdfPCell c : List.of(libelleTotal, montantTotal, reste)) {
            c.setBackgroundColor(BLEU_CLAIR);
            c.setBorderColor(GRIS_BORDURE);
            c.setBorderWidth(0.5f);
            c.setPadding(5f);
            table.addCell(c);
        }
        doc.add(table);
    }

    private static PdfPCell cellule(String texte, Font police, Color fond, int alignement, boolean noWrap) {
        PdfPCell cell = new PdfPCell(new Phrase(texte == null || texte.isBlank() ? VIDE : texte, police));
        cell.setBackgroundColor(fond);
        cell.setBorderColor(GRIS_BORDURE);
        cell.setBorderWidth(0.5f);
        cell.setPadding(4f);
        cell.setHorizontalAlignment(alignement);
        cell.setVerticalAlignment(Element.ALIGN_MIDDLE);
        cell.setNoWrap(noWrap);
        return cell;
    }

    private static String date(LocalDate d) {
        return d == null ? null : d.format(DATE_FMT);
    }
}
