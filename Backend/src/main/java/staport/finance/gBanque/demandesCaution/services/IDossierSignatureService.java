package staport.finance.gBanque.demandesCaution.services;

import org.springframework.web.multipart.MultipartFile;
import staport.finance.gBanque.demandesCaution.dtos.request.AffectationBanqueDto;
import staport.finance.gBanque.demandesCaution.dtos.request.EnvoiCourrierDto;
import staport.finance.gBanque.demandesCaution.dtos.response.ApercuCourrierDto;
import staport.finance.gBanque.demandesCaution.dtos.response.DisponibiliteLigneDto;
import staport.finance.gBanque.demandesCaution.dtos.response.DossierSignatureDto;
import staport.finance.gBanque.demandesCaution.dtos.response.EnvoiEmailBanqueDto;
import staport.finance.gBanque.demandesCaution.dtos.response.FichierModeleStandardCautionDto;

import java.util.List;

/** Circuit des demandes de caution après leur enregistrement : dossier de signature, scans, banques et courriers. */
public interface IDossierSignatureService {

    /** Ouvre (ou retrouve) le dossier de signature qui regroupe ces demandes « À signer DT ». */
    DossierSignatureDto ouvrir(List<Long> demandeIds, String username);

    DossierSignatureDto consulter(Long id);

    /** Défait un dossier dont la DT n'a pas encore signé : ses demandes redeviennent libres. */
    void dissoudre(Long id);

    /** Marchés dépose (ou remplace) le scan signé par la DT : les demandes passent à « À signer DAF ». */
    DossierSignatureDto deposerScanDt(Long id, MultipartFile fichier, String username);

    /** Finance enregistre les banques retenues par la DAF (enregistrement partiel possible). */
    DossierSignatureDto enregistrerBanques(Long id, List<AffectationBanqueDto> affectations);

    /** Situation des lignes de caution pour les banques proposées (sans rien enregistrer). */
    List<DisponibiliteLigneDto> disponibilites(Long id, List<AffectationBanqueDto> affectations);

    /** Finance dépose le scan signé par la DT et la DAF : les demandes passent à « À récupérer par secrétariat ». */
    DossierSignatureDto deposerScanSigne(Long id, MultipartFile fichier, String username);

    FichierModeleStandardCautionDto telechargerScan(Long id, boolean signeParLaDaf);

    /** PDF du document interne à faire signer, généré côté serveur à partir des demandes du dossier. */
    FichierModeleStandardCautionDto telechargerDocument(Long id);

    ApercuCourrierDto apercuCourrier(Long id, Long demandeId);

    EnvoiEmailBanqueDto envoyerCourrier(Long id, Long demandeId, EnvoiCourrierDto destinataires, String username);
}
