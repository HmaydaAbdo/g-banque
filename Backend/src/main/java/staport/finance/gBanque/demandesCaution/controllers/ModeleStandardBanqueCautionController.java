package staport.finance.gBanque.demandesCaution.controllers;

import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ContentDisposition;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import staport.finance.gBanque.demandesCaution.dtos.response.ModeleStandardBanqueCautionDto;
import staport.finance.gBanque.demandesCaution.dtos.response.FichierModeleStandardCautionDto;
import staport.finance.gBanque.demandesCaution.services.IModeleStandardBanqueCautionService;

import java.util.List;

@Tag(name = "Modèles bancaires de caution")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/demandes-caution/modeles-standards")
public class ModeleStandardBanqueCautionController {

    /** Module Caution partagé : Finance et Marchés (membre ou directeur), administrateur système. */
    private static final String CAUTION_ACCESS =
            "hasAuthority('SYSTEM_ADMIN') or hasAuthority('DEPT_Finance:MEMBER') or hasAuthority('DEPT_Finance:DIRECTOR')"
                    + " or hasAuthority('DEPT_MARCHES:MEMBER') or hasAuthority('DEPT_MARCHES:DIRECTOR')";
    private static final String SYSTEM_ADMIN = "hasAuthority('SYSTEM_ADMIN')";

    private final IModeleStandardBanqueCautionService service;

    public ModeleStandardBanqueCautionController(IModeleStandardBanqueCautionService service) {
        this.service = service;
    }

    @GetMapping
    @PreAuthorize(CAUTION_ACCESS)
    public List<ModeleStandardBanqueCautionDto> lister() {
        return service.lister();
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize(CAUTION_ACCESS)
    public ResponseEntity<ModeleStandardBanqueCautionDto> enregistrer(
            @RequestParam Long banqueId, @RequestParam MultipartFile fichier, Authentication authentication) {
        return ResponseEntity.status(201).body(service.enregistrer(banqueId, fichier, authentication.getName()));
    }

    @GetMapping("/{id}")
    @PreAuthorize(CAUTION_ACCESS)
    public ModeleStandardBanqueCautionDto consulter(@PathVariable Long id) {
        return service.consulter(id);
    }

    /** Change la banque du modèle et/ou remplace son fichier (fichier facultatif). */
    @PutMapping(value = "/{id}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize(CAUTION_ACCESS)
    public ModeleStandardBanqueCautionDto modifier(
            @PathVariable Long id, @RequestParam Long banqueId,
            @RequestParam(required = false) MultipartFile fichier) {
        return service.modifier(id, banqueId, fichier);
    }

    @DeleteMapping("/{id}")
    @PreAuthorize(SYSTEM_ADMIN)
    public ResponseEntity<Void> supprimer(@PathVariable Long id) {
        service.supprimer(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{id}/fichier")
    @PreAuthorize(CAUTION_ACCESS)
    public ResponseEntity<ByteArrayResource> telecharger(@PathVariable Long id) {
        FichierModeleStandardCautionDto fichier = service.telecharger(id);
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(fichier.nomFichier()).build().toString())
                .header("X-Content-Type-Options", "nosniff")
                .body(new ByteArrayResource(fichier.contenu()));
    }
}
