package staport.finance.gBanque.demandesCaution.config.services;

import staport.finance.gBanque.demandesCaution.config.dtos.FeteFerieeDto;
import staport.finance.gBanque.demandesCaution.config.dtos.JourFerieDto;
import staport.finance.gBanque.demandesCaution.enums.StatutJourFerie;
import staport.finance.gBanque.demandesCaution.enums.TypeFeteFeriee;
import staport.finance.gBanque.demandesCaution.services.JoursFeries;

import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.chrono.HijrahDate;
import java.time.temporal.ChronoField;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Calendrier des jours fériés du domaine Caution (GBAN-82), calculé en mémoire à partir des fêtes, des dates
 * confirmées et des jours ajoutés. Immuable : une modification envisagée produit un nouveau calendrier, ce qui permet
 * de mesurer son effet (aperçu) avant de l'enregistrer.
 *
 * <ul>
 *   <li>Fête civile : chaque année au même jour du calendrier grégorien.</li>
 *   <li>Fête religieuse : date estimée par le calendrier hégirien Umm al-Qura de Java, sauf si l'administrateur a
 *       confirmé la date annoncée pour cette année de l'hégire.</li>
 *   <li>Une fête de plusieurs jours couvre les jours qui suivent son premier jour. Une fête désactivée ne compte pas.</li>
 * </ul>
 */
public final class CalendrierJoursFeries implements JoursFeries {

    public record Fete(Long id, String libelle, TypeFeteFeriee type, int mois, int jour, int nombreJours,
                       boolean active, int ordre) {
    }

    public record Ponctuel(Long id, LocalDate date, String libelle) {
    }

    private record Occurrence(Long feteId, int anneeHegire) {
    }

    private static final String[] MOIS_GREGORIENS = {"janvier", "février", "mars", "avril", "mai", "juin", "juillet",
            "août", "septembre", "octobre", "novembre", "décembre"};
    private static final String[] MOIS_HEGIRIENS = {"Moharram", "Safar", "Rabi’ al-Awwal", "Rabi’ ath-Thani",
            "Joumada al-Oula", "Joumada ath-Thania", "Rajab", "Chaabane", "Ramadan", "Chawwal", "Dhou al-Qi’da",
            "Dhou al-Hijja"};

    private final List<Fete> fetes;
    private final Map<Occurrence, LocalDate> confirmations;
    private final List<Ponctuel> ponctuels;
    private final Map<Integer, List<JourFerieDto>> joursParAnnee = new ConcurrentHashMap<>();
    private final Map<Integer, Set<LocalDate>> datesParAnnee = new ConcurrentHashMap<>();

    /** Une date confirmée : premier jour annoncé d'une fête religieuse pour une année de l'hégire. */
    public record Confirmation(Long feteId, int anneeHegire, LocalDate premierJour) {
    }

    public static CalendrierJoursFeries of(List<Fete> fetes, List<Confirmation> confirmations, List<Ponctuel> ponctuels) {
        Map<Occurrence, LocalDate> parOccurrence = new HashMap<>();
        confirmations.forEach(c -> parOccurrence.put(new Occurrence(c.feteId(), c.anneeHegire()), c.premierJour()));
        return new CalendrierJoursFeries(fetes, parOccurrence, ponctuels);
    }

    @Override
    public boolean estFerie(LocalDate date) {
        return datesParAnnee.computeIfAbsent(date.getYear(), annee -> {
            Set<LocalDate> dates = new HashSet<>();
            joursDeLAnnee(annee).forEach(jour -> dates.add(jour.date()));
            return Set.copyOf(dates);
        }).contains(date);
    }

    /** Jours fériés d'une année grégorienne, par date croissante. */
    public List<JourFerieDto> joursDeLAnnee(int annee) {
        return joursParAnnee.computeIfAbsent(annee, this::calculerAnnee);
    }

    /** Fêtes appliquées chaque année, dans l'ordre d'affichage. */
    public List<FeteFerieeDto> fetes() {
        return fetes.stream().sorted(Comparator.comparingInt(Fete::ordre))
                .map(f -> new FeteFerieeDto(f.id(), f.libelle(), f.type(), repere(f), f.nombreJours(), f.active()))
                .toList();
    }

    public Optional<Fete> fete(Long id) {
        return fetes.stream().filter(f -> f.id().equals(id)).findFirst();
    }

    /** Premier jour estimé d'une fête religieuse pour une année de l'hégire. */
    public static Optional<LocalDate> estimation(Fete fete, int anneeHegire) {
        try {
            return Optional.of(LocalDate.from(HijrahDate.of(anneeHegire, fete.mois(), fete.jour())));
        } catch (DateTimeException horsCalendrier) {
            return Optional.empty();
        }
    }

    /** Même calendrier, avec la date annoncée d'une fête religieuse pour une année de l'hégire. */
    public CalendrierJoursFeries avecConfirmation(Long feteId, int anneeHegire, LocalDate premierJour) {
        Map<Occurrence, LocalDate> copie = new HashMap<>(confirmations);
        copie.put(new Occurrence(feteId, anneeHegire), premierJour);
        return new CalendrierJoursFeries(fetes, copie, ponctuels);
    }

    public CalendrierJoursFeries avecPonctuel(LocalDate date, String libelle) {
        List<Ponctuel> copie = new ArrayList<>(ponctuels);
        copie.add(new Ponctuel(null, date, libelle));
        return new CalendrierJoursFeries(fetes, confirmations, copie);
    }

    public CalendrierJoursFeries sansPonctuel(Long id) {
        return new CalendrierJoursFeries(fetes, confirmations,
                ponctuels.stream().filter(p -> !p.id().equals(id)).toList());
    }

    /** Même calendrier avec, pour chaque fête nommée, son application et son nombre de jours. */
    public CalendrierJoursFeries avecFetes(Map<Long, Fete> reglages) {
        return new CalendrierJoursFeries(fetes.stream().map(f -> reglages.getOrDefault(f.id(), f)).toList(),
                confirmations, ponctuels);
    }

    private CalendrierJoursFeries(List<Fete> fetes, Map<Occurrence, LocalDate> confirmations, List<Ponctuel> ponctuels) {
        this.fetes = List.copyOf(fetes);
        this.confirmations = Map.copyOf(confirmations);
        this.ponctuels = List.copyOf(ponctuels);
    }

    private List<JourFerieDto> calculerAnnee(int annee) {
        List<JourFerieDto> jours = new ArrayList<>();
        for (Fete fete : fetes) {
            if (!fete.active()) continue;
            if (fete.type() == TypeFeteFeriee.CIVILE) {
                LocalDate premier = LocalDate.of(annee, fete.mois(), fete.jour());
                ajouterJours(jours, annee, fete, premier, StatutJourFerie.AUTOMATIQUE, null, premier);
            } else {
                for (int anneeHegire : anneesHegireCouvrant(annee)) {
                    Optional<LocalDate> estime = estimation(fete, anneeHegire);
                    if (estime.isEmpty()) continue;
                    LocalDate confirme = confirmations.get(new Occurrence(fete.id(), anneeHegire));
                    ajouterJours(jours, annee, fete, confirme != null ? confirme : estime.get(),
                            confirme != null ? StatutJourFerie.CONFIRMEE : StatutJourFerie.ESTIMEE, anneeHegire, estime.get());
                }
            }
        }
        for (Ponctuel ponctuel : ponctuels) {
            if (ponctuel.date().getYear() == annee) {
                jours.add(new JourFerieDto(ponctuel.date(), ponctuel.libelle(), null, StatutJourFerie.AJOUTE,
                        null, null, null, null, 1, ponctuel.id()));
            }
        }
        jours.sort(Comparator.comparing(JourFerieDto::date));
        return List.copyOf(jours);
    }

    private static void ajouterJours(List<JourFerieDto> jours, int annee, Fete fete, LocalDate premier,
                                     StatutJourFerie statut, Integer anneeHegire, LocalDate premierEstime) {
        for (int i = 0; i < fete.nombreJours(); i++) {
            LocalDate date = premier.plusDays(i);
            if (date.getYear() != annee) continue;
            String libelle = fete.nombreJours() == 1 ? fete.libelle()
                    : fete.libelle() + (i == 0 ? " (1er jour)" : " (" + (i + 1) + "e jour)");
            jours.add(new JourFerieDto(date, libelle, fete.type(), statut, fete.id(), anneeHegire, premier,
                    premierEstime, fete.nombreJours(), null));
        }
    }

    /** Années de l'hégire qui recoupent l'année grégorienne, avec une marge pour les fêtes de plusieurs jours. */
    private static List<Integer> anneesHegireCouvrant(int annee) {
        try {
            int debut = HijrahDate.from(LocalDate.of(annee, 1, 1).minusDays(10)).get(ChronoField.YEAR);
            int fin = HijrahDate.from(LocalDate.of(annee, 12, 31)).get(ChronoField.YEAR);
            List<Integer> annees = new ArrayList<>();
            for (int a = debut; a <= fin; a++) annees.add(a);
            return annees;
        } catch (DateTimeException horsCalendrier) {
            return List.of();
        }
    }

    private static String repere(Fete fete) {
        String jour = fete.jour() == 1 ? "1er" : String.valueOf(fete.jour());
        return fete.type() == TypeFeteFeriee.CIVILE
                ? jour + " " + MOIS_GREGORIENS[fete.mois() - 1]
                : jour + " " + MOIS_HEGIRIENS[fete.mois() - 1];
    }
}
