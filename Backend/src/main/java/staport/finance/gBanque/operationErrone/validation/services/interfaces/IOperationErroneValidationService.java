package staport.finance.gBanque.operationErrone.validation.services.interfaces;

import staport.finance.gBanque.operationErrone.validation.dto.OperationErroneTransactionRequestDto;
import staport.finance.gBanque.operationErrone.validation.dto.OperationErroneTransactionResponseDto;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Contrat de validation (rapprochement) du module Opérations erronées (architecture.md, Règle 1).
 */
public interface IOperationErroneValidationService {

    OperationErroneTransactionResponseDto processOperationErroneTransaction(OperationErroneTransactionRequestDto requestDto);

    void syncOperationErroneFromTransaction(Long operationErroneId, LocalDate dateValeur, LocalDate dateOperation, String libelle, String observation);

    /**
     * Propage le montant (et la date d'émission, si fournie) de la transaction modifiée vers la source :
     * la transaction est la source de vérité d'une opération déjà payée.
     */
    void syncOperationErroneMontantFromTransaction(Long operationErroneId, BigDecimal montant, LocalDate dateEmission);
}
