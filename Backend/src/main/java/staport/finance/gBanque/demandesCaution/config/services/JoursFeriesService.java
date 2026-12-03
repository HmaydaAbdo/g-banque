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
import staport.finance.gBanque.demandesCaution.config.dtos.JourFerieDto;
import staport.finance.gBanque.demandesCaution.config.dtos.JourFeriePonctuelRequestDto;
import staport.finance.gBanque.demandesCaution.config.dtos.ReglageFeteRequestDto;
import staport.finance.gBanque.demandesCaution.config.entities.AnneeJoursNonOuvres;
import staport.finance.gBanque.demandesCaution.config.entities.FeteFeriee;
import staport.finance.gBanque.demandesCaution.config.entities.FeteFerieeConfirmation;
import staport.finance.gBanque.demandesCaution.config.entities.JourFeriePonctuel;
import staport.finance.gBanque.demandesCaution.config.entities.JourNonOuvre;
import staport.finance.gBanque.demandesCaution.config.repositories.FeteFerieeConfirmationRepository;
import staport.finance.gBanque.demandesCaution.config.repositories.FeteFerieeRepository;
import staport.finance.gBanque.demandesCaution.config.repositories.JourFeriePonctuelRepository;
import staport.finance.gBanque.demandesCaution.entities.DemandeCaution;
import staport.finance.gBanque.demandesCaution.enums.NatureJourNonOuvre;
import staport.finance.gBanque.demandesCaution.enums.StatutDemandeCaution;
import staport.finance.gBanque.demandesCaution.enums.TypeFeteFeriee;
import staport.finance.gBanque.demandesCaution.repositories.DemandeCautionRepository;
import staport.finance.gBanque.demandesCaution.services.DateSouhaiteeRegle;
import staport.finance.gBanque.exception.customExceptions.ResourceNotFoundException;
import staport.finance.gBanque.exception.customExceptions.ValidationException;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Jours fériés du domaine Caution (GBAN-82, GBAN-89, décisions HMAYDA du 30/11/2026).
 *
 * <p>Toute modification (date confirmée, jour ajouté ou retiré, réglage des fêtes) est enregistrée, réenregistre les
 * jours non ouvrés des années déjà enregistrées, puis recalcule aussitôt la date souhaitée de toutes les demandes
 * « À valider DT » dont l'ouverture est postérieure à aujourd'hui, y compris une date saisie à la main : la nouvelle
 * date est celle que propose la règle des jours ouvrés. Une demande dont l'ouverture est aujourd'hui ou passée n'est
 * pas modifiée (aucune date souhaitée valable ne peut lui être proposée). Seul « À valider DT » est recalculé : au-delà,
 * la DT a validé la demande avec cette date, qui ne doit plus changer.
 */
@Service
public class JoursFeriesService implements IJoursFeriesService {

    private static final Logger log = LoggerFactory.getLogger(JoursFeriesService.class);

    private final ReglesJoursOuvres regles;
    private final JoursNonOuvresService joursNonOuvres;
    private final FeteFerieeRepository fetes;
    private final FeteFerieeConfirmationRepository confirmations;
    private final JourFeriePonctuelRepository ponctuels;
    private final DemandeCautionRepository demandes;

    public JoursFeriesService(ReglesJoursOuvres regles, JoursNonOuvresService joursNonOuvres,
                              FeteFerieeRepository fetes, FeteFerieeConfirmationRepository confirmations,
                              JourFeriePonctuelRepository ponctuels, DemandeCautionRepository demandes) {
        this.regles = regles;
        this.joursNonOuvres = joursNonOuvres;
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
        CalendrierJoursFeries calendrier = joursNonOuvres.chargerCalendrier();
        Optional<AnneeJoursNonOuvres> enregistree = joursNonOuvres.annee(annee);
        if (enregistree.isEmpty()) {
            return new CalendrierJoursFeriesDto(annee, null, 0, calendrier.joursDeLAnnee(annee), calendrier.fetes());
        }
        List<JourNonOuvre> jours = joursNonOuvres.joursDeLAnnee(annee);
        List<JourFerieDto> feries = jours.stream().filter(j -> j.getNature() == NatureJourNonOuvre.JOUR_FERIE)
                .map(j -> new JourFerieDto(j.getDate(), j.getLibelle(), j.getTypeFete(), j.getStatut(), j.getFeteId(),
                        j.getAnneeHegire(), j.getPremierJour(), j.getPremierJourEstime(), j.getNombreJours(),
                        j.getPonctuelId()))
                .toList();
        int weekEnds = (int) jours.stream().filter(j -> j.getNature() == NatureJourNonOuvre.WEEK_END).count();
        return new CalendrierJoursFeriesDto(annee, enregistree.get().getEnregistreeLe(), weekEnds, feries,
                calendrier.fetes());
    }

    // ---- Date confirmée d'une fête religieuse ----

    @Override
    @Transactional
    @AuditableAction(operation = AuditOperation.UPDATE, entity = FeteFerieeConfirmation.class)
    public ImpactJoursFeriesDto confirmer(ConfirmationFeteRequestDto dto) {
        CalendrierJoursFeries.Fete fete = fete(dto.feteId());
        if (fete.type() != TypeFeteFeriee.RELIGIEUSE) {
            throw new ValidationException("Seule la date d'une fête religieuse se confirme : « " + fete.libelle()
                    + " » tombe chaque année à la même date.");
        }
        if (CalendrierJoursFeries.estimation(fete, dto.anneeHegire()).isEmpty()) {
            throw new ValidationException("L'année " + dto.anneeHegire() + " de l'hégire est hors du calendrier.");
        }
        FeteFerieeConfirmation confirmation = confirmations
                .findByFete_IdAndAnneeHegire(dto.feteId(), dto.anneeHegire())
                .orElseGet(() -> new FeteFerieeConfirmation(fetes.getReferenceById(dto.feteId()), dto.anneeHegire(),
                        dto.premierJour()));
        confirmation.setPremierJour(dto.premierJour());
        confirmations.saveAndFlush(confirmation);
        log.info("Jour férié confirmé : fête {} de l'année {} de l'hégire, premier jour le {}",
                dto.feteId(), dto.anneeHegire(), dto.premierJour());
        return appliquer();
    }

    // ---- Jour férié ponctuel ----

    @Override
    @Transactional
    @AuditableAction(operation = AuditOperation.CREATE, entity = JourFeriePonctuel.class)
    public ImpactJoursFeriesDto ajouterPonctuel(JourFeriePonctuelRequestDto dto) {
        if (ponctuels.existsByDate(dto.date())) {
            throw new ValidationException("Un jour férié est déjà ajouté le " + dto.date() + ".");
        }
        ponctuels.saveAndFlush(new JourFeriePonctuel(dto.date(), dto.libelle().trim()));
        log.info("Jour férié ajouté : {} ({})", dto.date(), dto.libelle().trim());
        return appliquer();
    }

    @Override
    @Transactional
    @AuditableAction(operation = AuditOperation.DELETE, entity = JourFeriePonctuel.class)
    public ImpactJoursFeriesDto retirerPonctuel(Long id) {
        if (!ponctuels.existsById(id)) {
            throw new ResourceNotFoundException("Jour férié introuvable (n° " + id + ").");
        }
        ponctuels.deleteById(id);
        ponctuels.flush();
        log.info("Jour férié ajouté retiré (n° {})", id);
        return appliquer();
    }

    // ---- Réglage des fêtes de chaque année ----

    @Override
    @Transactional
    @AuditableAction(operation = AuditOperation.UPDATE, entity = FeteFeriee.class)
    public ImpactJoursFeriesDto reglerFetes(List<ReglageFeteRequestDto> reglages) {
        if (reglages == null || reglages.isEmpty()) {
            throw new ValidationException("Aucune fête à régler.");
        }
        Set<Long> vus = new HashSet<>();
        for (ReglageFeteRequestDto reglage : reglages) {
            if (!vus.add(reglage.id())) {
                throw new ValidationException("La fête n° " + reglage.id() + " est réglée deux fois.");
            }
            CalendrierJoursFeries.Fete fete = fete(reglage.id());
            if (fete.type() == TypeFeteFeriee.CIVILE && reglage.nombreJours() != fete.nombreJours()) {
                throw new ValidationException("La durée de « " + fete.libelle() + " » n'est pas modifiable : "
                        + "seules les fêtes religieuses ont un nombre de jours réglable.");
            }
        }
        for (ReglageFeteRequestDto reglage : reglages) {
            FeteFeriee fete = fetes.getReferenceById(reglage.id());
            fete.setActive(reglage.active());
            fete.setNombreJours(reglage.nombreJours());
        }
        fetes.flush();
        log.info("Fêtes fériées réglées : {}", reglages);
        return appliquer();
    }

    private CalendrierJoursFeries.Fete fete(Long id) {
        return joursNonOuvres.chargerCalendrier().fete(id)
                .orElseThrow(() -> new ResourceNotFoundException("Fête introuvable (n° " + id + ")."));
    }

    // ---- Jours non ouvrés et dates souhaitées ----

    /** Réenregistre les jours non ouvrés puis remet à la règle les demandes « À valider DT » à ouverture future. */
    private ImpactJoursFeriesDto appliquer() {
        joursNonOuvres.reenregistrerAnnees();
        ReglesJoursOuvres.invalider();
        ReglesJoursOuvres.Regles r = regles.courantes();
        LocalDate aujourdhui = LocalDate.now();
        List<ChangementDateSouhaiteeDto> changements = new ArrayList<>();
        List<DemandeCaution> modifiees = new ArrayList<>();
        for (DemandeCaution demande : demandes.findByStatutAndDateOuvertureAfterOrderByDateOuvertureAscIdAsc(
                StatutDemandeCaution.A_VALIDER_DT, aujourdhui)) {
            LocalDate nouvelle = DateSouhaiteeRegle.proposer(demande.getDateOuverture(), r.delai(), aujourdhui,
                    r.calendrier());
            if (!nouvelle.equals(demande.getDateSouhaitee())) {
                changements.add(new ChangementDateSouhaiteeDto(demande.getId(), demande.getReferenceContexte(),
                        demande.getDateOuverture(), demande.getDateSouhaitee(), nouvelle));
                demande.setDateSouhaitee(nouvelle);
                modifiees.add(demande);
            }
        }
        if (!modifiees.isEmpty()) {
            demandes.saveAll(modifiees);
            log.info("Dates souhaitées recalculées après modification des jours fériés : {} demande(s)",
                    modifiees.size());
        }
        return new ImpactJoursFeriesDto(changements);
    }
}
