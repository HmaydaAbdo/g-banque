package staport.finance.gBanque.demandesCaution.config.services;

import staport.finance.gBanque.demandesCaution.config.dtos.CalendrierJoursFeriesDto;
import staport.finance.gBanque.demandesCaution.config.dtos.ConfirmationFeteRequestDto;
import staport.finance.gBanque.demandesCaution.config.dtos.ImpactJoursFeriesDto;
import staport.finance.gBanque.demandesCaution.config.dtos.JourFeriePonctuelRequestDto;
import staport.finance.gBanque.demandesCaution.config.dtos.ReglageFeteRequestDto;

import java.util.List;

/**
 * Jours fériés du domaine Caution (GBAN-82, GBAN-89). Chaque modification est enregistrée, réenregistre les jours non
 * ouvrés et recalcule aussitôt la date souhaitée des demandes « À valider DT » ; elle renvoie les dates changées.
 */
public interface IJoursFeriesService {

    CalendrierJoursFeriesDto calendrier(int annee);

    ImpactJoursFeriesDto confirmer(ConfirmationFeteRequestDto dto);

    ImpactJoursFeriesDto ajouterPonctuel(JourFeriePonctuelRequestDto dto);

    ImpactJoursFeriesDto retirerPonctuel(Long id);

    ImpactJoursFeriesDto reglerFetes(List<ReglageFeteRequestDto> reglages);
}
