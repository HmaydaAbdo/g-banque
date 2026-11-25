package staport.finance.gBanque.validation.services.cumul;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Un remboursement payé : de quoi le placer dans l'ordre chronologique et en cumuler le montant. */
public record LigneRemboursement(Long id, LocalDate dateValeur, BigDecimal montant) {
}
