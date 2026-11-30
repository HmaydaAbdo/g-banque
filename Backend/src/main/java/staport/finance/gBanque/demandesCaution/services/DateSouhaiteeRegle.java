package staport.finance.gBanque.demandesCaution.services;

import org.springframework.stereotype.Component;
import staport.finance.gBanque.demandesCaution.config.services.ReglesJoursOuvres;
import staport.finance.gBanque.demandesCaution.dtos.response.CompteAReboursDto;
import staport.finance.gBanque.demandesCaution.dtos.response.DateSouhaiteeProposeeDto;
import staport.finance.gBanque.demandesCaution.enums.UrgenceOuverture;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/**
 * Règle de la date souhaitée de réception d'une caution (GBAN-80) : la caution doit arriver avant l'ouverture de
 * l'appel d'offres pour que le dossier puisse être soumis. Seule source de cette règle : le formulaire, l'import Excel,
 * le modèle Excel et le recalcul après une modification des jours fériés passent tous par elle.
 *
 * <ul>
 *   <li>Jours ouvrés : du lundi au vendredi, hors jours fériés du calendrier des cautions (GBAN-82).</li>
 *   <li>Date proposée = ouverture − N jours ouvrés (N : paramètre des cautions).</li>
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

    private final ReglesJoursOuvres regles;

    public DateSouhaiteeRegle(ReglesJoursOuvres regles) {
        this.regles = regles;
    }

    /** Date souhaitée proposée pour une ouverture donnée, avec le délai et les jours fériés en vigueur. */
    public DateSouhaiteeProposeeDto proposer(LocalDate ouverture) {
        ReglesJoursOuvres.Regles r = regles.courantes();
        LocalDate aujourdhui = LocalDate.now();
        LocalDate date = proposer(ouverture, r.delai(), aujourdhui, r.calendrier());
        return new DateSouhaiteeProposeeDto(date, estUrgente(ouverture, date, r.delai(), r.calendrier()), r.delai(),
                compteARebours(ouverture, r.delai(), aujourdhui, r.calendrier()));
    }

    /** Compte à rebours avant une ouverture ; {@code null} sans date d'ouverture. */
    public CompteAReboursDto compteARebours(LocalDate ouverture) {
        if (ouverture == null) return null;
        ReglesJoursOuvres.Regles r = regles.courantes();
        return compteARebours(ouverture, r.delai(), LocalDate.now(), r.calendrier());
    }

    /** Vrai si la date souhaitée laisse moins que le délai en vigueur avant l'ouverture. */
    public boolean estUrgente(LocalDate ouverture, LocalDate souhaitee) {
        ReglesJoursOuvres.Regles r = regles.courantes();
        return estUrgente(ouverture, souhaitee, r.delai(), r.calendrier());
    }

    public int delaiJoursOuvres() {
        return regles.courantes().delai();
    }

    public static LocalDate proposer(LocalDate ouverture, int delai, LocalDate aujourdhui, JoursFeries feries) {
        LocalDate cible = moinsJoursOuvres(ouverture, delai, feries);
        if (!cible.isBefore(aujourdhui)) {
            return cible;
        }
        LocalDate prochain = plusJoursOuvres(aujourdhui, 1, feries);
        LocalDate veille = moinsJoursOuvres(ouverture, 1, feries);
        LocalDate date = prochain.isBefore(veille) ? prochain : veille;
        return date.isBefore(aujourdhui) ? aujourdhui : date;
    }

    static CompteAReboursDto compteARebours(LocalDate ouverture, int delai, LocalDate aujourdhui, JoursFeries feries) {
        long jours = ChronoUnit.DAYS.between(aujourdhui, ouverture);
        UrgenceOuverture urgence = ouverture.isBefore(aujourdhui) ? UrgenceOuverture.DEPASSEE
                : ouverture.isAfter(plusJoursOuvres(aujourdhui, delai, feries)) ? UrgenceOuverture.DANS_LES_DELAIS
                : UrgenceOuverture.URGENTE;
        return new CompteAReboursDto(jours, urgence);
    }

    static boolean estUrgente(LocalDate ouverture, LocalDate souhaitee, int delai, JoursFeries feries) {
        return ouverture != null && souhaitee != null && souhaitee.isAfter(moinsJoursOuvres(ouverture, delai, feries));
    }

    static boolean estOuvre(LocalDate date, JoursFeries feries) {
        DayOfWeek jour = date.getDayOfWeek();
        return jour != DayOfWeek.SATURDAY && jour != DayOfWeek.SUNDAY && !feries.estFerie(date);
    }

    static LocalDate moinsJoursOuvres(LocalDate date, int jours, JoursFeries feries) {
        LocalDate resultat = date;
        int restants = jours;
        while (restants > 0) {
            resultat = resultat.minusDays(1);
            if (estOuvre(resultat, feries)) restants--;
        }
        return resultat;
    }

    static LocalDate plusJoursOuvres(LocalDate date, int jours, JoursFeries feries) {
        LocalDate resultat = date;
        int restants = jours;
        while (restants > 0) {
            resultat = resultat.plusDays(1);
            if (estOuvre(resultat, feries)) restants--;
        }
        return resultat;
    }
}
