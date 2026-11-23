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
        List<String> entetes = new ArrayList<>();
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
                        lireEntete(cellules, colonnes, entetes);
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
        return new FichierExcelLu(colonnes, entetes, lignes);
    }

    /**
     * La ligne d'en-têtes est la première ligne qui porte au moins deux cellules remplies (une ligne de titre n'en
     * porte qu'une). Les noms ne sont pas interprétés : les colonnes sont lues par position, de A jusqu'à la dernière
     * colonne remplie, et leur nombre doit être exactement celui attendu.
     */
    private void lireEntete(Map<Integer, Cellule> cellules, Map<ColonneImportDemande, Integer> colonnes,
                            List<String> entetes) {
        List<Integer> remplies = cellules.entrySet().stream()
                .filter(entree -> !entree.getValue().vide())
                .map(Map.Entry::getKey)
                .sorted()
                .toList();
        if (remplies.size() < 2) {
            return;
        }
        ColonneImportDemande[] attendues = ColonneImportDemande.values();
        long obligatoires = java.util.Arrays.stream(attendues).filter(ColonneImportDemande::obligatoire).count();
        int nombre = remplies.size();
        if (nombre < obligatoires || nombre > attendues.length || remplies.get(nombre - 1) != nombre - 1) {
            throw new ValidationException("Le fichier doit contenir exactement " + obligatoires + " colonnes, dans l'ordre : "
                    + descriptionOrdre(attendues) + ". Colonnes trouvées : " + nombre + " (en-têtes en ligne "
                    + "remplies de la colonne A à la colonne " + nomColonne(remplies.get(nombre - 1)) + ", sans colonne vide entre elles). "
                    + "Téléchargez le modèle Excel pour reprendre l'ordre exact.");
        }
        for (int i = 0; i < nombre; i++) {
            colonnes.put(attendues[i], i);
            entetes.add(cellules.get(i).texte() != null ? cellules.get(i).texte().trim() : "");
        }
    }

    /** « 1. N° de l'appel d'offres, 2. Objet…, 8. Date souhaitée (facultative) ». */
    private static String descriptionOrdre(ColonneImportDemande[] attendues) {
        StringBuilder texte = new StringBuilder();
        for (int i = 0; i < attendues.length; i++) {
            if (i > 0) {
                texte.append(", ");
            }
            texte.append(i + 1).append(". ").append(attendues[i].libelle()).append(attendues[i].obligatoire() ? "" : " (facultative)");
        }
        return texte.toString();
    }

    /** 0 → « A », 25 → « Z », 26 → « AA ». */
    private static String nomColonne(int index) {
        StringBuilder nom = new StringBuilder();
        for (int i = index + 1; i > 0; i = (i - 1) / 26) {
            nom.insert(0, (char) ('A' + (i - 1) % 26));
        }
        return nom.toString();
    }

    /** Valeurs des colonnes lues, ou {@code null} si la ligne n'en porte aucune ; refuse une donnée hors des colonnes de l'en-tête. */
    private LigneBrute ligneDeDonnees(int numero, Map<Integer, Cellule> cellules, Map<ColonneImportDemande, Integer> colonnes) {
        Map<ColonneImportDemande, Cellule> valeurs = new EnumMap<>(ColonneImportDemande.class);
        boolean contenu = false;
        int colonnesAttendues = colonnes.size();
        for (var cellule : cellules.entrySet()) {
            if (cellule.getKey() >= colonnesAttendues && !cellule.getValue().vide()) {
                throw new ValidationException("Ligne " + numero + " : une donnée figure en colonne " + nomColonne(cellule.getKey())
                        + ", au-delà des " + colonnesAttendues + " colonnes de l'en-tête. Les colonnes en trop sont refusées : "
                        + "supprimez-les, puis réessayez.");
            }
        }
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
