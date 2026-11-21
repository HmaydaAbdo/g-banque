package staport.finance.gBanque.demandesCaution.controllers;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import staport.finance.gBanque.demandesCaution.dtos.request.DemandeCautionCreateDto;
import staport.finance.gBanque.demandesCaution.dtos.request.LigneLotDto;
import staport.finance.gBanque.demandesCaution.dtos.response.ControleLigneDto;
import staport.finance.gBanque.demandesCaution.dtos.response.DemandeCautionResponseDto;
import staport.finance.gBanque.demandesCaution.dtos.response.ResultatAnalyseImportDto;
import staport.finance.gBanque.demandesCaution.lot.IDemandeCautionLotService;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

@Tag(name = "Demandes de caution — import en lot", description = "Création de plusieurs demandes à partir d'un fichier Excel")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/demandes-caution/lot")
public class DemandeCautionLotController {

    /** Module Caution partagé : Finance et Marchés (membre ou directeur), administrateur système. */
    private static final String CAUTION_ACCESS =
            "hasAuthority('SYSTEM_ADMIN') or hasAuthority('DEPT_Finance:MEMBER') or hasAuthority('DEPT_Finance:DIRECTOR')"
                    + " or hasAuthority('DEPT_MARCHES:MEMBER') or hasAuthority('DEPT_MARCHES:DIRECTOR')";

    private static final MediaType EXCEL = MediaType.parseMediaType(
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");

    private final IDemandeCautionLotService service;

    public DemandeCautionLotController(IDemandeCautionLotService service) {
        this.service = service;
    }

    @Operation(summary = "Télécharger le fichier Excel modèle de l'import",
            description = "Contient les noms de colonnes attendus, une ligne d'exemple et un mode d'emploi.")
    @GetMapping("/modele")
    @PreAuthorize(CAUTION_ACCESS)
    public ResponseEntity<byte[]> modele() {
        return ResponseEntity.ok()
                .contentType(EXCEL)
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename("modele-import-demandes-caution.xlsx", StandardCharsets.UTF_8).build().toString())
                .body(service.genererModele());
    }

    @Operation(summary = "Analyser un fichier Excel d'import",
            description = "Lit, nettoie et contrôle les lignes ; signale anomalies et doublons. N'enregistre rien.")
    @PostMapping(value = "/analyse", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize(CAUTION_ACCESS)
    public ResultatAnalyseImportDto analyser(@RequestPart("fichier") MultipartFile fichier) {
        return service.analyser(fichier);
    }

    @Operation(summary = "Contrôler un lot de demandes avant création",
            description = "Valide chaque ligne comme la création le ferait et signale les doublons. N'enregistre rien.")
    @PostMapping("/controle")
    @PreAuthorize(CAUTION_ACCESS)
    public List<ControleLigneDto> controler(@RequestBody List<LigneLotDto> lignes) {
        return service.controler(lignes);
    }

    @Operation(summary = "Créer un lot de demandes de caution",
            description = "Une seule transaction : si une ligne est invalide, aucune demande n'est créée. "
                    + "Les exemples de modèle spécifique sont envoyés dans les parties « exemple_<index de la ligne> ».")
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize(CAUTION_ACCESS)
    public ResponseEntity<List<DemandeCautionResponseDto>> creer(
            @RequestPart("demandes") List<DemandeCautionCreateDto> demandes,
            @RequestParam Map<String, MultipartFile> exemples,
            Authentication authentication) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(service.creerLot(demandes, exemples, authentication.getName()));
    }
}
