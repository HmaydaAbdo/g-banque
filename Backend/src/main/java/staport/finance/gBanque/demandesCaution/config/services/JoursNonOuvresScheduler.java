package staport.finance.gBanque.demandesCaution.config.services;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Enregistrement annuel des jours non ouvrés du domaine Caution (GBAN-89) : le 1er janvier à 00h05, l'année qui
 * commence et la suivante. Au démarrage de l'application, une année manquante est enregistrée (serveur arrêté le
 * 1er janvier, première mise en service).
 */
@Component
public class JoursNonOuvresScheduler {

    private static final Logger log = LoggerFactory.getLogger(JoursNonOuvresScheduler.class);

    private final JoursNonOuvresService service;

    public JoursNonOuvresScheduler(JoursNonOuvresService service) {
        this.service = service;
    }

    @Scheduled(cron = "0 5 0 1 1 *")
    public void enregistrerNouvelleAnnee() {
        enregistrer("[JoursNonOuvres] Tâche du 1er janvier");
    }

    @EventListener(ApplicationReadyEvent.class)
    public void enregistrerAuDemarrage() {
        enregistrer("[JoursNonOuvres] Démarrage");
    }

    private void enregistrer(String origine) {
        List<Integer> annees = service.enregistrerAnneesManquantes();
        log.info("{} : {}", origine, annees.isEmpty() ? "années déjà enregistrées" : "années enregistrées " + annees);
    }
}
