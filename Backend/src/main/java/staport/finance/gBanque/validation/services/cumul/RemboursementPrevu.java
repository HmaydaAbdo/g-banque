package staport.finance.gBanque.validation.services.cumul;

import staport.finance.gBanque.marches.entities.Marche;

import java.math.BigDecimal;

/** Un remboursement pas encore payé : son marché et son montant suffisent à calculer le dépassement qu'il provoquerait. */
public record RemboursementPrevu(Long id, Marche marche, BigDecimal montant) {
}
