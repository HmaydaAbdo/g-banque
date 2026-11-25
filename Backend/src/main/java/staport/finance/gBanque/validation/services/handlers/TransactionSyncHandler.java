package staport.finance.gBanque.validation.services.handlers;

import staport.finance.gBanque.transactions.enums.TransactionSource;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Propage la modification d'une transaction déjà validée vers son entité source pour
 * {@code TransactionServiceImpl.updateTransactionById} (architecture.md, Règle 2) — troisième
 * membre de la même famille de registres que {@link BatchValidationHandler} (créer) et
 * {@link staport.finance.gBanque.validation.services.handlers.TransactionReversalHandler}
 * (annuler) : une implémentation par source, découverte automatiquement par Spring, enregistrée
 * via {@link #source()}.
 * <p>
 * Chaque implémentation délègue directement à la méthode {@code syncXxxFromTransaction} de son
 * {@code IXxxValidationService} — c'est cette méthode qui porte la logique métier (Règle 2 :
 * interface obligatoire), le handler n'est qu'un point de routage.
 */
public interface TransactionSyncHandler {

    /** Source gérée par cette implémentation — clé d'enregistrement dans le registre. */
    TransactionSource source();

    /** Propage les champs édités de la transaction vers l'entité source identifiée par {@code referentId}. */
    void sync(Long referentId, LocalDate dateValeur, LocalDate dateOperation, String libelle, String observation);

    /**
     * Propage le montant de la transaction modifiée (et sa date d'émission, si fournie) vers l'entité source : la
     * transaction est la source de vérité d'une opération déjà payée, la source n'est plus modifiée directement.
     * Chaque source applique sa règle (montant source = montant de la transaction pour les 22 sources ;
     * AGIOS : montant facturé). {@code confirmerDepassement} n'est lu que par les sources soumises au contrôle du cumul
     * des remboursements (Préfinancement, Droit constaté, Factoring).
     */
    void syncMontant(Long referentId, BigDecimal montant, LocalDate dateEmission, boolean confirmerDepassement);

    /**
     * {@code false} pour les sources dont la date d'émission de la transaction reprend la date d'échéance
     * contractuelle (CMT, Leasing) : elle n'est alors pas modifiable depuis la transaction.
     */
    default boolean dateEmissionEditable() {
        return true;
    }

    /**
     * Propage une modification de TVA de la transaction vers son entité source. Sans effet par défaut :
     * seules les sources dont le calcul théorique dépend de la TVA (agios d'escompte LCN) la redéfinissent.
     *
     * @param tauxTva       taux choisi (%), ou {@code null} si la TVA est saisie en montant
     * @param tauxTvaCalcul taux théorique fourni quand la TVA est saisie en montant
     * @param tvaModifiee   {@code true} si la TVA résolue diffère de celle déjà enregistrée
     */
    default void syncTva(Long referentId, Double tauxTva, BigDecimal tauxTvaCalcul, boolean tvaModifiee) {
    }
}
