package staport.finance.gBanque.demandesCaution.lot;

import java.text.Normalizer;
import java.util.Arrays;
import java.util.Locale;
import java.util.Optional;

/**
 * Colonnes du fichier Excel d'import des demandes de caution. Les libellés sont l'unique source des
 * noms de colonnes : ils servent à générer le fichier modèle et à reconnaître les en-têtes du fichier
 * importé, ce qui les empêche de diverger. Ils reprennent le vocabulaire de l'écran d'un appel d'offres.
 */
public enum ColonneImportDemande {

    NUMERO_APPEL_OFFRES("N° de l'appel d'offres", true, "Texte, 100 caractères maximum",
            "Référence de l'appel d'offres, telle qu'elle figure dans l'avis."),
    OBJET("Objet de l'appel d'offres", true, "Texte, 255 caractères maximum",
            "Objet des travaux."),
    BUDGET("Budget (MAD)", true, "Nombre supérieur à 0, 2 décimales",
            "Budget de l'appel d'offres (montant du marché)."),
    VILLE_EXECUTION("Ville d'exécution", true, "Texte, 100 caractères maximum",
            "Ville où les travaux seront exécutés."),
    DATE_OUVERTURE("Date d'ouverture", true, "Date (jj/mm/aaaa)",
            "Date limite d'acceptation des candidatures."),
    MAITRE_OUVRAGE("Maître d'ouvrage / bénéficiaire", true, "Texte, 255 caractères maximum",
            "Organisme bénéficiaire de la caution."),
    MONTANT_DEMANDE("Montant demandé (MAD)", true, "Nombre supérieur à 0, 2 décimales",
            "Montant de la caution à émettre."),
    DATE_SOUHAITEE("Date souhaitée de réception", false, "Date (jj/mm/aaaa), pas dans le passé",
            "Date à laquelle Marchés souhaite recevoir la caution. Si elle est vide, elle est proposée 2 jours avant l'ouverture.");

    private final String libelle;
    private final boolean obligatoire;
    private final String format;
    private final String aide;

    ColonneImportDemande(String libelle, boolean obligatoire, String format, String aide) {
        this.libelle = libelle;
        this.obligatoire = obligatoire;
        this.format = format;
        this.aide = aide;
    }

    public String libelle() { return libelle; }
    public boolean obligatoire() { return obligatoire; }
    public String format() { return format; }
    public String aide() { return aide; }

    /** Retrouve la colonne d'un en-tête, sans tenir compte des accents, de la casse ni des espaces en trop. */
    public static Optional<ColonneImportDemande> depuisEntete(String entete) {
        String cle = cle(entete);
        return Arrays.stream(values()).filter(colonne -> cle(colonne.libelle).equals(cle)).findFirst();
    }

    static String cle(String texte) {
        if (texte == null) {
            return "";
        }
        String sansAccent = Normalizer.normalize(texte, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        return sansAccent.replace('’', '\'').replace('‘', '\'').replace('`', '\'').replace('º', '°')
                .replace(' ', ' ').replaceAll("\\s+", " ").trim().toLowerCase(Locale.ROOT);
    }
}
