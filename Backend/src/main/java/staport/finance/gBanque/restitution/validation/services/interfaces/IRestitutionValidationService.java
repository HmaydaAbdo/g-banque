package staport.finance.gBanque.restitution.validation.services.interfaces;

import staport.finance.gBanque.restitution.validation.dto.RestitutionTransactionRequestDto;
import staport.finance.gBanque.restitution.validation.dto.RestitutionTransactionResponseDto;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Contrat de validation (rapprochement) du module Restitution (architecture.md, Règle 1).
 */
public interface IRestitutionValidationService {

    RestitutionTransactionResponseDto processRestitutionTransaction(RestitutionTransactionRequestDto requestDto);

    void syncRestitutionFromTransaction(Long restitutionId, LocalDate dateValeur, LocalDate dateOperation, String libelle, String observation);

    /**
     * Propage le montant (et la date d'émission, si fournie) de la transaction modifiée vers la source :
     * la transaction est la source de vérité d'une opération déjà payée.
     */
    void syncRestitutionMontantFromTransaction(Long restitutionId, BigDecimal montant, LocalDate dateEmission);
}
