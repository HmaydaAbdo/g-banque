package staport.finance.gBanque.demandesCaution.config.services;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import staport.finance.gBanque.demandesCaution.config.dtos.JourFerieDto;
import staport.finance.gBanque.demandesCaution.config.entities.AnneeJoursNonOuvres;
import staport.finance.gBanque.demandesCaution.config.entities.JourNonOuvre;
import staport.finance.gBanque.demandesCaution.config.repositories.AnneeJoursNonOuvresRepository;
import staport.finance.gBanque.demandesCaution.config.repositories.FeteFerieeConfirmationRepository;
import staport.finance.gBanque.demandesCaution.config.repositories.FeteFerieeRepository;
import staport.finance.gBanque.demandesCaution.config.repositories.JourFeriePonctuelRepository;
import staport.finance.gBanque.demandesCaution.config.repositories.JourNonOuvreRepository;
import staport.finance.gBanque.demandesCaution.enums.NatureJourNonOuvre;
import staport.finance.gBanque.demandesCaution.services.JoursFeries;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;

/**
 * Jours non ouvrés enregistrés du domaine Caution (GBAN-89) : week-ends et jours fériés, un enregistrement par jour,
 * pour l'année en cours et la suivante.
 *
 * <ul>
 *   <li>Le 1er janvier (et au démarrage, pour une année manquante), l'année en cours et la suivante sont enregistrées
 *       à partir du calendrier des jours fériés ({@link CalendrierJoursFeries}).</li>
 *   <li>Après toute modification du calendrier par l'administrateur, les années déjà enregistrées sont réenregistrées.</li>
 *   <li>Les jours ouvrés lisent les jours enregistrés ; une année qui ne l'est pas encore (ouverture au-delà de
 *       l'année suivante) est calculée par le même calendrier, sans être enregistrée.</li>
 * </ul>
 */
@Service
public class JoursNonOuvresService {

    private static final Logger log = LoggerFactory.getLogger(JoursNonOuvresService.class);

    private final JourNonOuvreRepository jours;
    private final AnneeJoursNonOuvresRepository annees;
    private final FeteFerieeRepository fetes;
    private final FeteFerieeConfirmationRepository confirmations;
    private final JourFeriePonctuelRepository ponctuels;

    public JoursNonOuvresService(JourNonOuvreRepository jours, AnneeJoursNonOuvresRepository annees,
                                 FeteFerieeRepository fetes, FeteFerieeConfirmationRepository confirmations,
                                 JourFeriePonctuelRepository ponctuels) {
        this.jours = jours;
        this.annees = annees;
        this.fetes = fetes;
        this.confirmations = confirmations;
        this.ponctuels = ponctuels;
    }

    /** Enregistre l'année en cours et la suivante si elles ne le sont pas ; renvoie les années enregistrées. */
    @Transactional
    public List<Integer> enregistrerAnneesManquantes() {
        int courante = LocalDate.now().getYear();
        List<Integer> enregistrees = new ArrayList<>();
        CalendrierJoursFeries calendrier = null;
        for (int annee = courante; annee <= courante + 1; annee++) {
            if (annees.existsById(annee)) continue;
            if (calendrier == null) calendrier = chargerCalendrier();
            enregistrer(annee, calendrier);
            enregistrees.add(annee);
        }
        return enregistrees;
    }

    /** Réenregistre toutes les années déjà enregistrées, après une modification du calendrier des jours fériés. */
    @Transactional
    public void reenregistrerAnnees() {
        CalendrierJoursFeries calendrier = chargerCalendrier();
        annees.findAll().forEach(a -> enregistrer(a.getAnnee(), calendrier));
    }

    /** Jours fériés pour les jours ouvrés : enregistrés pour les années enregistrées, calculés pour les autres. */
    @Transactional(readOnly = true)
    public JoursFeries joursFeries() {
        Set<Integer> enregistrees = new HashSet<>();
        Set<LocalDate> feries = new HashSet<>();
        annees.findAll().forEach(a -> {
            enregistrees.add(a.getAnnee());
            joursDeLAnnee(a.getAnnee()).stream().filter(j -> j.getNature() == NatureJourNonOuvre.JOUR_FERIE)
                    .forEach(j -> feries.add(j.getDate()));
        });
        return new JoursFeriesEnregistres(enregistrees, feries, this::chargerCalendrier);
    }

    /** Jours fériés enregistrés ; le calendrier n'est chargé que pour une date d'une année non enregistrée. */
    private static final class JoursFeriesEnregistres implements JoursFeries {

        private final Set<Integer> annees;
        private final Set<LocalDate> feries;
        private final Supplier<CalendrierJoursFeries> chargement;
        private CalendrierJoursFeries calcule;

        private JoursFeriesEnregistres(Set<Integer> annees, Set<LocalDate> feries,
                                       Supplier<CalendrierJoursFeries> chargement) {
            this.annees = Set.copyOf(annees);
            this.feries = Set.copyOf(feries);
            this.chargement = chargement;
        }

        @Override
        public boolean estFerie(LocalDate date) {
            if (annees.contains(date.getYear())) return feries.contains(date);
            if (calcule == null) calcule = chargement.get();
            return calcule.estFerie(date);
        }
    }

    /** Jours non ouvrés enregistrés d'une année, par date croissante (vide si l'année n'est pas enregistrée). */
    @Transactional(readOnly = true)
    public List<JourNonOuvre> joursDeLAnnee(int annee) {
        return jours.findByDateBetweenOrderByDateAscIdAsc(LocalDate.of(annee, 1, 1), LocalDate.of(annee, 12, 31));
    }

    @Transactional(readOnly = true)
    public Optional<AnneeJoursNonOuvres> annee(int annee) {
        return annees.findById(annee);
    }

    /** Calendrier des jours fériés tel qu'il est réglé (fêtes, dates confirmées, jours ajoutés). */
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

    private void enregistrer(int annee, CalendrierJoursFeries calendrier) {
        LocalDate debut = LocalDate.of(annee, 1, 1);
        LocalDate fin = LocalDate.of(annee, 12, 31);
        jours.supprimerEntre(debut, fin);
        List<JourNonOuvre> nouveaux = new ArrayList<>();
        for (LocalDate date = debut; !date.isAfter(fin); date = date.plusDays(1)) {
            if (date.getDayOfWeek() == DayOfWeek.SATURDAY || date.getDayOfWeek() == DayOfWeek.SUNDAY) {
                nouveaux.add(JourNonOuvre.weekEnd(date));
            }
        }
        for (JourFerieDto ferie : calendrier.joursDeLAnnee(annee)) {
            nouveaux.add(JourNonOuvre.ferie(ferie.date(), ferie.libelle(), ferie.type(), ferie.statut(), ferie.feteId(),
                    ferie.anneeHegire(), ferie.premierJour(), ferie.premierJourEstime(), ferie.nombreJours(),
                    ferie.ponctuelId()));
        }
        jours.saveAll(nouveaux);
        AnneeJoursNonOuvres enregistree = annees.findById(annee).orElseGet(() -> new AnneeJoursNonOuvres(annee, null));
        enregistree.setEnregistreeLe(LocalDateTime.now());
        annees.save(enregistree);
        log.info("Jours non ouvrés {} enregistrés : {} jour(s), dont {} férié(s)", annee, nouveaux.size(),
                nouveaux.stream().filter(j -> j.getNature() == NatureJourNonOuvre.JOUR_FERIE).count());
    }
}
