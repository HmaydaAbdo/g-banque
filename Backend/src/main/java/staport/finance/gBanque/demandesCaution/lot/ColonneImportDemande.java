package staport.finance.gBanque.demandesCaution.lot;

import java.text.Normalizer;
import java.util.Locale;

/**
 * Colonnes du fichier Excel d'import des demandes de caution. Le fichier est lu <b>par position</b> : l'ordre
 * de cette énumération (celui du fichier de Finance) fait foi, les noms d'en-têtes du fichier importé ne sont pas
 * interprétés. Les libellés servent à générer le fichier modèle et les messages ; ils reprennent le vocabulaire
 * de l'écran d'un appel d'offres.
 */
public enum ColonneImportDemande {

    NUMERO_APPEL_OFFRES("AO N°", true, "Texte, 100 caractères maximum",
            "Référence de l'appel d'offres, telle qu'elle figure dans l'avis."),
    OBJET("Objet", true, "Texte, 255 caractères maximum",
            "Objet des travaux."),
    VILLE_EXECUTION("Ville d'exécution", true, "Texte, 100 caractères maximum",
            "Ville où les travaux seront exécutés."),
    MONTANT_DEMANDE("Montant de la Caution", true, "Nombre supérieur à 0, 2 décimales",
            "Montant de la caution à émettre."),
    DATE_OUVERTURE("Date d'ouverture", true, "Date (jj/mm/aaaa)",
            "Date limite d'acceptation des candidatures."),
    MAITRE_OUVRAGE("Maître d'Ouvrage", true, "Texte, 255 caractères maximum",
            "Organisme bénéficiaire de la caution."),
    BUDGET("Budget", true, "Nombre supérieur à 0, 2 décimales",
            "Budget de l'appel d'offres (montant du marché)."),
    DATE_SOUHAITEE("Date souhaitée de réception", false, "Date (jj/mm/aaaa), pas dans le passé, avant l'ouverture",
            "Date à laquelle Marchés souhaite recevoir la caution. Si elle est vide, l'application propose la date d'ouverture moins le délai en jours ouvrés fixé dans les paramètres des cautions (samedis, dimanches et jours fériés exclus) ; elle reste modifiable.");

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

    static String cle(String texte) {
        if (texte == null) {
            return "";
        }
        String sansAccent = Normalizer.normalize(texte, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        return sansAccent.replace('’', '\'').replace('‘', '\'').replace('`', '\'').replace('º', '°')
                .replace(' ', ' ').replaceAll("\\s+", " ").trim().toLowerCase(Locale.ROOT);
    }
}
