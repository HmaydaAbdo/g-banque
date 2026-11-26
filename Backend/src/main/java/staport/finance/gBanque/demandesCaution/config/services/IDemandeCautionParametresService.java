package staport.finance.gBanque.demandesCaution.config.services;

import staport.finance.gBanque.demandesCaution.config.dtos.DelaiOuvertureRequestDto;
import staport.finance.gBanque.demandesCaution.config.dtos.DemandeCautionParametresResponseDto;

/** Paramètres du domaine Caution réglables depuis l'application. */
public interface IDemandeCautionParametresService {

    DemandeCautionParametresResponseDto getParametres();

    DemandeCautionParametresResponseDto modifierDelai(DelaiOuvertureRequestDto dto);

    /** Délai, en jours ouvrés, entre la date souhaitée de réception et la date d'ouverture. */
    int delaiJoursOuvres();
}
