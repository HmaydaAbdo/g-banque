package staport.finance.gBanque.creditspot.validation.services;

import org.springframework.stereotype.Component;
import staport.finance.gBanque.creditspot.validation.dto.DeblocageCreditSpotTransactionRequest;
import staport.finance.gBanque.transactions.entities.Transaction;
import staport.finance.gBanque.transactions.enums.TransactionSource;
import staport.finance.gBanque.validation.dtos.lot.BatchValidationRequestDto;
import staport.finance.gBanque.validation.dtos.lot.OperationValideeDto;
import staport.finance.gBanque.validation.services.handlers.BatchValidationHandler;

/** Validation d'un déblocage de crédit spot pour {@code BatchValidationService} ; {@code banqueId} est obligatoire. */
@Component
public class DeblocageCreditSpotBatchValidationHandler implements BatchValidationHandler {

    private final IDeblocageCreditSpotValidationService validationService;

    public DeblocageCreditSpotBatchValidationHandler(IDeblocageCreditSpotValidationService validationService) {
        this.validationService = validationService;
    }

    @Override
    public TransactionSource source() {
        return TransactionSource.CREDIT_SPOT_DEBLOCAGE;
    }

    @Override
    public OperationValideeDto processOne(Long id, BatchValidationRequestDto requestDto) {
        Transaction transaction = validationService.valider(new DeblocageCreditSpotTransactionRequest(
                id, requestDto.banqueId(), requestDto.dateValeur(), requestDto.dateOperation(), requestDto.tauxTva(),
                requestDto.montantTva(), requestDto.libelle(), requestDto.observation(), requestDto.rapprochementId()));
        return new OperationValideeDto(id, transaction.getId(), transaction.getLibelle(), transaction.getDebit(), transaction.getCredit());
    }
}
