package staport.finance.gBanque.demandesCaution.config.services;

import staport.finance.gBanque.demandesCaution.config.dtos.DelaiOuvertureRequestDto;
import staport.finance.gBanque.demandesCaution.config.dtos.DemandeCautionParametresResponseDto;
import staport.finance.gBanque.demandesCaution.config.dtos.TauxTvaCommissionRequestDto;

import java.math.BigDecimal;

/** Paramètres du domaine Caution réglables depuis l'application. */
public interface IDemandeCautionParametresService {

    DemandeCautionParametresResponseDto getParametres();

    DemandeCautionParametresResponseDto modifierDelai(DelaiOuvertureRequestDto dto);

    DemandeCautionParametresResponseDto modifierTauxTva(TauxTvaCommissionRequestDto dto);

    /** Délai, en jours ouvrés, entre la date souhaitée de réception et la date d'ouverture. */
    int delaiJoursOuvres();

    /** Taux de TVA des commissions sur cautions, en fraction (0,10 pour 10 %), appliqué aux commissions calculées. */
    BigDecimal tauxTvaCommission();
}
