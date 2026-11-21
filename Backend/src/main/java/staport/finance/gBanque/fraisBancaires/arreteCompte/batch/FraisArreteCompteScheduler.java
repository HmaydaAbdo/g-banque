package staport.finance.gBanque.fraisBancaires.arreteCompte.batch;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import staport.finance.gBanque.fraisBancaires.arreteCompte.service.GenerationFraisArreteCompteService;

import java.time.LocalDate;
import java.time.temporal.IsoFields;

/** Génération des frais d'arrêté de compte le dernier jour de chaque trimestre, à 20h00 (Africa/Casablanca). */
@Component
public class FraisArreteCompteScheduler {

    private static final Logger log = LoggerFactory.getLogger(FraisArreteCompteScheduler.class);

    private final GenerationFraisArreteCompteService generationService;

    public FraisArreteCompteScheduler(GenerationFraisArreteCompteService generationService) {
        this.generationService = generationService;
    }

    @Scheduled(cron = "0 0 20 L 3,6,9,12 ?", zone = "Africa/Casablanca")
    public void genererFraisArreteCompte() {
        LocalDate aujourdhui = LocalDate.now();
        int trimestre = aujourdhui.get(IsoFields.QUARTER_OF_YEAR);
        log.info("[FraisArreteCompte] Génération T{} {} démarrée", trimestre, aujourdhui.getYear());
        try {
            GenerationFraisArreteCompteService.Resultat resultat = generationService.generer(aujourdhui.getYear(), trimestre);
            log.info("[FraisArreteCompte] Génération terminée — {} frais créé(s), {} déjà présent(s)",
                    resultat.generes(), resultat.dejaPresents());
        } catch (Exception e) {
            log.error("[FraisArreteCompte] Échec de la génération T{} {} : {}", trimestre, aujourdhui.getYear(), e.getMessage(), e);
        }
    }
}
