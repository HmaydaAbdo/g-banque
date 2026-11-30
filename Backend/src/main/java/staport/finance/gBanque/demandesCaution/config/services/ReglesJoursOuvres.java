package staport.finance.gBanque.demandesCaution.config.services;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import staport.finance.gBanque.demandesCaution.config.repositories.FeteFerieeConfirmationRepository;
import staport.finance.gBanque.demandesCaution.config.repositories.FeteFerieeRepository;
import staport.finance.gBanque.demandesCaution.config.repositories.JourFeriePonctuelRepository;

/**
 * Délai avant l'ouverture et calendrier des jours fériés en vigueur (GBAN-80, GBAN-82), lus une seule fois par
 * requête HTTP : une liste de demandes calcule le compte à rebours de chaque ligne sans relire la base à chaque ligne.
 * Hors requête HTTP (traitement planifié, test), chaque appel relit la base.
 */
@Component
public class ReglesJoursOuvres {

    /** Délai en jours ouvrés et jours fériés à exclure. */
    public record Regles(int delai, CalendrierJoursFeries calendrier) {
    }

    private static final String ATTRIBUT = ReglesJoursOuvres.class.getName();

    private final IDemandeCautionParametresService parametres;
    private final FeteFerieeRepository fetes;
    private final FeteFerieeConfirmationRepository confirmations;
    private final JourFeriePonctuelRepository ponctuels;

    public ReglesJoursOuvres(IDemandeCautionParametresService parametres, FeteFerieeRepository fetes,
                             FeteFerieeConfirmationRepository confirmations, JourFeriePonctuelRepository ponctuels) {
        this.parametres = parametres;
        this.fetes = fetes;
        this.confirmations = confirmations;
        this.ponctuels = ponctuels;
    }

    public Regles courantes() {
        RequestAttributes requete = RequestContextHolder.getRequestAttributes();
        if (requete == null) {
            return new Regles(parametres.delaiJoursOuvres(), chargerCalendrier());
        }
        Object memorise = requete.getAttribute(ATTRIBUT, RequestAttributes.SCOPE_REQUEST);
        if (memorise instanceof Regles regles) {
            return regles;
        }
        Regles regles = new Regles(parametres.delaiJoursOuvres(), chargerCalendrier());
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

    @Transactional(readOnly = true)
    public CalendrierJoursFeries chargerCalendrier() {
        return CalendrierJoursFeries.of(
                fetes.findAll().stream().map(f -> new CalendrierJoursFeries.Fete(f.getId(), f.getLibelle(), f.getType(),
                        f.getMois(), f.getJour(), f.getNombreJours(), f.isActive(), f.getOrdre())).toList(),
                confirmations.findAllAvecFete().stream().map(c -> new CalendrierJoursFeries.Confirmation(
                        c.getFete().getId(), c.getAnneeHegire(), c.getPremierJour())).toList(),
                ponctuels.findAll().stream().map(p -> new CalendrierJoursFeries.Ponctuel(p.getId(), p.getDate(),
                        p.getLibelle())).toList());
    }
}
