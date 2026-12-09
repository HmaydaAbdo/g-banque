package staport.finance.gBanque.demandesCaution.services;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import staport.finance.gBanque.audit.AuditOperation;
import staport.finance.gBanque.audit.AuditableAction;
import staport.finance.gBanque.demandesCaution.dtos.response.DemandeCautionResponseDto;
import staport.finance.gBanque.demandesCaution.dtos.response.FichierModeleStandardCautionDto;
import staport.finance.gBanque.demandesCaution.entities.DemandeCaution;
import staport.finance.gBanque.demandesCaution.entities.ModeleStandardBanqueCaution;
import staport.finance.gBanque.demandesCaution.enums.StatutDemandeCaution;
import staport.finance.gBanque.demandesCaution.mappers.DemandeCautionMapper;
import staport.finance.gBanque.demandesCaution.repositories.DemandeCautionRepository;
import staport.finance.gBanque.demandesCaution.repositories.EnvoiEmailBanqueRepository;
import staport.finance.gBanque.demandesCaution.repositories.ModeleStandardBanqueCautionRepository;
import staport.finance.gBanque.exception.customExceptions.FileStorageException;
import staport.finance.gBanque.exception.customExceptions.ResourceNotFoundException;
import staport.finance.gBanque.exception.customExceptions.ValidationException;

import java.io.IOException;
import java.util.Locale;
import java.util.Set;

/**
 * Demande de caution remplie à la main puis scannée (GBAN-96). Pour une banque qui refuse les demandes préremplies et une
 * demande à modèle standard, le formulaire vierge de la banque (modèle standard du référentiel, jamais modifié) est
 * imprimé, rempli à la main, signé puis scanné. Marchés ou Finance joint le scan à la demande ; le courrier à la banque
 * l'envoie à la place du modèle vierge. Disponible une fois la demande validée par la DAF, modifiable jusqu'à l'envoi du
 * courrier.
 */
@Service
@Transactional(readOnly = true)
public class DemandeSigneeService {

    private static final Logger log = LoggerFactory.getLogger(DemandeSigneeService.class);

    /** 10 Mo au plus, un seul fichier par demande. */
    static final long TAILLE_MAX = 10L * 1024 * 1024;
    private static final Set<String> EXTENSIONS = Set.of("pdf", "doc", "docx");

    private final DemandeCautionRepository demandes;
    private final EnvoiEmailBanqueRepository envois;
    private final ModeleStandardBanqueCautionRepository modeles;
    private final DemandeCautionMapper mapper;

    public DemandeSigneeService(DemandeCautionRepository demandes, EnvoiEmailBanqueRepository envois,
                                ModeleStandardBanqueCautionRepository modeles, DemandeCautionMapper mapper) {
        this.demandes = demandes;
        this.envois = envois;
        this.modeles = modeles;
        this.mapper = mapper;
    }

    /** Formulaire vierge de la banque choisie, à imprimer : le fichier du modèle standard, tel qu'enregistré. */
    public FichierModeleStandardCautionDto formulaireVierge(Long demandeId) {
        DemandeCaution demande = concernee(demandeId);
        ModeleStandardBanqueCaution modele = modeles.findByBanqueId(demande.getBanque().getId())
                .orElseThrow(() -> new ValidationException("Aucun modèle standard n'est enregistré pour la banque "
                        + demande.getBanque().getNom() + " : ajoutez-le dans « Modèles standards »."));
        return new FichierModeleStandardCautionDto(modele.getNomFichier(), modele.getContenu());
    }

    /** Scan signé déjà joint à la demande. */
    public FichierModeleStandardCautionDto telecharger(Long demandeId) {
        DemandeCaution demande = concernee(demandeId);
        if (!demande.aDemandeSignee()) {
            throw new ResourceNotFoundException("Aucune demande signée n'est jointe à la demande DC-" + demandeId + ".");
        }
        return new FichierModeleStandardCautionDto(demande.getDemandeSigneeNomFichier(), demande.getDemandeSigneeContenu());
    }

    /** Joint le scan, ou remplace celui qui existe ; l'auteur et son département sont enregistrés. */
    @Transactional
    @AuditableAction(operation = AuditOperation.UPDATE, entity = DemandeCaution.class)
    public DemandeCautionResponseDto joindre(Long demandeId, MultipartFile fichier, Authentication auth) {
        DemandeCaution demande = modifiable(demandeId);
        String nom = verifier(fichier);
        try {
            demande.joindreDemandeSignee(nom, typeContenu(nom, fichier.getContentType()), fichier.getBytes(),
                    auth.getName(), departement(auth));
        } catch (IOException ex) {
            throw new FileStorageException("Impossible de lire la demande signée.", ex);
        }
        log.info("Demande signée jointe à DC-{} par {} ({})", demandeId, auth.getName(), demande.getDemandeSigneeDepartement());
        return mapper.toDto(demandes.save(demande));
    }

    /** Retire le scan, tant que le courrier n'est pas parti. */
    @Transactional
    @AuditableAction(operation = AuditOperation.UPDATE, entity = DemandeCaution.class)
    public DemandeCautionResponseDto retirer(Long demandeId, String username) {
        DemandeCaution demande = modifiable(demandeId);
        if (!demande.aDemandeSignee()) {
            throw new ValidationException("Aucune demande signée n'est jointe à la demande DC-" + demandeId + ".");
        }
        demande.retirerDemandeSignee();
        log.info("Demande signée retirée de DC-{} par {}", demandeId, username);
        return mapper.toDto(demandes.save(demande));
    }

    // ── Règles ───────────────────────────────────────────────────────────────

    /** Demande validée par la DAF pour une banque qui exige une demande remplie à la main, à modèle standard. */
    private DemandeCaution concernee(Long demandeId) {
        DemandeCaution demande = demandes.findById(demandeId)
                .orElseThrow(() -> new ResourceNotFoundException("Demande de caution introuvable : " + demandeId));
        if (demande.getStatut() != StatutDemandeCaution.A_RECUPERER_SECRETARIAT
                && demande.getStatut() != StatutDemandeCaution.A_DEPOSER_PORTAIL) {
            throw new ValidationException("La demande de la banque se prépare une fois la demande validée par la DAF.");
        }
        if (!demande.exigeDemandeSignee()) {
            throw new ValidationException("La banque de cette demande n'exige pas de demande remplie à la main, ou la demande "
                    + "est à modèle spécifique.");
        }
        return demande;
    }

    private DemandeCaution modifiable(Long demandeId) {
        DemandeCaution demande = concernee(demandeId);
        if (envois.existsByDemandeId(demandeId)) {
            throw new ValidationException("Le courrier à la banque est déjà parti pour la demande DC-" + demandeId
                    + " : la demande signée ne peut plus être modifiée.");
        }
        return demande;
    }

    private static String verifier(MultipartFile fichier) {
        if (fichier == null || fichier.isEmpty()) {
            throw new ValidationException("Choisissez le fichier de la demande signée.");
        }
        if (fichier.getSize() > TAILLE_MAX) {
            throw new ValidationException("Le fichier dépasse 10 Mo.");
        }
        String nom = fichier.getOriginalFilename() == null ? "demande-signee" : fichier.getOriginalFilename();
        int point = nom.lastIndexOf('.');
        String extension = point < 0 ? "" : nom.substring(point + 1).toLowerCase(Locale.ROOT);
        if (!EXTENSIONS.contains(extension)) {
            throw new ValidationException("Seuls les fichiers PDF ou Word (.pdf, .doc, .docx) sont acceptés.");
        }
        return nom;
    }

    private static String typeContenu(String nom, String declare) {
        String minuscule = nom.toLowerCase(Locale.ROOT);
        if (minuscule.endsWith(".pdf")) {
            return "application/pdf";
        }
        if (minuscule.endsWith(".docx")) {
            return "application/vnd.openxmlformats-officedocument.wordprocessingml.document";
        }
        return declare == null || declare.isBlank() ? "application/msword" : declare;
    }

    /** Département de l'auteur : Marchés, Finance ou, à défaut, Administration (administrateur système). */
    static String departement(Authentication auth) {
        boolean finance = false;
        boolean marches = false;
        for (GrantedAuthority a : auth.getAuthorities()) {
            String droit = a.getAuthority();
            finance |= droit.startsWith("DEPT_Finance:");
            marches |= droit.startsWith("DEPT_MARCHES:");
        }
        if (marches) {
            return "Marchés";
        }
        return finance ? "Finance" : "Administration";
    }
}
