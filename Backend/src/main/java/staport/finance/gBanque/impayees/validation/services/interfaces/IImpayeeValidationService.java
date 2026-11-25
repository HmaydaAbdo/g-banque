package staport.finance.gBanque.impayees.validation.services.interfaces;

import staport.finance.gBanque.impayees.validation.dto.ImpayeeTransactionRequestDto;
import staport.finance.gBanque.impayees.validation.dto.ImpayeeTransactionResponseDto;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Contrat de validation (rapprochement) du module Impayées (architecture.md, Règle 1).
 */
public interface IImpayeeValidationService {

    ImpayeeTransactionResponseDto processImpayeeTransaction(ImpayeeTransactionRequestDto requestDto);

    void syncImpayeeFromTransaction(Long impayeeId, LocalDate dateValeur, LocalDate dateOperation, String libelle, String observation);

    /**
     * Propage le montant (et la date d'émission, si fournie) de la transaction modifiée vers la source :
     * la transaction est la source de vérité d'une opération déjà payée.
     */
    void syncImpayeeMontantFromTransaction(Long impayeeId, BigDecimal montant, LocalDate dateEmission);
}
