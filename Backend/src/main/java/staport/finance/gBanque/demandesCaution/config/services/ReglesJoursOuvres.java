package staport.finance.gBanque.demandesCaution.config.services;

import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import staport.finance.gBanque.demandesCaution.services.JoursFeries;

/**
 * Délai avant l'ouverture et jours fériés en vigueur (GBAN-80, GBAN-82, GBAN-89), lus une seule fois par requête
 * HTTP : une liste de demandes calcule le compte à rebours de chaque ligne sans relire la base à chaque ligne.
 * Hors requête HTTP (traitement planifié, test), chaque appel relit la base. Les jours fériés sont ceux enregistrés
 * pour l'année en cours et la suivante ({@link JoursNonOuvresService}).
 */
@Component
public class ReglesJoursOuvres {

    /** Délai en jours ouvrés et jours fériés à exclure. */
    public record Regles(int delai, JoursFeries calendrier) {
    }

    private static final String ATTRIBUT = ReglesJoursOuvres.class.getName();

    private final IDemandeCautionParametresService parametres;
    private final JoursNonOuvresService joursNonOuvres;

    public ReglesJoursOuvres(IDemandeCautionParametresService parametres, JoursNonOuvresService joursNonOuvres) {
        this.parametres = parametres;
        this.joursNonOuvres = joursNonOuvres;
    }

    public Regles courantes() {
        RequestAttributes requete = RequestContextHolder.getRequestAttributes();
        if (requete == null) {
            return charger();
        }
        Object memorise = requete.getAttribute(ATTRIBUT, RequestAttributes.SCOPE_REQUEST);
        if (memorise instanceof Regles regles) {
            return regles;
        }
        Regles regles = charger();
        requete.setAttribute(ATTRIBUT, regles, RequestAttributes.SCOPE_REQUEST);
        return regles;
    }

    /**
     * À appeler après une modification du délai ou du calendrier, pour que la suite de la requête lise la nouvelle
     * version.
     */
    public static void invalider() {
        RequestAttributes requete = RequestContextHolder.getRequestAttributes();
        if (requete != null) {
            requete.removeAttribute(ATTRIBUT, RequestAttributes.SCOPE_REQUEST);
        }
    }

    private Regles charger() {
        return new Regles(parametres.delaiJoursOuvres(), joursNonOuvres.joursFeries());
    }
}
