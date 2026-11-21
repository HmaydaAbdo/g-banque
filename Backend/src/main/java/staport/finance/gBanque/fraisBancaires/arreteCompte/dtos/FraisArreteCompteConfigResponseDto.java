package staport.finance.gBanque.fraisBancaires.arreteCompte.dtos;

import java.math.BigDecimal;

public record FraisArreteCompteConfigResponseDto(Long id, Long banqueId, String banqueNom, BigDecimal montant) {}
