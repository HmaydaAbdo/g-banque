package staport.finance.gBanque.Agios.service;

import staport.finance.gBanque.Agios.dtos.AgiosRequestDto;
import staport.finance.gBanque.Agios.dtos.AgiosResponseDto;
import staport.finance.gBanque.Agios.enums.TypeAgios;

import java.math.BigDecimal;
import java.util.Map;


/**
 * Façade minimale du module Agios exposée aux modules étrangers
 * (architecture.md, "Encapsulation des domaines") — un sweep complet du module Agios exposerait
 * une interface plus large le cas échéant.
 */
public interface IAgiosService {

    AgiosResponseDto createAgios(AgiosRequestDto dto);

    /**
     * Montant de chaque agios trimestriel principal (facilité de caisse, droit constaté, préfinancement périodique)
     * d'une banque pour un trimestre : le facturé s'il existe, sinon le calculé. Un type sans agios sur la période est
     * absent du résultat ; un montant nul ou vide n'est pas retourné.
     */
    Map<TypeAgios, BigDecimal> montantsAgiosTrimestriels(Long banqueId, int annee, int trimestre);
}
