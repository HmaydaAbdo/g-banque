package staport.finance.gBanque.demandesCaution.config.services;

import staport.finance.gBanque.demandesCaution.config.dtos.CourrierCautionConfigRequestDto;
import staport.finance.gBanque.demandesCaution.config.dtos.CourrierCautionConfigResponseDto;

/** Configuration du courrier de demande de caution (copies systématiques). */
public interface ICourrierCautionConfigService {

    CourrierCautionConfigResponseDto getConfig();

    CourrierCautionConfigResponseDto update(CourrierCautionConfigRequestDto dto);

    /** Adresses mises en copie par défaut ; chaîne vide si aucune n'est paramétrée. */
    String getCopies();
}
