package staport.finance.gBanque.demandesCaution.services;

import jakarta.mail.MessagingException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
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
import staport.finance.gBanque.demandesCaution.dtos.response.DossierSignatureDto;
import staport.finance.gBanque.demandesCaution.dtos.response.EnvoiEmailBanqueDto;
import staport.finance.gBanque.demandesCaution.dtos.response.FichierModeleStandardCautionDto;
import staport.finance.gBanque.demandesCaution.dtos.response.ScanDossierDto;
import staport.finance.gBanque.demandesCaution.entities.DemandeCaution;
import staport.finance.gBanque.demandesCaution.entities.DossierSignature;
import staport.finance.gBanque.demandesCaution.entities.EnvoiEmailBanque;
import staport.finance.gBanque.demandesCaution.enums.StatutDemandeCaution;
import staport.finance.gBanque.demandesCaution.mappers.DemandeCautionMapper;
import staport.finance.gBanque.demandesCaution.repositories.DemandeCautionRepository;
import staport.finance.gBanque.demandesCaution.repositories.DossierSignatureRepository;
import staport.finance.gBanque.demandesCaution.repositories.EnvoiEmailBanqueRepository;
import staport.finance.gBanque.demandesCaution.repositories.ModeleStandardBanqueCautionRepository;
import staport.finance.gBanque.emails.EmailService;
import staport.finance.gBanque.exception.customExceptions.DuplicateEntryException;
import staport.finance.gBanque.exception.customExceptions.FileStorageException;
import staport.finance.gBanque.exception.customExceptions.ResourceNotFoundException;
import staport.finance.gBanque.exception.customExceptions.ValidationException;

import java.io.IOException;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
public class DossierSignatureService implements IDossierSignatureService {

    private static final Logger log = LoggerFactory.getLogger(DossierSignatureService.class);
    private static final Set<String> EXTENSIONS_SCAN = Set.of("pdf", "png", "jpg", "jpeg");

    private final DossierSignatureRepository dossiers;
    private final DemandeCautionRepository demandes;
    private final EnvoiEmailBanqueRepository envois;
    private final BanqueRepository banques;
    private final ModeleStandardBanqueCautionRepository modeles;
    private final DemandeCautionMapper mapper;
    private final DisponibiliteLigneCautionService disponibilite;
    private final CourrierBanqueBuilder courriers;
    private final EmailService emailService;
    private final ICourrierCautionConfigService configCourrier;
    private final DossierSignaturePdfService documentPdf;

    public DossierSignatureService(DossierSignatureRepository dossiers, DemandeCautionRepository demandes,
                                   EnvoiEmailBanqueRepository envois, BanqueRepository banques,
                                   ModeleStandardBanqueCautionRepository modeles, DemandeCautionMapper mapper,
                                   DisponibiliteLigneCautionService disponibilite, CourrierBanqueBuilder courriers,
                                   EmailService emailService,
                                   ICourrierCautionConfigService configCourrier, DossierSignaturePdfService documentPdf) {
        this.dossiers = dossiers;
        this.demandes = demandes;
        this.envois = envois;
        this.banques = banques;
        this.modeles = modeles;
        this.mapper = mapper;
        this.disponibilite = disponibilite;
        this.courriers = courriers;
        this.emailService = emailService;
        this.configCourrier = configCourrier;
        this.documentPdf = documentPdf;
    }

    // ── Ouverture et consultation ────────────────────────────────────────────

    @Override
    @Transactional
    @AuditableAction(operation = AuditOperation.CREATE, entity = DossierSignature.class)
    public DossierSignatureDto ouvrir(List<Long> demandeIds, String username) {
        Set<Long> ids = new LinkedHashSet<>(demandeIds);
        List<DemandeCaution> choisies = demandes.findAllById(ids).stream().sorted(Comparator.comparing(DemandeCaution::getId)).toList();
        if (choisies.size() != ids.size()) {
            throw new ResourceNotFoundException("Une des demandes sélectionnées n'existe plus.");
        }
        for (DemandeCaution demande : choisies) {
            if (demande.getStatut() != StatutDemandeCaution.A_SIGNER_DT) {
                throw new ValidationException("La demande n° " + demande.getId()
                        + " n'est plus « À signer DT » : elle ne peut plus figurer dans un nouveau document.");
            }
        }
        Set<Long> dossiersExistants = choisies.stream().map(DemandeCaution::getDossier)
                .filter(java.util.Objects::nonNull).map(DossierSignature::getId).collect(Collectors.toSet());
        if (!dossiersExistants.isEmpty()) {
            if (dossiersExistants.size() == 1) {
                DossierSignature existant = dossiers.findById(dossiersExistants.iterator().next()).orElseThrow();
                Set<Long> contenu = existant.getDemandes().stream().map(DemandeCaution::getId).collect(Collectors.toSet());
                if (contenu.equals(ids)) {
                    return versDto(existant);
                }
            }
            DemandeCaution deja = choisies.stream().filter(d -> d.getDossier() != null).findFirst().orElseThrow();
            throw new DuplicateEntryException("La demande n° " + deja.getId() + " figure déjà dans le document DS-"
                    + deja.getDossier().getId() + ". Rouvrez ce document, ou défaites-le tant que la DT ne l'a pas signé.");
        }
        DossierSignature dossier = dossiers.save(DossierSignature.nouveau(username));
        for (DemandeCaution demande : choisies) {
            demande.setDossier(dossier);
        }
        demandes.saveAll(choisies);
        dossier.getDemandes().addAll(choisies);
        log.info("Dossier de signature DS-{} ouvert — {} demande(s), auteur : {}", dossier.getId(), choisies.size(), username);
        return versDto(dossier);
    }

    @Override
    public DossierSignatureDto consulter(Long id) {
        return versDto(trouver(id));
    }

    @Override
    @Transactional
    @AuditableAction(operation = AuditOperation.DELETE, entity = DossierSignature.class)
    public void dissoudre(Long id) {
        DossierSignature dossier = trouver(id);
        if (dossier.getStatut() != StatutDemandeCaution.A_SIGNER_DT) {
            throw new ValidationException("Le document DS-" + id + " est déjà signé par la DT : il ne peut plus être défait.");
        }
        for (DemandeCaution demande : dossier.getDemandes()) {
            demande.setDossier(null);
        }
        demandes.saveAll(dossier.getDemandes());
        dossiers.delete(dossier);
        log.info("Dossier de signature DS-{} défait", id);
    }

    // ── Scan signé par la DT ─────────────────────────────────────────────────

    @Override
    @Transactional
    @AuditableAction(operation = AuditOperation.UPDATE, entity = DossierSignature.class)
    public DossierSignatureDto deposerScanDt(Long id, MultipartFile fichier, String username) {
        DossierSignature dossier = trouver(id);
        if (dossier.getStatut() == StatutDemandeCaution.A_RECUPERER_SECRETARIAT) {
            throw new ValidationException("Le document DS-" + id + " est déjà signé par la DT et la DAF : le scan de la DT ne se remplace plus.");
        }
        byte[] contenu = lire(fichier);
        dossier.deposerScanDt(nomFichier(fichier), typeFichier(fichier), contenu, username);
        dossier.setStatut(StatutDemandeCaution.A_SIGNER_DAF);
        changerStatut(dossier, StatutDemandeCaution.A_SIGNER_DAF);
        log.info("Scan DT déposé sur DS-{} par {} — demandes « À signer DAF »", id, username);
        return versDto(dossier);
    }

    // ── Banques et lignes ────────────────────────────────────────────────────

    @Override
    @Transactional
    @AuditableAction(operation = AuditOperation.UPDATE, entity = DossierSignature.class)
    public DossierSignatureDto enregistrerBanques(Long id, List<AffectationBanqueDto> affectations) {
        DossierSignature dossier = trouver(id);
        exigerStatut(dossier, StatutDemandeCaution.A_SIGNER_DAF, "Les banques se saisissent une fois le document signé par la DT déposé,"
                + " et avant le dépôt du document signé par la DAF.");
        Map<Long, DemandeCaution> parId = demandesParId(dossier);
        for (AffectationBanqueDto affectation : affectations) {
            DemandeCaution demande = demandeDuDossier(parId, affectation.demandeId(), id);
            demande.setBanque(affectation.banqueId() == null ? null : banque(affectation.banqueId()));
        }
        demandes.saveAll(parId.values());
        return versDto(dossier);
    }

    @Override
    public List<DisponibiliteLigneDto> disponibilites(Long id, List<AffectationBanqueDto> affectations) {
        DossierSignature dossier = trouver(id);
        Map<Long, DemandeCaution> parId = demandesParId(dossier);
        Map<Long, Long> banqueParDemande = new LinkedHashMap<>();
        parId.values().forEach(d -> {
            if (d.getBanque() != null) {
                banqueParDemande.put(d.getId(), d.getBanque().getId());
            }
        });
        for (AffectationBanqueDto affectation : affectations) {
            demandeDuDossier(parId, affectation.demandeId(), id);
            if (affectation.banqueId() == null) {
                banqueParDemande.remove(affectation.demandeId());
            } else {
                banqueParDemande.put(affectation.demandeId(), affectation.banqueId());
            }
        }
        return disponibilite.calculer(new ArrayList<>(parId.values()), banqueParDemande);
    }

    // ── Scan signé par la DT et la DAF ───────────────────────────────────────

    @Override
    @Transactional
    @AuditableAction(operation = AuditOperation.UPDATE, entity = DossierSignature.class)
    public DossierSignatureDto deposerScanSigne(Long id, MultipartFile fichier, String username) {
        DossierSignature dossier = trouver(id);
        if (dossier.getStatut() == StatutDemandeCaution.A_SIGNER_DT) {
            throw new ValidationException("Déposez d'abord le document signé par la Direction technique.");
        }
        if (!envois.findByDossierIdOrderByEnvoyeLeDesc(id).isEmpty()) {
            throw new ValidationException("Un courrier a déjà été envoyé avec ce document : le scan ne se remplace plus.");
        }
        List<String> sansBanque = dossier.getDemandes().stream().filter(d -> d.getBanque() == null)
                .sorted(Comparator.comparing(DemandeCaution::getId)).map(d -> "DC-" + d.getId()).toList();
        if (!sansBanque.isEmpty()) {
            throw new ValidationException("Renseignez la banque de chaque caution avant de déposer le document signé. Banque manquante : "
                    + String.join(", ", sansBanque) + ".");
        }
        byte[] contenu = lire(fichier);
        dossier.deposerScanSigne(nomFichier(fichier), typeFichier(fichier), contenu, username);
        changerStatut(dossier, StatutDemandeCaution.A_RECUPERER_SECRETARIAT);
        log.info("Scan DT + DAF déposé sur DS-{} par {} — demandes « À récupérer par secrétariat »", id, username);
        return versDto(dossier);
    }

    @Override
    public FichierModeleStandardCautionDto telechargerScan(Long id, boolean signeParLaDaf) {
        DossierSignature dossier = trouver(id);
        byte[] contenu = signeParLaDaf ? dossier.getScanSigneContenu() : dossier.getScanDtContenu();
        if (contenu == null) {
            throw new ResourceNotFoundException(signeParLaDaf ? "Le document signé par la DT et la DAF n'est pas déposé."
                    : "Le document signé par la DT n'est pas déposé.");
        }
        return new FichierModeleStandardCautionDto(signeParLaDaf ? dossier.getScanSigneNom() : dossier.getScanDtNom(), contenu);
    }

    @Override
    public FichierModeleStandardCautionDto telechargerDocument(Long id) {
        DossierSignature dossier = trouver(id);
        return new FichierModeleStandardCautionDto(DossierSignaturePdfService.nomFichier(id), documentPdf.generer(dossier));
    }

    // ── Courrier à la banque (un courrier par caution) ───────────────────────

    @Override
    public ApercuCourrierDto apercuCourrier(Long id, Long demandeId) {
        DossierSignature dossier = trouver(id);
        DemandeCaution demande = demandeDuDossier(demandesParId(dossier), demandeId, id);
        Banque banque = banqueDeLaDemande(demande);
        CourrierBanqueBuilder.Courrier courrier = courrier(dossier, demande, banque);
        return new ApercuCourrierDto(demande.getId(), banque.getId(), banque.getNom(), courrier.objet(), courrier.corpsHtml(),
                courrier.piecesJointes().stream().map(p -> p.nom()).toList(), envois.existsByDemandeId(demandeId),
                banque.getEmailsCourrier() == null ? "" : banque.getEmailsCourrier(), configCourrier.getCopies());
    }

    @Override
    @Transactional
    public EnvoiEmailBanqueDto envoyerCourrier(Long id, Long demandeId, EnvoiCourrierDto destinataires, String username) {
        DossierSignature dossier = trouver(id);
        DemandeCaution demande = demandeDuDossier(demandesParId(dossier), demandeId, id);
        Banque banque = banqueDeLaDemande(demande);
        CourrierBanqueBuilder.Courrier courrier = courrier(dossier, demande, banque);
        try {
            emailService.envoyerAvecPiecesJointes(destinataires.destinataires(), destinataires.copies(), courrier.objet(),
                    courrier.corpsHtml(), courrier.piecesJointes());
        } catch (MessagingException ex) {
            log.warn("Envoi du courrier DC-{} (DS-{}) à {} impossible : {}", demandeId, id, banque.getNom(), ex.getMessage());
            throw new ValidationException("Le courrier n'a pas pu être envoyé : " + ex.getMessage()
                    + " Vérifiez les adresses saisies puis réessayez.");
        }
        EnvoiEmailBanque trace = envois.save(EnvoiEmailBanque.trace(dossier, demande, banque, destinataires.destinataires().trim(),
                destinataires.copies() == null || destinataires.copies().isBlank() ? null : destinataires.copies().trim(),
                courrier.objet(), username));
        return versDto(trace);
    }

    // ── Outils ───────────────────────────────────────────────────────────────

    private CourrierBanqueBuilder.Courrier courrier(DossierSignature dossier, DemandeCaution demande, Banque banque) {
        exigerStatut(dossier, StatutDemandeCaution.A_RECUPERER_SECRETARIAT,
                "Le courrier se prépare une fois le document signé par la DT et la DAF déposé.");
        return courriers.construire(dossier, banque, demande, modeles.findByBanqueId(banque.getId()).orElse(null));
    }

    private static Banque banqueDeLaDemande(DemandeCaution demande) {
        if (demande.getBanque() == null) {
            throw new ValidationException("Aucune banque n'est renseignée pour la demande n° " + demande.getId() + ".");
        }
        return demande.getBanque();
    }

    private void changerStatut(DossierSignature dossier, StatutDemandeCaution statut) {
        dossier.setStatut(statut);
        dossier.getDemandes().forEach(d -> d.setStatut(statut));
        demandes.saveAll(dossier.getDemandes());
        dossiers.save(dossier);
    }

    private static void exigerStatut(DossierSignature dossier, StatutDemandeCaution attendu, String explication) {
        if (dossier.getStatut() != attendu) {
            throw new ValidationException("Action impossible à l'état actuel du document DS-" + dossier.getId() + ". " + explication);
        }
    }

    private Map<Long, DemandeCaution> demandesParId(DossierSignature dossier) {
        Map<Long, DemandeCaution> parId = new LinkedHashMap<>();
        dossier.getDemandes().stream().sorted(Comparator.comparing(DemandeCaution::getId)).forEach(d -> parId.put(d.getId(), d));
        return parId;
    }

    private static DemandeCaution demandeDuDossier(Map<Long, DemandeCaution> parId, Long demandeId, Long dossierId) {
        DemandeCaution demande = parId.get(demandeId);
        if (demande == null) {
            throw new ValidationException("La demande n° " + demandeId + " ne figure pas dans le document DS-" + dossierId + ".");
        }
        return demande;
    }

    private Banque banque(Long id) {
        return banques.findById(id).orElseThrow(() -> new ResourceNotFoundException("Banque introuvable : " + id));
    }

    private DossierSignature trouver(Long id) {
        return dossiers.findById(id).orElseThrow(() -> new ResourceNotFoundException("Document de signature introuvable : DS-" + id));
    }

    private byte[] lire(MultipartFile fichier) {
        if (fichier == null || fichier.isEmpty()) {
            throw new ValidationException("Choisissez le fichier du document signé (PDF, PNG ou JPEG).");
        }
        String extension = extension(nomFichier(fichier));
        if (!EXTENSIONS_SCAN.contains(extension)) {
            throw new ValidationException("Le document signé doit être un PDF, un PNG ou un JPEG.");
        }
        try {
            return fichier.getBytes();
        } catch (IOException ex) {
            throw new FileStorageException("Impossible de lire le document signé.", ex);
        }
    }

    private static String nomFichier(MultipartFile fichier) {
        String nom = fichier.getOriginalFilename();
        return nom == null || nom.isBlank() ? "document-signe.pdf" : nom;
    }

    private static String typeFichier(MultipartFile fichier) {
        return fichier.getContentType() == null ? "application/octet-stream" : fichier.getContentType();
    }

    private static String extension(String nom) {
        int point = nom.lastIndexOf('.');
        return point < 0 ? "" : nom.substring(point + 1).toLowerCase(Locale.ROOT);
    }

    private DossierSignatureDto versDto(DossierSignature dossier) {
        List<DemandeCautionResponseDto> liste = dossier.getDemandes().stream()
                .sorted(Comparator.comparing(DemandeCaution::getId)).map(mapper::toDto).toList();
        BigDecimal total = liste.stream().map(DemandeCautionResponseDto::montantCaution).reduce(BigDecimal.ZERO, BigDecimal::add);
        ScanDossierDto scanDt = dossier.getScanDtDeposeLe() == null ? null : new ScanDossierDto(dossier.getScanDtNom(),
                dossier.getScanDtType(), dossier.getScanDtDeposePar(), dossier.getScanDtDeposeLe());
        ScanDossierDto scanSigne = dossier.getScanSigneDeposeLe() == null ? null : new ScanDossierDto(dossier.getScanSigneNom(),
                dossier.getScanSigneType(), dossier.getScanSigneDeposePar(), dossier.getScanSigneDeposeLe());
        List<EnvoiEmailBanqueDto> historique = envois.findByDossierIdOrderByEnvoyeLeDesc(dossier.getId()).stream()
                .map(this::versDto).toList();
        return new DossierSignatureDto(dossier.getId(), dossier.getStatut(), dossier.getCreePar(), dossier.getCreatedAt(),
                total, liste, scanDt, scanSigne, historique);
    }

    private EnvoiEmailBanqueDto versDto(EnvoiEmailBanque envoi) {
        return new EnvoiEmailBanqueDto(envoi.getId(), envoi.getDemande().getId(), envoi.getBanque().getId(), envoi.getBanque().getNom(),
                envoi.getDestinataires(), envoi.getCopies(), envoi.getObjet(), envoi.getEnvoyePar(), envoi.getEnvoyeLe());
    }
}
