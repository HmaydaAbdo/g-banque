package staport.finance.gBanque.demandesCaution.lot;

import org.apache.poi.ooxml.POIXMLException;
import org.apache.poi.openxml4j.exceptions.OpenXML4JException;
import org.apache.poi.openxml4j.exceptions.NotOfficeXmlFileException;
import org.apache.poi.openxml4j.opc.OPCPackage;
import org.apache.poi.openxml4j.opc.PackageAccess;
import org.apache.poi.ss.usermodel.RichTextString;
import org.apache.poi.util.XMLHelper;
import org.apache.poi.xssf.eventusermodel.XSSFReader;
import org.apache.poi.xssf.model.SharedStrings;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import staport.finance.gBanque.demandesCaution.lot.FichierExcelLu.Cellule;
import staport.finance.gBanque.demandesCaution.lot.FichierExcelLu.LigneBrute;
import staport.finance.gBanque.exception.customExceptions.ValidationException;

import javax.xml.stream.XMLStreamConstants;
import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Lecture en flux du fichier Excel d'import. Un classeur alourdi par des cellules vides mises en forme
 * peut peser plusieurs centaines de Mo décompressé : la feuille est donc parcourue élément par élément
 * (jamais chargée en mémoire) et la lecture s'arrête dès que les lignes de données sont terminées.
 *
 * <p>Le fichier doit être sur disque : une ouverture depuis un flux obligerait à décompresser toute la
 * feuille en mémoire.
 */
@Component
class LecteurFichierDemandesExcel {

    private static final Logger log = LoggerFactory.getLogger(LecteurFichierDemandesExcel.class);

    /** Nombre maximal de lignes de données acceptées dans un fichier. */
    static final int LIGNES_MAX = 500;
    /** L'en-tête doit se trouver dans les premières lignes (une ligne de titre peut le précéder). */
    private static final int LIGNES_ENTETE_MAX = 30;
    /** Au-delà de ce nombre de lignes vides consécutives, les données sont considérées terminées. */
    private static final int LIGNES_VIDES_FIN = 50;
    private static final String NOM_FEUILLE_MODELE = "Demandes";

    FichierExcelLu lire(File fichier) {
        try (OPCPackage paquet = OPCPackage.open(fichier, PackageAccess.READ)) {
            XSSFReader lecteur = new XSSFReader(paquet);
            SharedStrings chaines = lecteur.getSharedStringsTable();
            XSSFReader.SheetIterator feuilles = (XSSFReader.SheetIterator) lecteur.getSheetsData();
            InputStream feuille = null;
            while (feuilles.hasNext()) {
                InputStream courante = feuilles.next();
                if (feuille == null || NOM_FEUILLE_MODELE.equalsIgnoreCase(feuilles.getSheetName())) {
                    if (feuille != null) {
                        feuille.close();
                    }
                    feuille = courante;
                    if (NOM_FEUILLE_MODELE.equalsIgnoreCase(feuilles.getSheetName())) {
                        break;
                    }
                } else {
                    courante.close();
                }
            }
            if (feuille == null) {
                throw new ValidationException("Le classeur ne contient aucune feuille.");
            }
            try (InputStream flux = feuille) {
                return parcourir(flux, chaines);
            }
        } catch (NotOfficeXmlFileException | OpenXML4JException | POIXMLException ex) {
            log.warn("Fichier d'import illisible : {}", ex.getMessage());
            throw new ValidationException("Le fichier n'est pas un classeur Excel (.xlsx) valide. "
                    + "Enregistrez-le au format « Classeur Excel (.xlsx) » puis réessayez.");
        } catch (IOException | XMLStreamException ex) {
            log.warn("Lecture du fichier d'import impossible : {}", ex.getMessage());
            throw new ValidationException("Le fichier est illisible ou trop alourdi. Ouvrez-le dans Excel, "
                    + "supprimez les lignes vides sous les données, puis enregistrez-le de nouveau.");
        }
    }

    private FichierExcelLu parcourir(InputStream flux, SharedStrings chaines) throws XMLStreamException {
        XMLStreamReader xml = XMLHelper.newXMLInputFactory().createXMLStreamReader(flux);
        Map<ColonneImportDemande, Integer> colonnes = new EnumMap<>(ColonneImportDemande.class);
        List<String> ignorees = new ArrayList<>();
        List<LigneBrute> lignes = new ArrayList<>();
        Map<Integer, Cellule> cellules = new HashMap<>();
        int numeroLigne = 0;
        int lignesVides = 0;
        try {
            while (xml.hasNext()) {
                int evenement = xml.next();
                if (evenement == XMLStreamConstants.START_ELEMENT) {
                    String nom = xml.getLocalName();
                    if ("row".equals(nom)) {
                        String reference = xml.getAttributeValue(null, "r");
                        numeroLigne = reference != null ? Integer.parseInt(reference) : numeroLigne + 1;
                        cellules = new HashMap<>();
                    } else if ("c".equals(nom)) {
                        lireCellule(xml, chaines, cellules);
                    }
                } else if (evenement == XMLStreamConstants.END_ELEMENT && "row".equals(xml.getLocalName())) {
                    if (colonnes.isEmpty()) {
                        if (numeroLigne > LIGNES_ENTETE_MAX) {
                            break;
                        }
                        reconnaitreEntete(cellules, colonnes, ignorees);
                        continue;
                    }
                    LigneBrute ligne = ligneDeDonnees(numeroLigne, cellules, colonnes);
                    if (ligne == null) {
                        if (++lignesVides >= LIGNES_VIDES_FIN) {
                            break;
                        }
                        continue;
                    }
                    lignesVides = 0;
                    if (lignes.size() >= LIGNES_MAX) {
                        throw new ValidationException("Le fichier contient plus de " + LIGNES_MAX
                                + " lignes de demandes. Importez-le en plusieurs fois.");
                    }
                    lignes.add(ligne);
                }
            }
        } finally {
            xml.close();
        }
        return new FichierExcelLu(colonnes, ignorees, lignes);
    }

    /** Une ligne est l'en-tête si elle contient au moins deux libellés de colonnes connus. */
    private void reconnaitreEntete(Map<Integer, Cellule> cellules, Map<ColonneImportDemande, Integer> colonnes,
                                   List<String> ignorees) {
        Map<ColonneImportDemande, Integer> trouvees = new EnumMap<>(ColonneImportDemande.class);
        List<String> inconnues = new ArrayList<>();
        cellules.entrySet().stream().sorted(Map.Entry.comparingByKey()).forEach(entree -> {
            String texte = entree.getValue().texte();
            if (texte == null || texte.isBlank()) {
                return;
            }
            var colonne = ColonneImportDemande.depuisEntete(texte);
            if (colonne.isPresent() && !trouvees.containsKey(colonne.get())) {
                trouvees.put(colonne.get(), entree.getKey());
            } else {
                inconnues.add(texte.trim());
            }
        });
        if (trouvees.size() >= 2) {
            colonnes.putAll(trouvees);
            ignorees.addAll(inconnues);
        }
    }

    /** Valeurs des colonnes reconnues, ou {@code null} si la ligne n'en porte aucune. */
    private LigneBrute ligneDeDonnees(int numero, Map<Integer, Cellule> cellules, Map<ColonneImportDemande, Integer> colonnes) {
        Map<ColonneImportDemande, Cellule> valeurs = new EnumMap<>(ColonneImportDemande.class);
        boolean contenu = false;
        for (var colonne : colonnes.entrySet()) {
            Cellule cellule = cellules.get(colonne.getValue());
            if (cellule != null && !cellule.vide()) {
                valeurs.put(colonne.getKey(), cellule);
                contenu = true;
            }
        }
        return contenu ? new LigneBrute(numero, valeurs) : null;
    }

    private void lireCellule(XMLStreamReader xml, SharedStrings chaines, Map<Integer, Cellule> cellules) throws XMLStreamException {
        String reference = xml.getAttributeValue(null, "r");
        String type = xml.getAttributeValue(null, "t");
        String valeur = null;
        StringBuilder enLigne = new StringBuilder();
        while (xml.hasNext()) {
            int evenement = xml.next();
            if (evenement == XMLStreamConstants.START_ELEMENT) {
                String nom = xml.getLocalName();
                if ("v".equals(nom)) {
                    valeur = xml.getElementText();
                } else if ("t".equals(nom)) {
                    enLigne.append(xml.getElementText());
                }
            } else if (evenement == XMLStreamConstants.END_ELEMENT && "c".equals(xml.getLocalName())) {
                break;
            }
        }
        if (reference == null) {
            return;
        }
        Cellule cellule = convertir(type, valeur, enLigne, chaines);
        if (cellule != null) {
            cellules.put(indexColonne(reference), cellule);
        }
    }

    private Cellule convertir(String type, String valeur, StringBuilder enLigne, SharedStrings chaines) {
        if ("inlineStr".equals(type)) {
            return new Cellule(enLigne.toString(), null);
        }
        if (valeur == null) {
            return null;
        }
        if ("s".equals(type)) {
            RichTextString texte = chaines.getItemAt(Integer.parseInt(valeur.trim()));
            return new Cellule(texte != null ? texte.getString() : null, null);
        }
        if ("str".equals(type)) {
            return new Cellule(valeur, null);
        }
        if ("b".equals(type)) {
            return new Cellule("1".equals(valeur.trim()) ? "VRAI" : "FAUX", null);
        }
        if ("e".equals(type)) {
            return null;
        }
        try {
            return new Cellule(valeur, Double.valueOf(valeur.trim()));
        } catch (NumberFormatException ex) {
            return new Cellule(valeur, null);
        }
    }

    /** « C12 » → 2 (index de colonne à partir de 0). */
    private static int indexColonne(String reference) {
        int index = 0;
        for (int i = 0; i < reference.length() && Character.isLetter(reference.charAt(i)); i++) {
            index = index * 26 + (Character.toUpperCase(reference.charAt(i)) - 'A' + 1);
        }
        return index - 1;
    }
}
