package staport.finance.gBanque.Agios.service.calculateurs;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import staport.finance.gBanque.LigneFonctionnelle.NatureLigneFonctionnelle.entities.NatureLigneFonctionnelle;
import staport.finance.gBanque.LigneFonctionnelle.NatureLigneFonctionnelle.services.INatureLigneFonctionnelleService;
import staport.finance.gBanque.LigneFonctionnelle.NatureLigneFonctionnelle.services.NatureLigneFonctionnelleService;
import staport.finance.gBanque.LigneFonctionnelle.generalLignes.entities.LigneFonctionnelle;
import staport.finance.gBanque.LigneFonctionnelle.generalLignes.services.LigneFonctionnelleReader;
import staport.finance.gBanque.LigneFonctionnelle.specifiqueLignes.entities.LigneFonctionnelleSpecifique;
import staport.finance.gBanque.LigneFonctionnelle.specifiqueLignes.services.LigneFonctionnelleSpecifiqueReader;
import staport.finance.gBanque.marches.entities.Marche;

import java.math.BigDecimal;
import java.util.Optional;

/**
 * Résout le taux annuel de préfinancement applicable à un marché. Partagé par le calcul trimestriel
 * ({@link PrefinancementAgiosCalculateur}) et par le calcul par remboursement, pour qu'un taux ne soit jamais
 * résolu à deux endroits différents.
 *
 * <ol>
 *   <li>Ligne spécifique active rattachée directement au marché (nature PREFI) ;</li>
 *   <li>sinon ligne générale active dont la collection de marchés inclut ce marché.</li>
 * </ol>
 */
@Component
public class PrefinancementTauxResolver {

    private static final Logger log = LoggerFactory.getLogger(PrefinancementTauxResolver.class);
    private static final String NATURE_PREFI_LABEL = "Préfinancement";

    private final LigneFonctionnelleSpecifiqueReader ligneSpecifiqueReader;
    private final LigneFonctionnelleReader ligneFonctionnelleReader;
    private final INatureLigneFonctionnelleService natureLigneFonctionnelleService;

    private volatile NatureLigneFonctionnelle naturePrefi = null;

    public PrefinancementTauxResolver(LigneFonctionnelleSpecifiqueReader ligneSpecifiqueReader,
                                      LigneFonctionnelleReader ligneFonctionnelleReader,
                                      INatureLigneFonctionnelleService natureLigneFonctionnelleService) {
        this.ligneSpecifiqueReader = ligneSpecifiqueReader;
        this.ligneFonctionnelleReader = ligneFonctionnelleReader;
        this.natureLigneFonctionnelleService = natureLigneFonctionnelleService;
    }

    /** Taux du marché ; vide si aucune ligne de préfinancement active ne le couvre. */
    @Transactional(readOnly = true)
    public Optional<BigDecimal> resoudre(Marche marche) {
        Optional<NatureLigneFonctionnelle> natureOpt = nature();
        if (natureOpt.isEmpty()) {
            return Optional.empty();
        }
        NatureLigneFonctionnelle nature = natureOpt.get();

        Optional<LigneFonctionnelleSpecifique> specifique = ligneSpecifiqueReader.findActiveSansVerrou(marche, nature);
        if (specifique.isPresent()) {
            log.debug("Marché {} — ligne spécifique PREFI id={} taux={}",
                    marche.getId(), specifique.get().getId(), specifique.get().getTaux());
            return Optional.of(specifique.get().getTaux());
        }

        Optional<LigneFonctionnelle> generale =
                ligneFonctionnelleReader.findActiveLineForMarcheSansVerrou(marche.getId(), nature.getId());
        if (generale.isPresent()) {
            log.debug("Marché {} — ligne générale PREFI id={} taux={}",
                    marche.getId(), generale.get().getId(), generale.get().getTaux());
            return Optional.of(generale.get().getTaux());
        }

        log.debug("Marché {} — aucune ligne PREFI (ni spécifique ni générale)", marche.getId());
        return Optional.empty();
    }

    /** Nature « Préfinancement » : code immuable d'abord, libellé exact en secours. */
    public Optional<NatureLigneFonctionnelle> nature() {
        if (naturePrefi != null) {
            return Optional.of(naturePrefi);
        }
        Optional<NatureLigneFonctionnelle> found =
                natureLigneFonctionnelleService.findByCode(NatureLigneFonctionnelleService.PREFINANCEMENT_CODE);
        if (found.isEmpty()) {
            found = natureLigneFonctionnelleService.findByLabel(NATURE_PREFI_LABEL);
        }
        found.ifPresent(n -> {
            naturePrefi = n;
            log.info("Nature Préfinancement résolue : id={} code={} label={}", n.getId(), n.getCode(), n.getLabel());
        });
        if (found.isEmpty()) {
            log.error("Nature '{}' (code={}) introuvable en base",
                    NATURE_PREFI_LABEL, NatureLigneFonctionnelleService.PREFINANCEMENT_CODE);
        }
        return found;
    }

    /** Oublie la nature mémorisée (appelé avec le vidage de cache du calculateur). */
    public void oublier() {
        naturePrefi = null;
    }
}
