package staport.finance.gBanque.LigneFonctionnelle.generalLignes.services;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import staport.finance.gBanque.Bank.entities.Banque;
import staport.finance.gBanque.LigneFonctionnelle.generalLignes.entities.LigneFonctionnelle;
import staport.finance.gBanque.LigneFonctionnelle.specifiqueLignes.entities.LigneFonctionnelleSpecifique;
import staport.finance.gBanque.marches.entities.Marche;
import staport.finance.gBanque.moyensDePaiements.lcn.entities.Lcn;
import staport.finance.gBanque.moyensDePaiements.lcn.specs.LcnSpecification;
import staport.finance.gBanque.moyensDePaiements.lcn.services.LcnReader;
import staport.finance.gBanque.moyensDePaiements.synchronisation.enums.StatutMoyenPaiement;
import staport.finance.gBanque.prefinancement.enums.Status;
import staport.finance.gBanque.prefinancement.enums.Type;
import staport.finance.gBanque.transactions.service.ITransactionService;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collections;
import java.util.List;
import java.util.function.Function;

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
     * @param date       Date de consultation D (Préfinancement, Droit Constaté, Factoring) ; les autres natures restent à aujourd'hui
     * @param payeSeulement vrai pour ne compter que les mouvements payés, faux pour la vue prévisionnelle (payés + prévus)
     * @return L'encours calculé, ou null si la nature ne nécessite pas de calcul ou si les données requises sont absentes
     */
    public BigDecimal calculateEncours(Long ligneId, String natureCode, List<Marche> marches, Banque banque,
                                       LocalDate date, boolean payeSeulement) {
        if (natureCode == null) {
            log.warn("Nature code is null, cannot calculate encours");
            return null;
        }

        List<Marche> safeMarches = marches != null ? marches : Collections.emptyList();

        return switch (natureCode) {
            case FC_CODE -> calculateEncoursFaciliteCaisse(ligneId, banque, date);
            case ESC_COM_CODE -> calculateEncoursEscompteCommercial(ligneId, date, payeSeulement);
            case PREFINANCEMENT_CODE -> calculateEncoursParMouvements(ligneId, "Préfinancement", safeMarches, prefinancementsDuMarche(), date, payeSeulement);
            case DROIT_CONSTATE_CODE -> calculateEncoursParMouvements(ligneId, "Droit Constaté", safeMarches, droitsConstatesDuMarche(), date, payeSeulement);
            case FACTORING_CODE -> calculateEncoursParMouvements(ligneId, "Factoring", safeMarches, factoringsDuMarche(), date, payeSeulement);
            default -> {
                log.debug("Nature code {} does not require encours calculation", natureCode);
                yield null;
            }
        };
    }

    /**
     * Calcule le solde selon la nature de la ligne.
     *
     * @param natureCode Code système de la nature de ligne fonctionnelle (immuable)
     * @param plafond    Plafond de la ligne
     * @param encours    Encours calculé
     * @return Le solde calculé, ou null si la nature ne nécessite pas de calcul ou si les données requises sont absentes
     */
    public BigDecimal calculateSolde(String natureCode, BigDecimal plafond, BigDecimal encours) {
        if (natureCode == null || encours == null) {
            return null;
        }

        if (estNatureCaution(natureCode)) {
            // Disponible d'une ligne de caution : plafond - encours (négatif en cas de dépassement, signalé à l'écran).
            return plafond.subtract(encours);
        }

        return switch (natureCode) {
            case FC_CODE -> calculateSoldeFaciliteCaisse(plafond, encours);
            // Disponible = plafond − encours (négatif en cas de dépassement).
            case ESC_COM_CODE, PREFINANCEMENT_CODE, DROIT_CONSTATE_CODE, FACTORING_CODE -> plafond.subtract(encours);
            default -> {
                log.debug("Nature code {} does not require solde calculation", natureCode);
                yield null;
            }
        };
    }

    // ========== FACILITÉ DE CAISSE (code: FC) ==========

    /**
     * Facilité de Caisse : encours = solde de la banque (à aujourd'hui : solde actuel ; à une date passée D : solde à D)
     * ⚠️ REQUIS : Une banque DOIT être associée pour cette nature
     */
    private BigDecimal calculateEncoursFaciliteCaisse(Long ligneId, Banque banque, LocalDate date) {
        if (banque == null) {
            log.warn("Banque absente pour la nature 'Facilité de Caisse' (ligne ID: {}) - Encours set to null", ligneId);
            return null;
        }

        // Date passée : solde de la banque à cette date (rapprochement du mois, date de valeur ≤ D) ; null si le mois n'a
        // pas de rapprochement (l'historique de l'application commence en 2026).
        if (date != null && date.isBefore(LocalDate.now())) {
            return transactionService.computeBalanceAt(banque.getId(), date);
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
     * Escompte Commercial : encours à la date D = somme des montants des LCN de la ligne qui consomment le plafond à D.
     *
     * <p>Un LCN réglé (escompté) consomme la ligne de sa date de valeur jusqu'à son échéance incluse ; en vue
     * prévisionnelle, un LCN encore en cours compte de sa date d'émission jusqu'à son échéance incluse. Un LCN annulé ne
     * compte jamais. Le lendemain de l'échéance, le LCN n'est plus dans l'encours.
     */
    private BigDecimal calculateEncoursEscompteCommercial(Long ligneId, LocalDate date, boolean payeSeulement) {
        LocalDate dateD = date != null ? date : LocalDate.now();
        log.debug("Calculating encours for Escompte Commercial (ligne ID: {}, date: {}, payé seulement: {})", ligneId, dateD, payeSeulement);

        List<Lcn> lcnList = lcnReader.findAll(LcnSpecification.hasLigneFonctionnelle(ligneId));

        log.debug("Found {} LCN(s) for ligne fonctionnelle ID: {}", lcnList.size(), ligneId);

        BigDecimal encours = lcnList.stream()
                .filter(lcn -> lcnConsommeLaLigne(lcn, dateD, payeSeulement))
                .map(Lcn::getMontant)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        log.debug("Encours Escompte Commercial calculé pour ligne ID {}: {} (basé sur {} LCN)",
                ligneId, encours, lcnList.size());

        return encours;
    }

    private static boolean lcnConsommeLaLigne(Lcn lcn, LocalDate date, boolean payeSeulement) {
        LocalDate debut;
        if (lcn.getStatut() == StatutMoyenPaiement.REGLE) {
            debut = lcn.getDateValeur() != null ? lcn.getDateValeur() : lcn.getDateEmission();
        } else if (lcn.getStatut() == StatutMoyenPaiement.ENCOURS && !payeSeulement) {
            debut = lcn.getDateEmission();
        } else {
            return false;
        }
        return !debut.isAfter(date) && !lcn.getDateEcheance().isBefore(date);
    }

    // ========== PRÉFINANCEMENT, DROIT CONSTATÉ, FACTORING ==========

    /**
     * Mouvement (déblocage ou remboursement) d'un marché pour l'une des trois natures qui suivent la même règle.
     *
     * <p>Un mouvement payé compte à partir de sa date de valeur ; un mouvement prévu, à partir de sa date d'émission
     * (même règle que les États des encours). En vue « payé uniquement », les mouvements prévus ne comptent pas.
     */
    private record Mouvement(Type type, BigDecimal montant, Status status, LocalDate dateValeur, LocalDate dateEmission) {

        boolean compteAu(LocalDate date, boolean payeSeulement) {
            if (status == Status.PAYE) {
                return nePasseDate(dateValeur != null ? dateValeur : dateEmission, date);
            }
            return !payeSeulement && nePasseDate(dateEmission, date);
        }

        private static boolean nePasseDate(LocalDate dateMouvement, LocalDate date) {
            return dateMouvement == null || !dateMouvement.isAfter(date);
        }
    }

    /**
     * Encours = Σ déblocages − Σ remboursements des mouvements comptés à la date D, agrégés sur tous les marchés liés.
     * Retourne null si aucun marché n'est associé. Le disponible se déduit du plafond (voir {@link #calculateSolde}).
     */
    private BigDecimal calculateEncoursParMouvements(Long ligneId, String libelleNature, List<Marche> marches,
                                                     Function<Marche, List<Mouvement>> mouvementsDuMarche,
                                                     LocalDate date, boolean payeSeulement) {
        if (marches.isEmpty()) {
            log.warn("Marchés absents pour la nature '{}' (ligne ID: {}) - Encours set to null", libelleNature, ligneId);
            return null;
        }

        BigDecimal encours = marches.stream()
                .flatMap(m -> mouvementsDuMarche.apply(m).stream())
                .filter(mv -> mv.compteAu(date, payeSeulement))
                .map(mv -> mv.type() == Type.DEBLOCAGE ? mv.montant() : mv.montant().negate())
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        log.debug("Encours {} au {} (ligne ID {}, payé seulement: {}): {}", libelleNature, date, ligneId, payeSeulement, encours);
        return encours;
    }

    private static Function<Marche, List<Mouvement>> prefinancementsDuMarche() {
        return m -> m.getPrefinancements() == null ? List.of() : m.getPrefinancements().stream()
                .map(p -> new Mouvement(p.getType(), p.getMontant(), p.getStatus(), p.getDateValeur(), p.getDateEmission()))
                .toList();
    }

    private static Function<Marche, List<Mouvement>> droitsConstatesDuMarche() {
        return m -> m.getDroitConstates() == null ? List.of() : m.getDroitConstates().stream()
                .map(d -> new Mouvement(d.getType(), d.getMontant(), d.getStatus(), d.getDateValeur(), d.getDateEmission()))
                .toList();
    }

    private static Function<Marche, List<Mouvement>> factoringsDuMarche() {
        return m -> m.getFactorings() == null ? List.of() : m.getFactorings().stream()
                .map(f -> new Mouvement(f.getType(), f.getMontant(), f.getStatus(), f.getDateValeur(), f.getDateEmission()))
                .toList();
    }
}
