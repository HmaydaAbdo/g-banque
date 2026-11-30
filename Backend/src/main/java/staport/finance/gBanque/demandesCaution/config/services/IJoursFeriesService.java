package staport.finance.gBanque.demandesCaution.config.services;

import staport.finance.gBanque.demandesCaution.config.dtos.CalendrierJoursFeriesDto;
import staport.finance.gBanque.demandesCaution.config.dtos.ConfirmationFeteRequestDto;
import staport.finance.gBanque.demandesCaution.config.dtos.ImpactJoursFeriesDto;
import staport.finance.gBanque.demandesCaution.config.dtos.JourFeriePonctuelRequestDto;
import staport.finance.gBanque.demandesCaution.config.dtos.ReglageFeteRequestDto;

import java.util.List;

/**
 * Jours fériés du domaine Caution (GBAN-82). Chaque modification existe en aperçu (rien n'est enregistré) et en
 * version enregistrée : la modification, puis le recalcul de la date souhaitée des demandes « À signer DT ».
 */
public interface IJoursFeriesService {

    CalendrierJoursFeriesDto calendrier(int annee);

    ImpactJoursFeriesDto apercuConfirmation(ConfirmationFeteRequestDto dto);

    ImpactJoursFeriesDto confirmer(ConfirmationFeteRequestDto dto);

    ImpactJoursFeriesDto apercuAjoutPonctuel(JourFeriePonctuelRequestDto dto);

    ImpactJoursFeriesDto ajouterPonctuel(JourFeriePonctuelRequestDto dto);

    ImpactJoursFeriesDto apercuRetraitPonctuel(Long id);

    ImpactJoursFeriesDto retirerPonctuel(Long id);

    ImpactJoursFeriesDto apercuReglageFetes(List<ReglageFeteRequestDto> reglages);

    ImpactJoursFeriesDto reglerFetes(List<ReglageFeteRequestDto> reglages);
}
