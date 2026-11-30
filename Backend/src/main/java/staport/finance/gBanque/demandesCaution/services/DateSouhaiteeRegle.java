package staport.finance.gBanque.demandesCaution.services;

import org.springframework.stereotype.Component;
import staport.finance.gBanque.demandesCaution.config.services.IDemandeCautionParametresService;
import staport.finance.gBanque.demandesCaution.dtos.response.CompteAReboursDto;
import staport.finance.gBanque.demandesCaution.dtos.response.DateSouhaiteeProposeeDto;
import staport.finance.gBanque.demandesCaution.enums.UrgenceOuverture;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/**
 * Règle de la date souhaitée de réception d'une caution (GBAN-80) : la caution doit arriver avant l'ouverture de
 * l'appel d'offres pour que le dossier puisse être soumis. Seule source de cette règle : le formulaire, l'import Excel
 * et le modèle Excel passent tous par elle.
 *
 * <ul>
 *   <li>Date proposée = ouverture − N jours ouvrés (N : paramètre des cautions ; samedis et dimanches exclus, jours
 *       fériés pas encore pris en compte, voir GBAN-82).</li>
 *   <li>Si cette date est déjà passée : prochain jour ouvré après aujourd'hui, au plus tard la veille ouvrée de
 *       l'ouverture, jamais avant aujourd'hui ; la demande est alors urgente.</li>
 *   <li>Une demande est urgente quand sa date souhaitée est postérieure à ouverture − N jours ouvrés. L'urgence se
 *       déduit des dates, elle n'est jamais enregistrée.</li>
 *   <li>Compte à rebours (GBAN-81) : jours calendaires jusqu'à l'ouverture ; urgent quand l'ouverture tombe dans les
 *       N prochains jours ouvrés (aujourd'hui compris), dépassé quand elle est passée.</li>
 * </ul>
 */
@Component
public class DateSouhaiteeRegle {

    private final IDemandeCautionParametresService parametres;

    public DateSouhaiteeRegle(IDemandeCautionParametresService parametres) {
        this.parametres = parametres;
    }

    /** Date souhaitée proposée pour une ouverture donnée, avec le délai en vigueur et la date du jour. */
    public DateSouhaiteeProposeeDto proposer(LocalDate ouverture) {
        int delai = parametres.delaiJoursOuvres();
        LocalDate aujourdhui = LocalDate.now();
        LocalDate date = proposer(ouverture, delai, aujourdhui);
        return new DateSouhaiteeProposeeDto(date, estUrgente(ouverture, date, delai), delai,
                compteARebours(ouverture, delai, aujourdhui));
    }

    /** Compte à rebours avant une ouverture, avec le délai en vigueur ; {@code null} sans date d'ouverture. */
    public CompteAReboursDto compteARebours(LocalDate ouverture) {
        return ouverture == null ? null : compteARebours(ouverture, parametres.delaiJoursOuvres(), LocalDate.now());
    }

    /** Vrai si la date souhaitée laisse moins que le délai en vigueur avant l'ouverture. */
    public boolean estUrgente(LocalDate ouverture, LocalDate souhaitee) {
        return estUrgente(ouverture, souhaitee, parametres.delaiJoursOuvres());
    }

    public int delaiJoursOuvres() {
        return parametres.delaiJoursOuvres();
    }

    static LocalDate proposer(LocalDate ouverture, int delai, LocalDate aujourdhui) {
        LocalDate cible = moinsJoursOuvres(ouverture, delai);
        if (!cible.isBefore(aujourdhui)) {
            return cible;
        }
        LocalDate prochain = plusJoursOuvres(aujourdhui, 1);
        LocalDate veille = moinsJoursOuvres(ouverture, 1);
        LocalDate date = prochain.isBefore(veille) ? prochain : veille;
        return date.isBefore(aujourdhui) ? aujourdhui : date;
    }

    static CompteAReboursDto compteARebours(LocalDate ouverture, int delai, LocalDate aujourdhui) {
        long jours = ChronoUnit.DAYS.between(aujourdhui, ouverture);
        UrgenceOuverture urgence = ouverture.isBefore(aujourdhui) ? UrgenceOuverture.DEPASSEE
                : ouverture.isAfter(plusJoursOuvres(aujourdhui, delai)) ? UrgenceOuverture.DANS_LES_DELAIS
                : UrgenceOuverture.URGENTE;
        return new CompteAReboursDto(jours, urgence);
    }

    static boolean estUrgente(LocalDate ouverture, LocalDate souhaitee, int delai) {
        return ouverture != null && souhaitee != null && souhaitee.isAfter(moinsJoursOuvres(ouverture, delai));
    }

    static boolean estOuvre(LocalDate date) {
        DayOfWeek jour = date.getDayOfWeek();
        return jour != DayOfWeek.SATURDAY && jour != DayOfWeek.SUNDAY;
    }

    static LocalDate moinsJoursOuvres(LocalDate date, int jours) {
        LocalDate resultat = date;
        int restants = jours;
        while (restants > 0) {
            resultat = resultat.minusDays(1);
            if (estOuvre(resultat)) restants--;
        }
        return resultat;
    }

    static LocalDate plusJoursOuvres(LocalDate date, int jours) {
        LocalDate resultat = date;
        int restants = jours;
        while (restants > 0) {
            resultat = resultat.plusDays(1);
            if (estOuvre(resultat)) restants--;
        }
        return resultat;
    }
}
