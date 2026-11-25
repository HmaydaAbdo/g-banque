package staport.finance.gBanque.creditspot.services;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import staport.finance.gBanque.LigneFonctionnelle.config.services.interfaces.ILigneFonctionnelleConfigService;
import staport.finance.gBanque.creditspot.entities.CreditSpot;
import staport.finance.gBanque.creditspot.enums.StatutCreditSpot;
import staport.finance.gBanque.creditspot.repositories.CreditSpotRepository;
import staport.finance.gBanque.notification.entities.NotificationType;
import staport.finance.gBanque.notification.service.INotificationService;
import staport.finance.gBanque.reports.utils.MontantFormatter;

/**
 * Surveillance de l'expiration des crédits spot (GBAN-71), sur le modèle des lignes fonctionnelles : même planning (chaque
 * dimanche à 12h, propriété {@code functional.line.jobs.cron}) et mêmes seuils, administrés dans la Configuration des lignes
 * fonctionnelles. Chaque crédit ACTIF — même entièrement remboursé — dont la fin est passée ou proche donne une notification
 * publique : ALERTE s'il est expiré ou sous le seuil d'alerte, AVERTISSEMENT sous le seuil d'avertissement.
 */
@Service
public class SurveillanceExpirationCreditSpot {

    private static final Logger log = LoggerFactory.getLogger(SurveillanceExpirationCreditSpot.class);
    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final CreditSpotRepository repository;
    private final ILigneFonctionnelleConfigService configService;
    private final INotificationService notificationService;
    private final boolean active;

    public SurveillanceExpirationCreditSpot(CreditSpotRepository repository, ILigneFonctionnelleConfigService configService,
                                            INotificationService notificationService,
                                            @Value("${functional.line.jobs.enabled:true}") boolean active) {
        this.repository = repository;
        this.configService = configService;
        this.notificationService = notificationService;
        this.active = active;
    }

    @Scheduled(cron = "${functional.line.jobs.cron:0 0 12 ? * SUN}")
    public void surveillerSelonPlanning() {
        if (!active) {
            log.info("Surveillance de l'expiration des crédits spot désactivée (functional.line.jobs.enabled=false).");
            return;
        }
        surveiller();
    }

    /** Parcourt les crédits actifs et envoie les notifications dues ; renvoie leur nombre. */
    @Transactional
    public int surveiller() {
        LocalDate aujourdhui = LocalDate.now();
        int alerte = configService.getAlertThresholdMonths();
        int avertissement = configService.getWarningThresholdMonths();
        int envoyees = 0;
        for (CreditSpot credit : repository.findByStatutOrderByDateFinAsc(StatutCreditSpot.ACTIF)) {
            if (notifier(credit, aujourdhui, alerte, avertissement)) {
                envoyees++;
            }
        }
        log.info("Surveillance de l'expiration des crédits spot : {} notification(s) envoyée(s).", envoyees);
        return envoyees;
    }

    private boolean notifier(CreditSpot credit, LocalDate aujourdhui, int seuilAlerte, int seuilAvertissement) {
        LocalDate fin = credit.getDateFin();
        if (fin.isBefore(aujourdhui)) {
            notificationService.sendPublicNotification("Crédit spot expiré",
                    description(credit) + " a expiré le " + fin.format(DATE_FMT) + ". Archivez-le une fois ses mouvements soldés.",
                    NotificationType.ALERT);
            return true;
        }
        long moisRestants = ChronoUnit.MONTHS.between(aujourdhui, fin);
        if (moisRestants <= seuilAlerte) {
            notificationService.sendPublicNotification("Crédit spot - Expiration imminente",
                    "URGENT : " + description(credit) + " expire le " + fin.format(DATE_FMT) + ". Il reste " + moisRestants
                            + " mois. Action immédiate requise.",
                    NotificationType.ALERT);
            return true;
        }
        if (moisRestants <= seuilAvertissement) {
            notificationService.sendPublicNotification("Crédit spot - Expiration prochaine",
                    description(credit) + " expire le " + fin.format(DATE_FMT) + ". Il reste " + moisRestants
                            + " mois. Planifiez son renouvellement.",
                    NotificationType.WARNING);
            return true;
        }
        return false;
    }

    private static String description(CreditSpot credit) {
        return "Le crédit spot " + credit.getId() + " (Banque : " + credit.getBanque().getNom() + ", plafond "
                + MontantFormatter.format(credit.getPlafond()) + " DH)";
    }
}
