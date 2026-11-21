package staport.finance.gBanque.fraisBancaires.arreteCompte.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import staport.finance.gBanque.Agios.enums.TypeAgios;
import staport.finance.gBanque.Agios.service.IAgiosService;
import staport.finance.gBanque.Bank.entities.Banque;
import staport.finance.gBanque.fraisBancaires.arreteCompte.entities.FraisArreteCompteConfig;
import staport.finance.gBanque.fraisBancaires.arreteCompte.repositories.FraisArreteCompteConfigRepository;
import staport.finance.gBanque.fraisBancaires.dtos.FraisBancaireRequestDto;
import staport.finance.gBanque.fraisBancaires.service.IFraisBancaireService;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;

/**
 * Génère, à la fin d'un trimestre, les frais d'arrêté de compte : pour chaque banque configurée, un frais bancaire du
 * montant configuré par type d'agios trimestriel existant (facilité de caisse, droit constaté, préfinancement) sur la
 * période. Un type sans agios, ou dont l'agios est à zéro, est ignoré ; le factoring et l'escompte LCN ne sont jamais
 * concernés. Idempotent : un frais déjà présent (même banque, même libellé sur le trimestre) n'est pas recréé.
 */
@Service
public class GenerationFraisArreteCompteService {

    private static final Logger log = LoggerFactory.getLogger(GenerationFraisArreteCompteService.class);

    private final FraisArreteCompteConfigRepository configRepository;
    private final IAgiosService agiosService;
    private final IFraisBancaireService fraisBancaireService;

    public GenerationFraisArreteCompteService(FraisArreteCompteConfigRepository configRepository,
                                              IAgiosService agiosService,
                                              IFraisBancaireService fraisBancaireService) {
        this.configRepository = configRepository;
        this.agiosService = agiosService;
        this.fraisBancaireService = fraisBancaireService;
    }

    /** Résultat d'une génération : frais créés et frais déjà présents (ignorés). */
    public record Resultat(int generes, int dejaPresents) {}

    @Transactional
    public Resultat generer(int annee, int trimestre) {
        LocalDate debut = YearMonth.of(annee, (trimestre - 1) * 3 + 1).atDay(1);
        LocalDate fin = YearMonth.of(annee, trimestre * 3).atEndOfMonth();
        int generes = 0;
        int dejaPresents = 0;

        for (FraisArreteCompteConfig config : configRepository.findAllAvecBanque()) {
            Banque banque = config.getBanque();
            Map<TypeAgios, BigDecimal> montants = agiosService.montantsAgiosTrimestriels(banque.getId(), annee, trimestre);
            for (TypeAgios type : montants.keySet()) {
                String libelle = libelle(banque, type, annee, trimestre);
                if (fraisBancaireService.existsChargeFixeGeneree(banque.getId(), libelle, debut, fin)) {
                    dejaPresents++;
                    continue;
                }
                fraisBancaireService.createFraisBancaire(new FraisBancaireRequestDto(
                        libelle, libelle, config.getMontant(), banque.getId(), fin));
                generes++;
                log.info("Frais d'arrêté de compte créé — {}, montant {}", libelle, config.getMontant());
            }
        }
        return new Resultat(generes, dejaPresents);
    }

    static String libelle(Banque banque, TypeAgios type, int annee, int trimestre) {
        return "Frais arrêté de compte " + banque.getNom() + " – " + libelleType(type) + " – T" + trimestre + " " + annee;
    }

    private static String libelleType(TypeAgios type) {
        return switch (type) {
            case FACILITE_CAISSE -> "Facilité de caisse";
            case DROIT_CONSTATE -> "Droit constaté";
            case PREFINANCEMENT -> "Préfinancement";
            default -> throw new IllegalArgumentException("Type d'agios sans frais d'arrêté de compte : " + type);
        };
    }
}
