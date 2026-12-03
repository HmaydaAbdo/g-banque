package staport.finance.gBanque.marches.service;

import com.lowagie.text.Document;
import com.lowagie.text.DocumentException;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.PageSize;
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
import staport.finance.gBanque.reports.charte.Charte;
import staport.finance.gBanque.reports.charte.Charte.Ton;
import staport.finance.gBanque.reports.service.EtatParMarchePdfService;
import staport.finance.gBanque.reports.service.StaportPdfReportService;
import staport.finance.gBanque.reports.utils.MontantFormatter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;

/**
 * Dossier PDF d'un marché, dans la charte commune : fiche compacte du marché puis, à la suite,
 * préfinancements, droits constatés, factoring et décomptes. Une section sans donnée pour le marché est
 * omise. Dans l'export global, chaque marché commence sur une nouvelle page, après un sommaire.
 *
 * <p>Ce service n'est référencé que par le contrôleur : il peut donc dépendre des services des autres
 * modules sans créer de cycle de beans avec {@code MarcheService}.
 */
@Service
public class MarcheDossierPdfService {

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final float TAILLE = 8f;
    private static final Font F_CELLULE = Charte.police(TAILLE);
    private static final Font F_TOTAL = Charte.gras(TAILLE);

    private static final String[] ENTETES_DECOMPTES =
            {"Libellé", "Observation", "Banque d'encaissement", "Montant (MAD)", "Date émission", "Date opération", "Date valeur", "Statut"};
    private static final String[] ENTETES_SOMMAIRE = {"N° marché", "Nom", "Banque", "Montant du marché (MAD)",
            "Reste préfinancement (MAD)", "Reste droits constatés (MAD)", "Reste factoring (MAD)", "Décomptes encaissés (MAD)",
            "Reste à encaisser (MAD)"};
    private static final float[] LARGEURS_SOMMAIRE = {10, 14, 8, 11, 12, 12, 11, 11, 11};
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
            ecrireSommaire(doc, writer, dossiers);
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

    /** Fiche compacte puis les sections à la suite ; une section sans donnée est omise. */
    private void ecrireDossier(Document doc, PdfWriter writer, Donnees d) throws DocumentException {
        ecrireFiche(doc, d.marche());
        section(doc, writer, "Préfinancements", d.prefinancements().isEmpty(),
                () -> etatParMarchePdfService.ecrire(doc, writer, d.prefinancements()));
        section(doc, writer, "Droits constatés", d.droitsConstates().isEmpty(),
                () -> etatParMarchePdfService.ecrire(doc, writer, d.droitsConstates()));
        section(doc, writer, "Factoring", d.factorings().isEmpty(),
                () -> etatParMarchePdfService.ecrire(doc, writer, d.factorings()));
        section(doc, writer, "Décomptes", d.decomptes().isEmpty(), () -> ecrireDecomptes(doc, writer, d.decomptes()));
    }

    private static BigDecimal reste(List<EtatParMarchePdfService.Ligne> lignes) {
        return lignes.stream()
                .map(l -> (l.montant() == null ? BigDecimal.ZERO : l.montant()).multiply(BigDecimal.valueOf(l.deblocage() ? 1 : -1)))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private static void ecrireSommaire(Document doc, PdfWriter writer, List<Donnees> dossiers) throws DocumentException {
        doc.add(Charte.titre("Sommaire — marchés actifs"));
        doc.add(Charte.sousTitre("Exporté le " + LocalDate.now().format(DATE_FMT) + "  •  " + dossiers.size()
                + " marché(s)  •  Reste à payer = déblocages - remboursements, tous statuts compris"
                + "  •  Reste à encaisser = montant du marché - décomptes encaissés"));

        if (dossiers.isEmpty()) {
            doc.add(Charte.sousTitre("Aucun marché actif."));
            return;
        }
        PdfPTable table = Charte.tableau(LARGEURS_SOMMAIRE);
        table.setHeaderRows(1);
        table.setSplitLate(false);
        for (int i = 0; i < ENTETES_SOMMAIRE.length; i++) {
            table.addCell(Charte.entete(ENTETES_SOMMAIRE[i], TAILLE, i >= 3 ? Element.ALIGN_RIGHT : Element.ALIGN_LEFT));
        }
        BigDecimal totalMarches = BigDecimal.ZERO;
        BigDecimal totalPrefi = BigDecimal.ZERO;
        BigDecimal totalDroits = BigDecimal.ZERO;
        BigDecimal totalFactoring = BigDecimal.ZERO;
        BigDecimal totalDecomptes = BigDecimal.ZERO;
        BigDecimal totalResteAEncaisser = BigDecimal.ZERO;
        for (Donnees d : dossiers) {
            Marche m = d.marche();
            BigDecimal prefi = reste(d.prefinancements());
            BigDecimal droits = reste(d.droitsConstates());
            BigDecimal factoring = reste(d.factorings());
            totalMarches = totalMarches.add(m.getMontant() == null ? BigDecimal.ZERO : m.getMontant());
            totalPrefi = totalPrefi.add(prefi);
            totalDroits = totalDroits.add(droits);
            totalFactoring = totalFactoring.add(factoring);
            BigDecimal decomptes = decomptesEncaisses(d.decomptes());
            totalDecomptes = totalDecomptes.add(decomptes);
            BigDecimal resteAEncaisser = m.getMontant() == null ? null : m.getMontant().subtract(decomptes);
            if (resteAEncaisser != null) {
                totalResteAEncaisser = totalResteAEncaisser.add(resteAEncaisser);
            }
            table.addCell(Charte.donnee(m.getNumero(), F_CELLULE, Element.ALIGN_LEFT));
            table.addCell(Charte.donnee(m.getNom(), F_CELLULE, Element.ALIGN_LEFT));
            table.addCell(Charte.donnee(m.getBanque() == null ? null : m.getBanque().getNom(), F_CELLULE, Element.ALIGN_LEFT));
            table.addCell(Charte.donnee(m.getMontant() == null ? null : MontantFormatter.format(m.getMontant()), F_CELLULE, Element.ALIGN_RIGHT));
            table.addCell(celluleReste(prefi));
            table.addCell(celluleReste(droits));
            table.addCell(celluleReste(factoring));
            table.addCell(decomptes.signum() == 0 ? Charte.donnee(null, Charte.discrete(TAILLE), Element.ALIGN_RIGHT)
                    : Charte.donnee(MontantFormatter.format(decomptes), Charte.police(TAILLE, false, Ton.VERT), Element.ALIGN_RIGHT));
            table.addCell(resteAEncaisser == null ? Charte.donnee(null, F_CELLULE, Element.ALIGN_RIGHT) : celluleReste(resteAEncaisser));
        }
        table.addCell(Charte.total("TOTAL — " + dossiers.size() + " marché(s)", F_TOTAL, Element.ALIGN_LEFT, 3));
        for (BigDecimal total : List.of(totalMarches, totalPrefi, totalDroits, totalFactoring, totalDecomptes, totalResteAEncaisser)) {
            table.addCell(Charte.total(MontantFormatter.format(total), F_TOTAL, Element.ALIGN_RIGHT, 1));
        }
        Charte.ajouterAvecTotal(doc, writer, table, 2);
    }

    /** Somme des décomptes au statut Payé (montant encaissé). */
    private static BigDecimal decomptesEncaisses(List<Decompte> decomptes) {
        return decomptes.stream()
                .filter(d -> d.getStatus() == Status.PAYE)
                .map(d -> d.getMontant() == null ? BigDecimal.ZERO : d.getMontant())
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /** Reste à payer ou à encaisser : « — » s'il est nul, sinon vert (positif) ou rouge (négatif). */
    private static PdfPCell celluleReste(BigDecimal reste) {
        boolean nul = reste.signum() == 0;
        return Charte.donnee(nul ? null : MontantFormatter.format(reste),
                nul ? Charte.discrete(TAILLE) : Charte.police(TAILLE, false, Ton.duSigne(reste)), Element.ALIGN_RIGHT);
    }

    @FunctionalInterface
    private interface Contenu {
        void ecrire() throws DocumentException;
    }

    /** Hauteur minimale (intertitre, en-tête et premières lignes) sous laquelle une section passe à la page suivante. */
    private static final float HAUTEUR_MIN_SECTION = 90f;

    /**
     * Intertitre de section puis contenu, à la suite ; rien n'est écrit si la section est vide. Une section
     * qui ne trouverait plus la place de son intertitre et de ses premières lignes commence sur une
     * nouvelle page, pour qu'un intertitre ne reste jamais seul en bas de page.
     */
    private static void section(Document doc, PdfWriter writer, String titre, boolean vide, Contenu contenu)
            throws DocumentException {
        if (vide) {
            return;
        }
        if (writer.getVerticalPosition(true) - doc.bottom() < HAUTEUR_MIN_SECTION) {
            doc.newPage();
        }
        doc.add(Charte.section(titre));
        contenu.ecrire();
    }

    /** Titre du dossier puis fiche du marché sur quatre colonnes (libellé, valeur, libellé, valeur). */
    private static void ecrireFiche(Document doc, Marche marche) throws DocumentException {
        doc.add(Charte.titre("Dossier du marché " + marche.getNumero() + " — " + marche.getNom()));
        doc.add(Charte.sousTitre("Exporté le " + LocalDate.now().format(DATE_FMT)));

        PdfPTable table = Charte.tableau(new float[]{14, 36, 14, 36});
        Charte.ligneFiche(table, "Numéro", marche.getNumero(), 9);
        Charte.ligneFiche(table, "Banque", marche.getBanque() == null ? null : marche.getBanque().getNom(), 9);
        Charte.ligneFiche(table, "Nom", marche.getNom(), 9);
        Charte.ligneFiche(table, "Montant du marché", marche.getMontant() == null ? null : MontantFormatter.format(marche.getMontant()) + " MAD", 9);
        Charte.ligneFiche(table, "Maître d'ouvrage", marche.getMaitreDouvrage(), 9);
        Charte.ligneFiche(table, "Début des travaux", date(marche.getDateDebutDesTravaux()), 9);
        table.addCell(Charte.donnee("Statut", Charte.discrete(9), Element.ALIGN_LEFT));
        table.addCell(Charte.donnee(marche.isActif() ? "Actif" : "Archivé",
                Charte.police(9, true, marche.isActif() ? Ton.VERT : Ton.ROUGE), Element.ALIGN_LEFT));
        Charte.ligneFiche(table, "Achèvement des travaux", date(marche.getDateDAchievementDesTravaux()), 9);
        doc.add(table);
    }

    private static void ecrireDecomptes(Document doc, PdfWriter writer, List<Decompte> decomptes) throws DocumentException {
        PdfPTable table = Charte.tableau(LARGEURS_DECOMPTES);
        table.setHeaderRows(1);
        table.setSplitLate(false);
        for (int i = 0; i < ENTETES_DECOMPTES.length; i++) {
            table.addCell(Charte.entete(ENTETES_DECOMPTES[i], TAILLE,
                    i == 3 ? Element.ALIGN_RIGHT : i >= 4 ? Element.ALIGN_CENTER : Element.ALIGN_LEFT));
        }

        List<Decompte> triees = decomptes.stream()
                .sorted(Comparator.comparing(Decompte::getDateValeur, Comparator.nullsLast(Comparator.naturalOrder()))
                        .thenComparing(Decompte::getDateEmission, Comparator.nullsLast(Comparator.naturalOrder())))
                .toList();
        BigDecimal total = BigDecimal.ZERO;
        for (Decompte d : triees) {
            total = total.add(d.getMontant() == null ? BigDecimal.ZERO : d.getMontant());
            boolean paye = d.getStatus() == Status.PAYE;
            table.addCell(Charte.donnee(d.getLibelle(), F_CELLULE, Element.ALIGN_LEFT));
            table.addCell(Charte.donnee(d.getObservation(), F_CELLULE, Element.ALIGN_LEFT));
            table.addCell(Charte.donnee(d.getBanqueEncaissement() == null ? null : d.getBanqueEncaissement().getNom(), F_CELLULE, Element.ALIGN_LEFT));
            table.addCell(Charte.donnee(d.getMontant() == null ? null : MontantFormatter.format(d.getMontant()), F_CELLULE, Element.ALIGN_RIGHT));
            table.addCell(Charte.donnee(date(d.getDateEmission()), F_CELLULE, Element.ALIGN_CENTER));
            table.addCell(Charte.donnee(date(d.getDateOperation()), F_CELLULE, Element.ALIGN_CENTER));
            table.addCell(Charte.donnee(date(d.getDateValeur()), F_CELLULE, Element.ALIGN_CENTER));
            table.addCell(Charte.donnee(paye ? "Payé" : "Prévu", Charte.police(TAILLE, true, paye ? Ton.VERT : Ton.ROUGE), Element.ALIGN_CENTER));
        }

        table.addCell(Charte.total("TOTAL — " + triees.size() + " décompte(s)", F_TOTAL, Element.ALIGN_LEFT, 3));
        table.addCell(Charte.total(MontantFormatter.format(total), F_TOTAL, Element.ALIGN_RIGHT, 1));
        table.addCell(Charte.total("", F_TOTAL, Element.ALIGN_LEFT, 4));
        Charte.ajouterAvecTotal(doc, writer, table, 2);
    }

    private static String date(LocalDate d) {
        return d == null ? null : d.format(DATE_FMT);
    }
}
