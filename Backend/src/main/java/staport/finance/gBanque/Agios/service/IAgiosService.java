package staport.finance.gBanque.Agios.service;

import staport.finance.gBanque.Agios.dtos.AgiosRequestDto;
import staport.finance.gBanque.Agios.dtos.AgiosResponseDto;


/**
 * Façade minimale du module Agios exposée aux modules étrangers.
 *
 * <p>Périmètre volontairement réduit à ce qu'exploite {@code ChargesFixesScheduler}
 * (architecture.md, "Encapsulation des domaines") — un sweep complet du module Agios exposerait
 * une interface plus large le cas échéant.
 */
public interface IAgiosService {

    AgiosResponseDto createAgios(AgiosRequestDto dto);
}
