package staport.finance.gBanque.demandesCaution.lot;

import org.apache.poi.ss.usermodel.BorderStyle;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.CreationHelper;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.VerticalAlignment;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Component;
import staport.finance.gBanque.demandesCaution.services.DateSouhaiteeRegle;
import staport.finance.gBanque.exception.customExceptions.FileStorageException;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.LocalDate;

/**
 * Génère le fichier modèle d'import : les en-têtes sont ceux de {@link ColonneImportDemande}, une ligne
 * d'exemple (ignorée à l'import tant qu'elle commence par « EXEMPLE ») montre le format attendu, et une
 * seconde feuille explique chaque colonne.
 */
@Component
class ModeleImportExcelGenerateur {

    /** Préfixe de la ligne d'exemple du modèle : l'import ignore toute ligne dont le numéro commence ainsi. */
    static final String MARQUEUR_EXEMPLE = "EXEMPLE";

    private final DateSouhaiteeRegle dateSouhaiteeRegle;

    ModeleImportExcelGenerateur(DateSouhaiteeRegle dateSouhaiteeRegle) {
        this.dateSouhaiteeRegle = dateSouhaiteeRegle;
    }

    byte[] generer() {
        try (Workbook classeur = new XSSFWorkbook(); ByteArrayOutputStream sortie = new ByteArrayOutputStream()) {
            CreationHelper aide = classeur.getCreationHelper();
            CellStyle entete = styleEntete(classeur);
            CellStyle date = classeur.createCellStyle();
            date.setDataFormat(aide.createDataFormat().getFormat("dd/mm/yyyy"));
            CellStyle montant = classeur.createCellStyle();
            montant.setDataFormat(aide.createDataFormat().getFormat("#,##0.00"));
            CellStyle exemple = styleExemple(classeur);

            Sheet demandes = classeur.createSheet("Demandes");
            ColonneImportDemande[] colonnes = ColonneImportDemande.values();
            Row ligneEntete = demandes.createRow(0);
            for (int i = 0; i < colonnes.length; i++) {
                var cellule = ligneEntete.createCell(i);
                cellule.setCellValue(colonnes[i].libelle());
                cellule.setCellStyle(entete);
                demandes.setColumnWidth(i, largeur(colonnes[i]));
                // Les saisies futures de la colonne prennent le bon format sans créer de cellules vides.
                switch (colonnes[i]) {
                    case DATE_OUVERTURE, DATE_SOUHAITEE -> demandes.setDefaultColumnStyle(i, date);
                    case BUDGET, MONTANT_DEMANDE -> demandes.setDefaultColumnStyle(i, montant);
                    default -> { }
                }
            }
            ligneEntete.setHeightInPoints(32);
            remplirExemple(demandes, exemple, date, montant, classeur);
            demandes.createFreezePane(0, 1);

            construireModeEmploi(classeur, entete);
            classeur.write(sortie);
            return sortie.toByteArray();
        } catch (IOException ex) {
            throw new FileStorageException("Impossible de générer le fichier modèle.", ex);
        }
    }

    private void remplirExemple(Sheet feuille, CellStyle texte, CellStyle date, CellStyle montant, Workbook classeur) {
        Row ligne = feuille.createRow(1);
        LocalDate ouverture = LocalDate.now().plusDays(30);
        for (ColonneImportDemande colonne : ColonneImportDemande.values()) {
            var cellule = ligne.createCell(colonne.ordinal());
            switch (colonne) {
                case NUMERO_APPEL_OFFRES -> { cellule.setCellValue(MARQUEUR_EXEMPLE + " — à supprimer"); cellule.setCellStyle(texte); }
                case OBJET -> { cellule.setCellValue("Travaux d'élargissement de la RN13 entre les PK 163+500 et 171+000"); cellule.setCellStyle(texte); }
                case BUDGET -> { cellule.setCellValue(44512054.80); cellule.setCellStyle(copie(classeur, montant, texte)); }
                case VILLE_EXECUTION -> { cellule.setCellValue("Meknès"); cellule.setCellStyle(texte); }
                case DATE_OUVERTURE -> { cellule.setCellValue(java.sql.Date.valueOf(ouverture)); cellule.setCellStyle(copie(classeur, date, texte)); }
                case MAITRE_OUVRAGE -> { cellule.setCellValue("DPETL Meknès"); cellule.setCellStyle(texte); }
                case MONTANT_DEMANDE -> { cellule.setCellValue(800000.00); cellule.setCellStyle(copie(classeur, montant, texte)); }
                case DATE_SOUHAITEE -> { cellule.setCellValue(java.sql.Date.valueOf(dateSouhaiteeRegle.proposer(ouverture).dateSouhaitee())); cellule.setCellStyle(copie(classeur, date, texte)); }
            }
        }
    }

    /** Style d'exemple (gris italique) conservant le format de nombre ou de date de la colonne. */
    private CellStyle copie(Workbook classeur, CellStyle format, CellStyle exemple) {
        CellStyle style = classeur.createCellStyle();
        style.cloneStyleFrom(exemple);
        style.setDataFormat(format.getDataFormat());
        return style;
    }

    private void construireModeEmploi(Workbook classeur, CellStyle entete) {
        Sheet feuille = classeur.createSheet("Mode d'emploi");
        String[] titres = {"Colonne", "Obligatoire", "Format", "Remarque"};
        Row ligneTitres = feuille.createRow(0);
        for (int i = 0; i < titres.length; i++) {
            var cellule = ligneTitres.createCell(i);
            cellule.setCellValue(titres[i]);
            cellule.setCellStyle(entete);
        }
        int numero = 1;
        for (ColonneImportDemande colonne : ColonneImportDemande.values()) {
            Row ligne = feuille.createRow(numero++);
            ligne.createCell(0).setCellValue(colonne.libelle());
            ligne.createCell(1).setCellValue(colonne.obligatoire() ? "Oui" : "Non");
            ligne.createCell(2).setCellValue(colonne.format());
            ligne.createCell(3).setCellValue(colonne.aide());
        }
        numero++;
        String[] consignes = {
                "Une ligne = une demande de caution provisoire pour un appel d'offres. L'import ne crée que des cautions provisoires.",
                "Le fichier contient d'autres demandes (définitive, restitution d'avance, retenue de garantie) ? Retirez ces lignes puis importez de nouveau le fichier : elles se créent une par une depuis « Nouvelle demande ».",
                "Les colonnes sont lues dans l'ordre du tableau ci-dessus (7 colonnes, 8 avec la date souhaitée) : les intitulés ne sont pas interprétés, mais toute colonne en trop fait refuser le fichier.",
                "Supprimez la ligne d'exemple avant d'importer (elle est ignorée tant que son numéro commence par « " + MARQUEUR_EXEMPLE + " »).",
                "Le modèle bancaire, son exemple joint et le mode de dépôt se choisissent dans l'application, ligne par ligne.",
                "Un fichier contient au plus 500 lignes."
        };
        for (String consigne : consignes) {
            feuille.createRow(numero++).createCell(0).setCellValue(consigne);
        }
        feuille.setColumnWidth(0, 12000);
        feuille.setColumnWidth(1, 3500);
        feuille.setColumnWidth(2, 9500);
        feuille.setColumnWidth(3, 22000);
    }

    private CellStyle styleEntete(Workbook classeur) {
        CellStyle style = classeur.createCellStyle();
        Font police = classeur.createFont();
        police.setBold(true);
        police.setColor(IndexedColors.WHITE.getIndex());
        style.setFont(police);
        style.setFillForegroundColor(IndexedColors.DARK_BLUE.getIndex());
        style.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        style.setVerticalAlignment(VerticalAlignment.CENTER);
        style.setWrapText(true);
        style.setBorderBottom(BorderStyle.THIN);
        return style;
    }

    private CellStyle styleExemple(Workbook classeur) {
        CellStyle style = classeur.createCellStyle();
        Font police = classeur.createFont();
        police.setItalic(true);
        police.setColor(IndexedColors.GREY_50_PERCENT.getIndex());
        style.setFont(police);
        return style;
    }

    private int largeur(ColonneImportDemande colonne) {
        return switch (colonne) {
            case OBJET -> 16000;
            case MAITRE_OUVRAGE -> 9000;
            case NUMERO_APPEL_OFFRES -> 7500;
            default -> 5500;
        };
    }
}
