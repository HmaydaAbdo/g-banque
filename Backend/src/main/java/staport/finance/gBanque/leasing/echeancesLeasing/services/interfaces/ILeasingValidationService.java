package staport.finance.gBanque.leasing.echeancesLeasing.services.interfaces;

import staport.finance.gBanque.leasing.contratLeasing.entities.ContratLeasing;
import staport.finance.gBanque.leasing.echeancesLeasing.dto.LeasingTransactionRequestDTO;
import staport.finance.gBanque.leasing.echeancesLeasing.dto.LeasingTransactionResponseDTO;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Contrat du service de validation (rapprochement) des échéances de leasing.
 * <p>
 * Centralise toute la logique leasing liée aux transactions :
 * création de la transaction bancaire et synchronisation de l'échéance.
 */
public interface ILeasingValidationService {

    /**
     * Valide une échéance de leasing : crée la transaction bancaire associée,
     * attache au rapprochement cible et marque l'échéance comme PAYE.
     * <p>
     * Prend le {@code ContratLeasing} directement (résolu par l'appelant, {@code ValidationController})
     * plutôt que son ID, pour éviter que ce service n'ait besoin d'injecter {@code ContratLeasingService} —
     * une telle dépendance créerait un cycle de beans Spring (voir Javadoc de l'appelant).
     *
     * @param contratLeasing contrat de leasing déjà résolu par l'appelant
     * @param dto            DTO de la requête de validation
     * @return DTO de la transaction créée
     */
    LeasingTransactionResponseDTO processLeasingTransaction(ContratLeasing contratLeasing, LeasingTransactionRequestDTO dto);

    /**
     * Synchronise une échéance liée à une transaction mise à jour.
     * Appelé par {@code TransactionService} lorsque {@code transactionSource == LEASING}.
     *
     * @param echeanceId    ID de l'échéance (= {@code Transaction.referent})
     * @param dateValeur    nouvelle date de valeur de la transaction
     * @param dateOperation nouvelle date d'opération de la transaction
     */
    void syncEcheanceFromTransaction(Long echeanceId, LocalDate dateValeur, LocalDate dateOperation, String libelle, String observation);

    /**
     * Propage le montant (et la date d'émission, si fournie ; ignorée ici) de la transaction modifiée vers la source :
     * la transaction est la source de vérité d'une opération déjà payée.
     */
    void syncEcheanceMontantFromTransaction(Long echeanceId, BigDecimal montant, LocalDate dateEmission);
}
