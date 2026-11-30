package staport.finance.gBanque.demandesCaution.config.services;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import staport.finance.gBanque.audit.AuditOperation;
import staport.finance.gBanque.audit.AuditableAction;
import staport.finance.gBanque.demandesCaution.config.dtos.CalendrierJoursFeriesDto;
import staport.finance.gBanque.demandesCaution.config.dtos.ChangementDateSouhaiteeDto;
import staport.finance.gBanque.demandesCaution.config.dtos.ConfirmationFeteRequestDto;
import staport.finance.gBanque.demandesCaution.config.dtos.ImpactJoursFeriesDto;
import staport.finance.gBanque.demandesCaution.config.dtos.JourFeriePonctuelRequestDto;
import staport.finance.gBanque.demandesCaution.config.dtos.ReglageFeteRequestDto;
import staport.finance.gBanque.demandesCaution.config.entities.FeteFeriee;
import staport.finance.gBanque.demandesCaution.config.entities.FeteFerieeConfirmation;
import staport.finance.gBanque.demandesCaution.config.entities.JourFeriePonctuel;
import staport.finance.gBanque.demandesCaution.config.repositories.FeteFerieeConfirmationRepository;
import staport.finance.gBanque.demandesCaution.config.repositories.FeteFerieeRepository;
import staport.finance.gBanque.demandesCaution.config.repositories.JourFeriePonctuelRepository;
import staport.finance.gBanque.demandesCaution.entities.DemandeCaution;
import staport.finance.gBanque.demandesCaution.enums.StatutDemandeCaution;
import staport.finance.gBanque.demandesCaution.enums.TypeFeteFeriee;
import staport.finance.gBanque.demandesCaution.repositories.DemandeCautionRepository;
import staport.finance.gBanque.demandesCaution.services.DateSouhaiteeRegle;
import staport.finance.gBanque.exception.customExceptions.ResourceNotFoundException;
import staport.finance.gBanque.exception.customExceptions.ValidationException;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Jours fériés du domaine Caution (GBAN-82, décisions HMAYDA du 30/11/2026).
 *
 * <p>Toute modification (date confirmée, jour ajouté ou retiré, réglage des fêtes) recalcule la date souhaitée de
 * toutes les demandes « À signer DT » dont l'ouverture est postérieure à aujourd'hui, y compris une date saisie à la
 * main : la nouvelle date est celle que propose la règle des jours ouvrés avec le nouveau calendrier. Une demande dont
 * l'ouverture est aujourd'hui ou passée n'est pas modifiée (aucune date souhaitée valable ne peut lui être proposée).
 * Seul « À signer DT » est recalculé : au-delà, la DT a signé un document qui porte la date, qui ne doit plus changer.
 */
@Service
public class JoursFeriesService implements IJoursFeriesService {

    private static final Logger log = LoggerFactory.getLogger(JoursFeriesService.class);

    private final ReglesJoursOuvres regles;
    private final FeteFerieeRepository fetes;
    private final FeteFerieeConfirmationRepository confirmations;
    private final JourFeriePonctuelRepository ponctuels;
    private final DemandeCautionRepository demandes;

    public JoursFeriesService(ReglesJoursOuvres regles, FeteFerieeRepository fetes,
                              FeteFerieeConfirmationRepository confirmations, JourFeriePonctuelRepository ponctuels,
                              DemandeCautionRepository demandes) {
        this.regles = regles;
        this.fetes = fetes;
        this.confirmations = confirmations;
        this.ponctuels = ponctuels;
        this.demandes = demandes;
    }

    @Override
    @Transactional(readOnly = true)
    public CalendrierJoursFeriesDto calendrier(int annee) {
        if (annee < 1900 || annee > 2100) {
            throw new ValidationException("L'année doit être comprise entre 1900 et 2100.");
        }
        CalendrierJoursFeries calendrier = regles.chargerCalendrier();
        return new CalendrierJoursFeriesDto(annee, calendrier.joursDeLAnnee(annee), calendrier.fetes());
    }

    // ---- Date confirmée d'une fête religieuse ----

    @Override
    @Transactional(readOnly = true)
    public ImpactJoursFeriesDto apercuConfirmation(ConfirmationFeteRequestDto dto) {
        return new ImpactJoursFeriesDto(false, changements(avecConfirmation(dto)));
    }

    @Override
    @Transactional
    @AuditableAction(operation = AuditOperation.UPDATE, entity = FeteFerieeConfirmation.class)
    public ImpactJoursFeriesDto confirmer(ConfirmationFeteRequestDto dto) {
        CalendrierJoursFeries nouveau = avecConfirmation(dto);
        FeteFeriee fete = fetes.getReferenceById(dto.feteId());
        FeteFerieeConfirmation confirmation = confirmations
                .findByFete_IdAndAnneeHegire(dto.feteId(), dto.anneeHegire())
                .orElseGet(() -> new FeteFerieeConfirmation(fete, dto.anneeHegire(), dto.premierJour()));
        confirmation.setPremierJour(dto.premierJour());
        confirmations.save(confirmation);
        log.info("Jour férié confirmé : fête {} de l'année {} de l'hégire, premier jour le {}",
                dto.feteId(), dto.anneeHegire(), dto.premierJour());
        return appliquer(nouveau);
    }

    private CalendrierJoursFeries avecConfirmation(ConfirmationFeteRequestDto dto) {
        CalendrierJoursFeries actuel = regles.chargerCalendrier();
        CalendrierJoursFeries.Fete fete = actuel.fete(dto.feteId())
                .orElseThrow(() -> new ResourceNotFoundException("Fête introuvable (n° " + dto.feteId() + ")."));
        if (fete.type() != TypeFeteFeriee.RELIGIEUSE) {
            throw new ValidationException("Seule la date d'une fête religieuse se confirme : « " + fete.libelle()
                    + " » tombe chaque année à la même date.");
        }
        if (CalendrierJoursFeries.estimation(fete, dto.anneeHegire()).isEmpty()) {
            throw new ValidationException("L'année " + dto.anneeHegire() + " de l'hégire est hors du calendrier.");
        }
        return actuel.avecConfirmation(dto.feteId(), dto.anneeHegire(), dto.premierJour());
    }

    // ---- Jour férié ponctuel ----

    @Override
    @Transactional(readOnly = true)
    public ImpactJoursFeriesDto apercuAjoutPonctuel(JourFeriePonctuelRequestDto dto) {
        return new ImpactJoursFeriesDto(false, changements(avecPonctuel(dto)));
    }

    @Override
    @Transactional
    @AuditableAction(operation = AuditOperation.CREATE, entity = JourFeriePonctuel.class)
    public ImpactJoursFeriesDto ajouterPonctuel(JourFeriePonctuelRequestDto dto) {
        CalendrierJoursFeries nouveau = avecPonctuel(dto);
        ponctuels.save(new JourFeriePonctuel(dto.date(), dto.libelle().trim()));
        log.info("Jour férié ajouté : {} ({})", dto.date(), dto.libelle().trim());
        return appliquer(nouveau);
    }

    private CalendrierJoursFeries avecPonctuel(JourFeriePonctuelRequestDto dto) {
        if (ponctuels.existsByDate(dto.date())) {
            throw new ValidationException("Un jour férié est déjà ajouté le " + dto.date() + ".");
        }
        return regles.chargerCalendrier().avecPonctuel(dto.date(), dto.libelle().trim());
    }

    @Override
    @Transactional(readOnly = true)
    public ImpactJoursFeriesDto apercuRetraitPonctuel(Long id) {
        return new ImpactJoursFeriesDto(false, changements(sansPonctuel(id)));
    }

    @Override
    @Transactional
    @AuditableAction(operation = AuditOperation.DELETE, entity = JourFeriePonctuel.class)
    public ImpactJoursFeriesDto retirerPonctuel(Long id) {
        CalendrierJoursFeries nouveau = sansPonctuel(id);
        ponctuels.deleteById(id);
        log.info("Jour férié ajouté retiré (n° {})", id);
        return appliquer(nouveau);
    }

    private CalendrierJoursFeries sansPonctuel(Long id) {
        if (!ponctuels.existsById(id)) {
            throw new ResourceNotFoundException("Jour férié introuvable (n° " + id + ").");
        }
        return regles.chargerCalendrier().sansPonctuel(id);
    }

    // ---- Réglage des fêtes de chaque année ----

    @Override
    @Transactional(readOnly = true)
    public ImpactJoursFeriesDto apercuReglageFetes(List<ReglageFeteRequestDto> reglages) {
        return new ImpactJoursFeriesDto(false, changements(avecReglages(reglages)));
    }

    @Override
    @Transactional
    @AuditableAction(operation = AuditOperation.UPDATE, entity = FeteFeriee.class)
    public ImpactJoursFeriesDto reglerFetes(List<ReglageFeteRequestDto> reglages) {
        CalendrierJoursFeries nouveau = avecReglages(reglages);
        for (ReglageFeteRequestDto reglage : reglages) {
            FeteFeriee fete = fetes.getReferenceById(reglage.id());
            fete.setActive(reglage.active());
            fete.setNombreJours(reglage.nombreJours());
        }
        log.info("Fêtes fériées réglées : {}", reglages);
        return appliquer(nouveau);
    }

    private CalendrierJoursFeries avecReglages(List<ReglageFeteRequestDto> reglages) {
        if (reglages == null || reglages.isEmpty()) {
            throw new ValidationException("Aucune fête à régler.");
        }
        CalendrierJoursFeries actuel = regles.chargerCalendrier();
        Set<Long> vus = new HashSet<>();
        Map<Long, CalendrierJoursFeries.Fete> nouvelles = new HashMap<>();
        for (ReglageFeteRequestDto reglage : reglages) {
            if (!vus.add(reglage.id())) {
                throw new ValidationException("La fête n° " + reglage.id() + " est réglée deux fois.");
            }
            CalendrierJoursFeries.Fete fete = actuel.fete(reglage.id())
                    .orElseThrow(() -> new ResourceNotFoundException("Fête introuvable (n° " + reglage.id() + ")."));
            if (fete.type() == TypeFeteFeriee.CIVILE && reglage.nombreJours() != fete.nombreJours()) {
                throw new ValidationException("La durée de « " + fete.libelle() + " » n'est pas modifiable : "
                        + "seules les fêtes religieuses ont un nombre de jours réglable.");
            }
            nouvelles.put(fete.id(), new CalendrierJoursFeries.Fete(fete.id(), fete.libelle(), fete.type(), fete.mois(),
                    fete.jour(), reglage.nombreJours(), reglage.active(), fete.ordre()));
        }
        return actuel.avecFetes(nouvelles);
    }

    // ---- Recalcul des dates souhaitées ----

    private ImpactJoursFeriesDto appliquer(CalendrierJoursFeries nouveau) {
        List<ChangementDateSouhaiteeDto> changements = changements(nouveau);
        if (!changements.isEmpty()) {
            Map<Long, LocalDate> nouvellesDates = new HashMap<>();
            changements.forEach(c -> nouvellesDates.put(c.demandeId(), c.nouvelleDate()));
            List<DemandeCaution> modifiees = demandes.findAllById(nouvellesDates.keySet());
            modifiees.forEach(d -> d.setDateSouhaitee(nouvellesDates.get(d.getId())));
            demandes.saveAll(modifiees);
            log.info("Dates souhaitées recalculées après modification des jours fériés : {} demande(s)", modifiees.size());
        }
        ReglesJoursOuvres.invalider();
        return new ImpactJoursFeriesDto(true, changements);
    }

    private List<ChangementDateSouhaiteeDto> changements(CalendrierJoursFeries nouveau) {
        LocalDate aujourdhui = LocalDate.now();
        int delai = regles.courantes().delai();
        List<ChangementDateSouhaiteeDto> changements = new ArrayList<>();
        for (DemandeCaution demande : demandes.findByStatutAndDateOuvertureAfterOrderByDateOuvertureAscIdAsc(
                StatutDemandeCaution.A_SIGNER_DT, aujourdhui)) {
            LocalDate nouvelle = DateSouhaiteeRegle.proposer(demande.getDateOuverture(), delai, aujourdhui, nouveau);
            if (!nouvelle.equals(demande.getDateSouhaitee())) {
                changements.add(new ChangementDateSouhaiteeDto(demande.getId(), demande.getReferenceContexte(),
                        demande.getDateOuverture(), demande.getDateSouhaitee(), nouvelle));
            }
        }
        return changements;
    }
}
