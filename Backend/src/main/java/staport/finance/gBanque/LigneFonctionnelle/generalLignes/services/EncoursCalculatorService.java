package staport.finance.gBanque.LigneFonctionnelle.generalLignes.services;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import staport.finance.gBanque.Bank.entities.Banque;
import staport.finance.gBanque.LigneFonctionnelle.generalLignes.entities.LigneFonctionnelle;
import staport.finance.gBanque.LigneFonctionnelle.specifiqueLignes.entities.LigneFonctionnelleSpecifique;
import staport.finance.gBanque.droitConstate.entities.DroitConstate;
import staport.finance.gBanque.factoring.entities.Factoring;
import staport.finance.gBanque.marches.entities.Marche;
import staport.finance.gBanque.moyensDePaiements.lcn.entities.Lcn;
import staport.finance.gBanque.moyensDePaiements.lcn.specs.LcnSpecification;
import staport.finance.gBanque.moyensDePaiements.lcn.services.LcnReader;
import staport.finance.gBanque.prefinancement.entities.Prefinancement;
import staport.finance.gBanque.prefinancement.enums.Type;
import staport.finance.gBanque.transactions.service.ITransactionService;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collections;
import java.util.List;

import static staport.finance.gBanque.LigneFonctionnelle.NatureLigneFonctionnelle.services.NatureLigneFonctionnelleService.CAUTION_CODES;
import static staport.finance.gBanque.LigneFonctionnelle.NatureLigneFonctionnelle.services.NatureLigneFonctionnelleService.DROIT_CONSTATE_CODE;
import static staport.finance.gBanque.LigneFonctionnelle.NatureLigneFonctionnelle.services.NatureLigneFonctionnelleService.ESC_COM_CODE;
import static staport.finance.gBanque.LigneFonctionnelle.NatureLigneFonctionnelle.services.NatureLigneFonctionnelleService.FACTORING_CODE;
import static staport.finance.gBanque.LigneFonctionnelle.NatureLigneFonctionnelle.services.NatureLigneFonctionnelleService.FC_CODE;
import static staport.finance.gBanque.LigneFonctionnelle.NatureLigneFonctionnelle.services.NatureLigneFonctionnelleService.PREFINANCEMENT_CODE;

/**
 * Service centralisé pour le calcul de l'encours et du solde selon la nature de la ligne fonctionnelle.
 * Utilisé par les lignes fonctionnelles générales ET spécifiques.
 * <p>
 * Une ligne générale peut être partagée entre plusieurs marchés. Toutes les méthodes qui
 * dépendent du marché acceptent désormais une {@code List<Marche>} et agrègent les données
 * sur l'ensemble des marchés liés.
 */
@Service
public class EncoursCalculatorService {

    private static final Logger log = LoggerFactory.getLogger(EncoursCalculatorService.class);
    private final LcnReader lcnReader;
    private final ITransactionService transactionService;

    private final EncoursCautionService encoursCautionService;

    public EncoursCalculatorService(LcnReader lcnReader,
                                    ITransactionService transactionService,
                                    EncoursCautionService encoursCautionService) {
        this.lcnReader = lcnReader;
        this.transactionService = transactionService;
        this.encoursCautionService = encoursCautionService;
    }

    /** Vrai si la nature est une nature de caution (encours calculé à partir des cautions). */
    public boolean estNatureCaution(String natureCode) {
        return natureCode != null && CAUTION_CODES.contains(natureCode);
    }

    /**
     * Encours d'une ligne générale de caution (ligne mère incluse) à une date donnée : somme des cautions qui la
     * consomment — voir {@link EncoursCautionService}.
     */
    public BigDecimal calculateEncoursCautions(LigneFonctionnelle ligne, LocalDate date) {
        return encoursCautionService.encoursGenerale(ligne, date);
    }

    /** Encours d'une ligne spécifique de caution à une date donnée. */
    public BigDecimal calculateEncoursCautions(LigneFonctionnelleSpecifique ligne, LocalDate date) {
        return encoursCautionService.encoursSpecifique(ligne, date);
    }

    /**
     * Calcule l'encours selon la nature de la ligne et les marchés associés.
     *
     * @param ligneId    ID de la ligne fonctionnelle
     * @param natureCode Code système de la nature de ligne fonctionnelle (immuable — voir
     *                   {@link staport.finance.gBanque.LigneFonctionnelle.NatureLigneFonctionnelle.services.NatureLigneFonctionnelleService})
     * @param marches    Marchés associés (vide pour une ligne générale sans marché)
     * @param banque     Banque associée (pour Facilité de Caisse)
     * @param plafond    Plafond de la ligne
     * @return L'encours calculé, ou null si la nature ne nécessite pas de calcul ou si les données requises sont absentes
     */
    public BigDecimal calculateEncours(Long ligneId, String natureCode, List<Marche> marches, Banque banque,
                                       BigDecimal plafond) {
        if (natureCode == null) {
            log.warn("Nature code is null, cannot calculate encours");
            return null;
        }

        List<Marche> safeMarches = marches != null ? marches : Collections.emptyList();

        return switch (natureCode) {
            case FC_CODE -> calculateEncoursFaciliteCaisse(ligneId, banque);
            case ESC_COM_CODE -> calculateEncoursEscompteCommercial(ligneId);
            case PREFINANCEMENT_CODE -> calculateEncoursPrefinancement(ligneId, safeMarches);
            case DROIT_CONSTATE_CODE -> calculateEncoursDroitConstate(ligneId, safeMarches, plafond);
            case FACTORING_CODE -> calculateEncoursFactoring(ligneId, safeMarches, plafond);
            default -> {
                log.debug("Nature code {} does not require encours calculation", natureCode);
                yield null;
            }
        };
    }

    /**
     * Calcule le solde selon la nature de la ligne.
     *
     * @param ligneId    ID de la ligne fonctionnelle
     * @param natureCode Code système de la nature de ligne fonctionnelle (immuable)
     * @param marches    Marchés associés (vide pour une ligne générale sans marché)
     * @param plafond    Plafond de la ligne
     * @param encours    Encours calculé
     * @return Le solde calculé, ou null si la nature ne nécessite pas de calcul ou si les données requises sont absentes
     */
    public BigDecimal calculateSolde(Long ligneId, String natureCode, List<Marche> marches,
                                     BigDecimal plafond, BigDecimal encours) {
        if (natureCode == null || encours == null) {
            return null;
        }

        if (estNatureCaution(natureCode)) {
            // Disponible d'une ligne de caution : plafond - encours (négatif en cas de dépassement, signalé à l'écran).
            return plafond.subtract(encours);
        }

        List<Marche> safeMarches = marches != null ? marches : Collections.emptyList();

        return switch (natureCode) {
            case FC_CODE -> calculateSoldeFaciliteCaisse(plafond, encours);
            case ESC_COM_CODE -> calculateSoldeEscompteCommercial(plafond, encours);
            case PREFINANCEMENT_CODE -> calculateSoldePrefinancement(plafond, encours);
            case DROIT_CONSTATE_CODE -> calculateSoldeDroitConstate(ligneId, safeMarches);
            case FACTORING_CODE -> calculateSoldeFactoring(ligneId, safeMarches);
            default -> {
                log.debug("Nature code {} does not require solde calculation", natureCode);
                yield null;
            }
        };
    }

    // ========== FACILITÉ DE CAISSE (code: FC) ==========

    /**
     * Facilité de Caisse : encours = solde de la banque
     * ⚠️ REQUIS : Une banque DOIT être associée pour cette nature
     */
    private BigDecimal calculateEncoursFaciliteCaisse(Long ligneId, Banque banque) {
        if (banque == null) {
            log.warn("Banque absente pour la nature 'Facilité de Caisse' (ligne ID: {}) - Encours set to null", ligneId);
            return null;
        }

        BigDecimal soldeBanque = transactionService.computeBalance(banque.getId());
        log.debug("Encours Facilité de Caisse = Solde de la banque '{}': {}",
                banque.getNom(), soldeBanque);

        return soldeBanque != null ? soldeBanque : BigDecimal.ZERO;
    }

    /**
     * Facilité de Caisse : solde = plafond - |encours négatif|
     */
    private BigDecimal calculateSoldeFaciliteCaisse(BigDecimal plafond, BigDecimal soldeBanque) {
        BigDecimal solde;

        if (soldeBanque.signum() >= 0) {
            solde = plafond;
        } else {
            solde = plafond.subtract(soldeBanque.abs());
        }

        log.debug("Solde Facilité de Caisse: {} (Plafond: {}, Solde Banque: {})",
                solde, plafond, soldeBanque);

        return solde;
    }

    // ========== ESCOMPTE COMMERCIAL (code: ESC_COM) ==========

    /**
     * Escompte Commercial : encours = somme des montants des LCN
     */
    private BigDecimal calculateEncoursEscompteCommercial(Long ligneId) {
        log.debug("Calculating encours for Escompte Commercial (ligne ID: {})", ligneId);

        List<Lcn> lcnList = lcnReader.findAll(LcnSpecification.hasLigneFonctionnelle(ligneId));

        log.debug("Found {} LCN(s) for ligne fonctionnelle ID: {}", lcnList.size(), ligneId);

        BigDecimal encours = lcnList.stream()
                .map(Lcn::getMontant)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        log.debug("Encours Escompte Commercial calculé pour ligne ID {}: {} (basé sur {} LCN)",
                ligneId, encours, lcnList.size());

        return encours;
    }

    /**
     * Escompte Commercial : solde = plafond - encours
     */
    private BigDecimal calculateSoldeEscompteCommercial(BigDecimal plafond, BigDecimal encours) {
        BigDecimal solde = plafond.subtract(encours);
        log.debug("Solde Escompte Commercial: {} (Plafond: {} - Encours: {})", solde, plafond, encours);
        return solde;
    }

    // ========== PRÉFINANCEMENT (code: PREFINANCEMENT) ==========

    /**
     * Préfinancement : encours = Σ REMBOURSEMENT.montant agrégé sur tous les marchés liés.
     * Si aucun marché n'est associé, retourne null.
     */
    private BigDecimal calculateEncoursPrefinancement(Long ligneId, List<Marche> marches) {
        if (marches.isEmpty()) {
            log.warn("Marchés absents pour la nature 'Préfinancement' (ligne ID: {}) - Encours set to null", ligneId);
            return null;
        }

        BigDecimal encours = marches.stream()
                .flatMap(m -> {
                    List<Prefinancement> prefs = m.getPrefinancements();
                    return prefs != null ? prefs.stream() : java.util.stream.Stream.empty();
                })
                .filter(p -> p.getType() == Type.REMBOURSEMENT)
                .map(Prefinancement::getMontant)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        log.debug("Encours Préfinancement calculé (ligne ID {}): {}", ligneId, encours);
        return encours;
    }

    /**
     * Préfinancement : solde = plafond - encours
     */
    private BigDecimal calculateSoldePrefinancement(BigDecimal plafond, BigDecimal encours) {
        BigDecimal solde = plafond.subtract(encours);
        log.debug("Solde Préfinancement: {} (Plafond: {} - Encours: {})", solde, plafond, encours);
        return solde;
    }

    // ========== DROIT CONSTATÉ (code: DROIT_CONSTATE) ==========

    /**
     * Droit Constaté : encours = plafond - Σ DEBLOCAGE + Σ REMBOURSEMENT agrégé sur tous les marchés.
     */
    private BigDecimal calculateEncoursDroitConstate(Long ligneId, List<Marche> marches, BigDecimal plafond) {
        if (marches.isEmpty()) {
            log.warn("Marchés absents pour la nature 'Droit Constaté' (ligne ID: {}) - Encours set to null", ligneId);
            return null;
        }

        List<DroitConstate> allDc = marches.stream()
                .flatMap(m -> {
                    List<DroitConstate> dcs = m.getDroitConstates();
                    return dcs != null ? dcs.stream() : java.util.stream.Stream.empty();
                })
                .toList();

        if (allDc.isEmpty()) {
            log.debug("No droits constatés found, encours = plafond ({})", plafond);
            return plafond;
        }

        BigDecimal totalDeblocages = allDc.stream()
                .filter(dc -> dc.getType() == Type.DEBLOCAGE)
                .map(DroitConstate::getMontant)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal totalRemboursements = allDc.stream()
                .filter(dc -> dc.getType() == Type.REMBOURSEMENT)
                .map(DroitConstate::getMontant)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal encours = plafond.subtract(totalDeblocages).add(totalRemboursements);
        log.debug("Encours Droit Constaté: {} (Plafond: {} - Déblocages: {} + Remboursements: {})",
                encours, plafond, totalDeblocages, totalRemboursements);
        return encours;
    }

    /**
     * Droit Constaté : solde = Σ DEBLOCAGE - Σ REMBOURSEMENT agrégé sur tous les marchés.
     */
    private BigDecimal calculateSoldeDroitConstate(Long ligneId, List<Marche> marches) {
        if (marches.isEmpty()) {
            log.warn("Marchés absents pour la nature 'Droit Constaté' (ligne ID: {}) - Solde set to null", ligneId);
            return null;
        }

        List<DroitConstate> allDc = marches.stream()
                .flatMap(m -> {
                    List<DroitConstate> dcs = m.getDroitConstates();
                    return dcs != null ? dcs.stream() : java.util.stream.Stream.empty();
                })
                .toList();

        if (allDc.isEmpty()) {
            return BigDecimal.ZERO;
        }

        BigDecimal totalDeblocages = allDc.stream()
                .filter(dc -> dc.getType() == Type.DEBLOCAGE)
                .map(DroitConstate::getMontant)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal totalRemboursements = allDc.stream()
                .filter(dc -> dc.getType() == Type.REMBOURSEMENT)
                .map(DroitConstate::getMontant)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal solde = totalDeblocages.subtract(totalRemboursements);
        log.debug("Solde Droit Constaté: {} (Déblocages: {} - Remboursements: {})",
                solde, totalDeblocages, totalRemboursements);
        return solde;
    }

    // ========== FACTORING (code: FACTORING) ==========

    /**
     * Factoring : encours = plafond - Σ DEBLOCAGE + Σ REMBOURSEMENT agrégé sur tous les marchés.
     */
    private BigDecimal calculateEncoursFactoring(Long ligneId, List<Marche> marches, BigDecimal plafond) {
        if (marches.isEmpty()) {
            log.warn("Marchés absents pour la nature 'Factoring' (ligne ID: {}) - Encours set to null", ligneId);
            return null;
        }

        List<Factoring> allFactoring = marches.stream()
                .flatMap(m -> {
                    List<Factoring> fs = m.getFactorings();
                    return fs != null ? fs.stream() : java.util.stream.Stream.empty();
                })
                .toList();

        if (allFactoring.isEmpty()) {
            log.debug("No factorings found, encours = plafond ({})", plafond);
            return plafond;
        }

        BigDecimal totalDeblocages = allFactoring.stream()
                .filter(f -> f.getType() == Type.DEBLOCAGE)
                .map(Factoring::getMontant)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal totalRemboursements = allFactoring.stream()
                .filter(f -> f.getType() == Type.REMBOURSEMENT)
                .map(Factoring::getMontant)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal encours = plafond.subtract(totalDeblocages).add(totalRemboursements);
        log.debug("Encours Factoring: {} (Plafond: {} - Déblocages: {} + Remboursements: {})",
                encours, plafond, totalDeblocages, totalRemboursements);
        return encours;
    }

    /**
     * Factoring : solde = Σ DEBLOCAGE - Σ REMBOURSEMENT agrégé sur tous les marchés.
     */
    private BigDecimal calculateSoldeFactoring(Long ligneId, List<Marche> marches) {
        if (marches.isEmpty()) {
            log.warn("Marchés absents pour la nature 'Factoring' (ligne ID: {}) - Solde set to null", ligneId);
            return null;
        }

        List<Factoring> allFactoring = marches.stream()
                .flatMap(m -> {
                    List<Factoring> fs = m.getFactorings();
                    return fs != null ? fs.stream() : java.util.stream.Stream.empty();
                })
                .toList();

        if (allFactoring.isEmpty()) {
            return BigDecimal.ZERO;
        }

        BigDecimal totalDeblocages = allFactoring.stream()
                .filter(f -> f.getType() == Type.DEBLOCAGE)
                .map(Factoring::getMontant)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal totalRemboursements = allFactoring.stream()
                .filter(f -> f.getType() == Type.REMBOURSEMENT)
                .map(Factoring::getMontant)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal solde = totalDeblocages.subtract(totalRemboursements);
        log.debug("Solde Factoring: {} (Déblocages: {} - Remboursements: {})",
                solde, totalDeblocages, totalRemboursements);
        return solde;
    }
}
