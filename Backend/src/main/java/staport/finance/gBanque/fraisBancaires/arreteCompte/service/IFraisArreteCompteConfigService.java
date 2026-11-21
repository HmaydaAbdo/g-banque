package staport.finance.gBanque.fraisBancaires.arreteCompte.service;

import staport.finance.gBanque.fraisBancaires.arreteCompte.dtos.FraisArreteCompteConfigRequestDto;
import staport.finance.gBanque.fraisBancaires.arreteCompte.dtos.FraisArreteCompteConfigResponseDto;

import java.util.List;

/** Administration du montant du frais d'arrêté de compte, par banque. */
public interface IFraisArreteCompteConfigService {

    List<FraisArreteCompteConfigResponseDto> findAll();

    FraisArreteCompteConfigResponseDto create(FraisArreteCompteConfigRequestDto dto);

    FraisArreteCompteConfigResponseDto update(Long id, FraisArreteCompteConfigRequestDto dto);

    void delete(Long id);
}
