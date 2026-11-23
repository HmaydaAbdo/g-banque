package staport.finance.gBanque.demandesCaution.controllers;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import staport.finance.gBanque.demandesCaution.dtos.request.AffectationsBanquesDto;
import staport.finance.gBanque.demandesCaution.dtos.request.EnvoiCourrierDto;
import staport.finance.gBanque.demandesCaution.dtos.request.OuvertureDossierDto;
import staport.finance.gBanque.demandesCaution.dtos.response.ApercuCourrierDto;
import staport.finance.gBanque.demandesCaution.dtos.response.DisponibiliteLigneDto;
import staport.finance.gBanque.demandesCaution.dtos.response.DossierSignatureDto;
import staport.finance.gBanque.demandesCaution.dtos.response.EnvoiEmailBanqueDto;
import staport.finance.gBanque.demandesCaution.dtos.response.FichierModeleStandardCautionDto;
import staport.finance.gBanque.demandesCaution.services.IDossierSignatureService;

import java.util.List;

@Tag(name = "Dossiers de signature", description = "Document imprimé des demandes de caution, scans signés, banques et courriers")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/dossiers-signature")
public class DossierSignatureController {

    private static final String CAUTION_ACCESS =
            "hasAuthority('SYSTEM_ADMIN') or hasAuthority('DEPT_Finance:MEMBER') or hasAuthority('DEPT_Finance:DIRECTOR')"
                    + " or hasAuthority('DEPT_MARCHES:MEMBER') or hasAuthority('DEPT_MARCHES:DIRECTOR')";
    /** Dépôt du scan signé par la DT : service Marchés. */
    private static final String MARCHES_OR_ADMIN =
            "hasAuthority('SYSTEM_ADMIN') or hasAuthority('DEPT_MARCHES:MEMBER') or hasAuthority('DEPT_MARCHES:DIRECTOR')";
    /** Banques, scan signé DT + DAF et courriers : service Finance. */
    private static final String FINANCE_OR_ADMIN =
            "hasAuthority('SYSTEM_ADMIN') or hasAuthority('DEPT_Finance:MEMBER') or hasAuthority('DEPT_Finance:DIRECTOR')";

    private final IDossierSignatureService service;

    public DossierSignatureController(IDossierSignatureService service) {
        this.service = service;
    }

    @Operation(summary = "Ouvrir le document de signature de demandes « À signer DT »",
            description = "Retrouve le document existant si exactement ces demandes y figurent déjà ; refuse une demande déjà placée dans un autre document.")
    @PostMapping
    @PreAuthorize(CAUTION_ACCESS)
    public ResponseEntity<DossierSignatureDto> ouvrir(@Valid @RequestBody OuvertureDossierDto dto, Authentication authentication) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.ouvrir(dto.demandeIds(), authentication.getName()));
    }

    @Operation(summary = "Consulter un document de signature")
    @GetMapping("/{id}")
    @PreAuthorize(CAUTION_ACCESS)
    public DossierSignatureDto consulter(@PathVariable Long id) {
        return service.consulter(id);
    }

    @Operation(summary = "Défaire un document non encore signé par la DT")
    @DeleteMapping("/{id}")
    @PreAuthorize(CAUTION_ACCESS)
    public ResponseEntity<Void> dissoudre(@PathVariable Long id) {
        service.dissoudre(id);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Télécharger le document interne à faire signer (PDF)",
            description = "PDF généré par le serveur : tableau des cautions (plusieurs demandes) ou formulaire détaillé (une demande), avec les cadres de signature DT et DAF.")
    @GetMapping("/{id}/document")
    @PreAuthorize(CAUTION_ACCESS)
    public ResponseEntity<ByteArrayResource> telechargerDocument(@PathVariable Long id) {
        FichierModeleStandardCautionDto document = service.telechargerDocument(id);
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(document.nomFichier()).build().toString())
                .header("X-Content-Type-Options", "nosniff")
                .body(new ByteArrayResource(document.contenu()));
    }

    @Operation(summary = "Déposer le scan signé par la DT", description = "Service Marchés. Les demandes passent à « À signer DAF ».")
    @PostMapping(value = "/{id}/scan-dt", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize(MARCHES_OR_ADMIN)
    public DossierSignatureDto deposerScanDt(@PathVariable Long id, @RequestPart("fichier") MultipartFile fichier,
                                             Authentication authentication) {
        return service.deposerScanDt(id, fichier, authentication.getName());
    }

    @Operation(summary = "Télécharger le scan signé par la DT")
    @GetMapping("/{id}/scan-dt")
    @PreAuthorize(CAUTION_ACCESS)
    public ResponseEntity<ByteArrayResource> telechargerScanDt(@PathVariable Long id) {
        return fichier(service.telechargerScan(id, false));
    }

    @Operation(summary = "Enregistrer les banques retenues par la DAF", description = "Service Finance. Enregistrement partiel possible.")
    @PutMapping("/{id}/banques")
    @PreAuthorize(FINANCE_OR_ADMIN)
    public DossierSignatureDto enregistrerBanques(@PathVariable Long id, @Valid @RequestBody AffectationsBanquesDto dto) {
        return service.enregistrerBanques(id, dto.affectations());
    }

    @Operation(summary = "Situation des lignes de caution pour des banques proposées",
            description = "Plafond, encours, disponible avant et après chaque demande ; un dépassement est signalé sans bloquer. N'enregistre rien.")
    @PostMapping("/{id}/disponibilites")
    @PreAuthorize(FINANCE_OR_ADMIN)
    public List<DisponibiliteLigneDto> disponibilites(@PathVariable Long id, @Valid @RequestBody AffectationsBanquesDto dto) {
        return service.disponibilites(id, dto.affectations());
    }

    @Operation(summary = "Déposer le scan signé par la DT et la DAF",
            description = "Service Finance. Chaque demande doit avoir sa banque. Les demandes passent à « À récupérer par secrétariat ».")
    @PostMapping(value = "/{id}/scan-signe", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize(FINANCE_OR_ADMIN)
    public DossierSignatureDto deposerScanSigne(@PathVariable Long id, @RequestPart("fichier") MultipartFile fichier,
                                                Authentication authentication) {
        return service.deposerScanSigne(id, fichier, authentication.getName());
    }

    @Operation(summary = "Télécharger le scan signé par la DT et la DAF")
    @GetMapping("/{id}/scan-signe")
    @PreAuthorize(CAUTION_ACCESS)
    public ResponseEntity<ByteArrayResource> telechargerScanSigne(@PathVariable Long id) {
        return fichier(service.telechargerScan(id, true));
    }

    @Operation(summary = "Aperçu du courrier standard d'une caution")
    @GetMapping("/{id}/courriers/{demandeId}")
    @PreAuthorize(FINANCE_OR_ADMIN)
    public ApercuCourrierDto apercuCourrier(@PathVariable Long id, @PathVariable Long demandeId) {
        return service.apercuCourrier(id, demandeId);
    }

    @Operation(summary = "Envoyer le courrier d'une caution à sa banque",
            description = "Service Finance. Un courrier par caution. Pièces jointes : document signé et modèle (standard de la banque ou spécifique).")
    @PostMapping("/{id}/courriers/{demandeId}")
    @PreAuthorize(FINANCE_OR_ADMIN)
    public ResponseEntity<EnvoiEmailBanqueDto> envoyerCourrier(@PathVariable Long id, @PathVariable Long demandeId,
                                                               @Valid @RequestBody EnvoiCourrierDto dto,
                                                               Authentication authentication) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.envoyerCourrier(id, demandeId, dto, authentication.getName()));
    }

    private static ResponseEntity<ByteArrayResource> fichier(FichierModeleStandardCautionDto fichier) {
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(fichier.nomFichier()).build().toString())
                .header("X-Content-Type-Options", "nosniff")
                .body(new ByteArrayResource(fichier.contenu()));
    }
}
