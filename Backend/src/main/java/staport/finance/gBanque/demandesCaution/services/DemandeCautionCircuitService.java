package staport.finance.gBanque.demandesCaution.services;

import jakarta.mail.MessagingException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import staport.finance.gBanque.Bank.entities.Banque;
import staport.finance.gBanque.Bank.repositories.BanqueRepository;
import staport.finance.gBanque.audit.AuditOperation;
import staport.finance.gBanque.audit.AuditableAction;
import staport.finance.gBanque.demandesCaution.config.services.ICourrierCautionConfigService;
import staport.finance.gBanque.demandesCaution.dtos.request.AffectationBanqueDto;
import staport.finance.gBanque.demandesCaution.dtos.request.EnvoiCourrierDto;
import staport.finance.gBanque.demandesCaution.dtos.response.ApercuCourrierDto;
import staport.finance.gBanque.demandesCaution.dtos.response.DemandeCautionResponseDto;
import staport.finance.gBanque.demandesCaution.dtos.response.DisponibiliteLigneDto;
import staport.finance.gBanque.demandesCaution.dtos.response.EnvoiEmailBanqueDto;
import staport.finance.gBanque.demandesCaution.entities.DemandeCaution;
import staport.finance.gBanque.demandesCaution.entities.EnvoiEmailBanque;
import staport.finance.gBanque.demandesCaution.enums.StatutDemandeCaution;
import staport.finance.gBanque.demandesCaution.mappers.DemandeCautionMapper;
import staport.finance.gBanque.demandesCaution.repositories.DemandeCautionRepository;
import staport.finance.gBanque.demandesCaution.repositories.EnvoiEmailBanqueRepository;
import staport.finance.gBanque.demandesCaution.repositories.ModeleStandardBanqueCautionRepository;
import staport.finance.gBanque.emails.EmailService;
import staport.finance.gBanque.exception.customExceptions.ResourceNotFoundException;
import staport.finance.gBanque.exception.customExceptions.ValidationException;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Circuit sans papier d'une demande de caution (GBAN-76, GBAN-77) : la Direction technique valide ou refuse, puis la
 * Direction financière choisit la banque et valide ou refuse. Une validation ou un refus porte sur une ou plusieurs
 * demandes à la fois, tout ou rien : une seule demande qui n'est pas à l'état attendu fait tout refuser.
 * Le courrier à la banque (un par demande) se prépare une fois la DAF passée.
 */
@Service
@Transactional(readOnly = true)
public class DemandeCautionCircuitService {

    private static final Logger log = LoggerFactory.getLogger(DemandeCautionCircuitService.class);

    private final DemandeCautionRepository demandes;
    private final BanqueRepository banques;
    private final EnvoiEmailBanqueRepository envois;
    private final ModeleStandardBanqueCautionRepository modeles;
    private final DemandeCautionMapper mapper;
    private final DisponibiliteLigneCautionService disponibilite;
    private final CourrierBanqueBuilder courriers;
    private final EmailService emailService;
    private final ICourrierCautionConfigService configCourrier;

    public DemandeCautionCircuitService(DemandeCautionRepository demandes, BanqueRepository banques,
                                        EnvoiEmailBanqueRepository envois, ModeleStandardBanqueCautionRepository modeles,
                                        DemandeCautionMapper mapper, DisponibiliteLigneCautionService disponibilite,
                                        CourrierBanqueBuilder courriers, EmailService emailService,
                                        ICourrierCautionConfigService configCourrier) {
        this.demandes = demandes;
        this.banques = banques;
        this.envois = envois;
        this.modeles = modeles;
        this.mapper = mapper;
        this.disponibilite = disponibilite;
        this.courriers = courriers;
        this.emailService = emailService;
        this.configCourrier = configCourrier;
    }

    // ── Direction technique ──────────────────────────────────────────────────

    @Transactional
    @AuditableAction(operation = AuditOperation.UPDATE, entity = DemandeCaution.class)
    public List<DemandeCautionResponseDto> validerParDt(List<Long> demandeIds, String username) {
        List<DemandeCaution> choisies = aLEtat(demandeIds, StatutDemandeCaution.A_VALIDER_DT, "À valider DT");
        choisies.forEach(d -> d.validerParDt(username));
        demandes.saveAll(choisies);
        log.info("Validation DT par {} — demande(s) {}", username, numeros(choisies));
        return choisies.stream().map(mapper::toDto).toList();
    }

    @Transactional
    @AuditableAction(operation = AuditOperation.UPDATE, entity = DemandeCaution.class)
    public List<DemandeCautionResponseDto> refuserParDt(List<Long> demandeIds, String motif, String username) {
        return refuser(aLEtat(demandeIds, StatutDemandeCaution.A_VALIDER_DT, "À valider DT"), motif, username, "DT");
    }

    // ── Direction financière ─────────────────────────────────────────────────

    /** La DAF valide chaque demande avec la banque qu'elle a choisie : une banque est obligatoire pour chacune. */
    @Transactional
    @AuditableAction(operation = AuditOperation.UPDATE, entity = DemandeCaution.class)
    public List<DemandeCautionResponseDto> validerParDaf(List<AffectationBanqueDto> affectations, String username) {
        Map<Long, Long> banqueParDemande = banqueParDemande(affectations);
        List<DemandeCaution> choisies = aLEtat(List.copyOf(banqueParDemande.keySet()), StatutDemandeCaution.A_VALIDER_DAF, "À valider DAF");
        List<String> sansBanque = choisies.stream().filter(d -> banqueParDemande.get(d.getId()) == null)
                .map(d -> "DC-" + d.getId()).toList();
        if (!sansBanque.isEmpty()) {
            throw new ValidationException("Choisissez la banque de chaque caution avant de valider. Banque manquante : "
                    + String.join(", ", sansBanque) + ".");
        }
        choisies.forEach(d -> d.validerParDaf(banque(banqueParDemande.get(d.getId())), username));
        demandes.saveAll(choisies);
        log.info("Validation DAF par {} — demande(s) {}", username, numeros(choisies));
        return choisies.stream().map(mapper::toDto).toList();
    }

    @Transactional
    @AuditableAction(operation = AuditOperation.UPDATE, entity = DemandeCaution.class)
    public List<DemandeCautionResponseDto> refuserParDaf(List<Long> demandeIds, String motif, String username) {
        return refuser(aLEtat(demandeIds, StatutDemandeCaution.A_VALIDER_DAF, "À valider DAF"), motif, username, "DAF");
    }

    /**
     * Situation des lignes de caution pour les banques proposées par la DAF (sans rien enregistrer). Les demandes sont
     * examinées dans l'ordre de leur numéro : le montant de chacune réduit le disponible de la suivante sur la même ligne.
     */
    public List<DisponibiliteLigneDto> disponibilites(List<AffectationBanqueDto> affectations) {
        Map<Long, Long> banqueParDemande = banqueParDemande(affectations);
        List<DemandeCaution> choisies = toutesOuErreur(demandes, List.copyOf(banqueParDemande.keySet()));
        Map<Long, Long> avecBanque = new LinkedHashMap<>();
        banqueParDemande.forEach((demandeId, banqueId) -> {
            if (banqueId != null) {
                avecBanque.put(demandeId, banqueId);
            }
        });
        return disponibilite.calculer(choisies, avecBanque);
    }

    // ── Courrier à la banque (un par demande) ────────────────────────────────

    public ApercuCourrierDto apercuCourrier(Long demandeId) {
        DemandeCaution demande = demandePourCourrier(demandeId);
        Banque banque = demande.getBanque();
        CourrierBanqueBuilder.Courrier courrier = courrier(demande);
        List<EnvoiEmailBanqueDto> historique = envois.findByDemandeIdOrderByEnvoyeLeDesc(demandeId).stream().map(this::versDto).toList();
        return new ApercuCourrierDto(demande.getId(), banque.getId(), banque.getNom(), courrier.objet(), courrier.corpsHtml(),
                courrier.piecesJointes().stream().map(p -> p.nom()).toList(), !historique.isEmpty(),
                banque.getEmailsCourrier() == null ? "" : banque.getEmailsCourrier(), configCourrier.getCopies(), historique);
    }

    @Transactional
    public EnvoiEmailBanqueDto envoyerCourrier(Long demandeId, EnvoiCourrierDto destinataires, String username) {
        DemandeCaution demande = demandePourCourrier(demandeId);
        Banque banque = demande.getBanque();
        CourrierBanqueBuilder.Courrier courrier = courrier(demande);
        try {
            emailService.envoyerAvecPiecesJointes(destinataires.destinataires(), destinataires.copies(), courrier.objet(),
                    courrier.corpsHtml(), courrier.piecesJointes());
        } catch (MessagingException ex) {
            log.warn("Envoi du courrier DC-{} à {} impossible : {}", demandeId, banque.getNom(), ex.getMessage());
            throw new ValidationException("Le courrier n'a pas pu être envoyé : " + ex.getMessage()
                    + " Vérifiez les adresses saisies puis réessayez.");
        }
        EnvoiEmailBanque trace = envois.save(EnvoiEmailBanque.trace(demande, banque, destinataires.destinataires().trim(),
                destinataires.copies() == null || destinataires.copies().isBlank() ? null : destinataires.copies().trim(),
                courrier.objet(), username));
        return versDto(trace);
    }

    // ── Outils ───────────────────────────────────────────────────────────────

    /** Demandes choisies, par numéro croissant ; erreur si l'une n'existe plus. */
    static List<DemandeCaution> toutesOuErreur(DemandeCautionRepository repository, List<Long> demandeIds) {
        Set<Long> ids = new LinkedHashSet<>(demandeIds);
        List<DemandeCaution> trouvees = repository.findAllById(ids).stream()
                .sorted(Comparator.comparing(DemandeCaution::getId)).toList();
        if (trouvees.size() != ids.size()) {
            throw new ResourceNotFoundException("Une des demandes sélectionnées n'existe plus.");
        }
        return trouvees;
    }

    private List<DemandeCaution> aLEtat(List<Long> demandeIds, StatutDemandeCaution attendu, String libelle) {
        List<DemandeCaution> choisies = toutesOuErreur(demandes, demandeIds);
        List<String> horsEtat = choisies.stream().filter(d -> d.getStatut() != attendu).map(d -> "DC-" + d.getId()).toList();
        if (!horsEtat.isEmpty()) {
            throw new ValidationException("Ces demandes ne sont plus « " + libelle + " » : " + String.join(", ", horsEtat)
                    + ". Rechargez la liste ; rien n'a été enregistré.");
        }
        return choisies;
    }

    private List<DemandeCautionResponseDto> refuser(List<DemandeCaution> choisies, String motif, String username, String direction) {
        String texte = motif.trim();
        choisies.forEach(d -> d.refuser(texte, username));
        demandes.saveAll(choisies);
        log.info("Refus {} par {} — demande(s) {}", direction, username, numeros(choisies));
        return choisies.stream().map(mapper::toDto).toList();
    }

    private static Map<Long, Long> banqueParDemande(List<AffectationBanqueDto> affectations) {
        Map<Long, Long> parDemande = new LinkedHashMap<>();
        affectations.forEach(a -> parDemande.put(a.demandeId(), a.banqueId()));
        return parDemande;
    }

    private DemandeCaution demandePourCourrier(Long demandeId) {
        DemandeCaution demande = demandes.findById(demandeId)
                .orElseThrow(() -> new ResourceNotFoundException("Demande de caution introuvable : " + demandeId));
        if (demande.getStatut() != StatutDemandeCaution.A_RECUPERER_SECRETARIAT
                && demande.getStatut() != StatutDemandeCaution.A_DEPOSER_PORTAIL) {
            throw new ValidationException("Le courrier à la banque se prépare une fois la demande validée par la DAF.");
        }
        return demande;
    }

    private CourrierBanqueBuilder.Courrier courrier(DemandeCaution demande) {
        return courriers.construire(demande.getBanque(), demande, modeles.findByBanqueId(demande.getBanque().getId()).orElse(null));
    }

    private Banque banque(Long id) {
        return banques.findById(id).orElseThrow(() -> new ResourceNotFoundException("Banque introuvable : " + id));
    }

    private static String numeros(List<DemandeCaution> choisies) {
        return choisies.stream().map(d -> "DC-" + d.getId()).collect(Collectors.joining(", "));
    }

    private EnvoiEmailBanqueDto versDto(EnvoiEmailBanque envoi) {
        return new EnvoiEmailBanqueDto(envoi.getId(), envoi.getDemande().getId(), envoi.getBanque().getId(), envoi.getBanque().getNom(),
                envoi.getDestinataires(), envoi.getCopies(), envoi.getObjet(), envoi.getEnvoyePar(), envoi.getEnvoyeLe());
    }
}
