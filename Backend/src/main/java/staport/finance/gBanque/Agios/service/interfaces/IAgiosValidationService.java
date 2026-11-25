package staport.finance.gBanque.Agios.service.interfaces;

import staport.finance.gBanque.Agios.dtos.AgiosTransactionResponse;
import staport.finance.gBanque.Agios.dtos.AgiosValidationRequest;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Contrat du service de validation (rapprochement) des agios.
 * <p>
 * Centralise toute la logique agios liée aux transactions :
 * création de la transaction bancaire, synchronisation et annulation.
 */
public interface IAgiosValidationService {

    /**
     * Valide un agios : crée la transaction bancaire associée,
     * attache au rapprochement cible et marque l'agios comme PAYE.
     *
     * @param dto DTO de la requête de validation
     * @return DTO de la transaction créée
     */
    AgiosTransactionResponse processAgiosToTransaction(AgiosValidationRequest dto);

    /**
     * Synchronise un agios lié à une transaction mise à jour.
     * Appelé par {@code TransactionService} lorsque {@code transactionSource == AGIOS}.
     *
     * @param agiosId       ID de l'agios (= {@code Transaction.referent})
     * @param dateValeur    nouvelle date de valeur
     * @param dateOperation nouvelle date d'opération
     */
    void syncAgiosFromTransaction(Long agiosId, LocalDate dateValeur, LocalDate dateOperation, String libelle, String observation);

    /**
     * Propage le montant facturé (et la date d'émission, si fournie) de la transaction modifiée vers l'agios payé ;
     * le montant théorique calculé reste inchangé.
     */
    void syncAgiosMontantFromTransaction(Long agiosId, BigDecimal montant, LocalDate dateEmission);

    /**
     * Met à jour le calcul théorique TTC d'un agios d'escompte LCN déjà rapproché lorsque la TVA de sa
     * transaction est modifiée. Sans effet pour les autres agios.
     *
     * @param tauxTva       taux choisi (%), ou {@code null} si la TVA est saisie en montant
     * @param tauxTvaCalcul taux théorique exigé quand la TVA est saisie en montant et qu'elle a changé
     * @param tvaModifiee   {@code true} si la TVA résolue diffère de celle déjà enregistrée
     */
    void syncTvaTheoriqueFromTransaction(Long agiosId, Double tauxTva, BigDecimal tauxTvaCalcul, boolean tvaModifiee);

    /**
     * Remet un agios à l'état PREVU lors de l'annulation de sa transaction liée.
     * Appelé par {@code ReverseTransactionService} lorsque {@code transactionSource == AGIOS}.
     *
     * @param agiosId ID de l'agios à réinitialiser
     */
    void resetAgios(Long agiosId);
}
