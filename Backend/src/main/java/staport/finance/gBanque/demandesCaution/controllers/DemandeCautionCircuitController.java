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
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import staport.finance.gBanque.demandesCaution.dtos.request.AffectationsBanquesDto;
import staport.finance.gBanque.demandesCaution.dtos.request.EnvoiCourrierDto;
import staport.finance.gBanque.demandesCaution.dtos.request.RefusDemandesDto;
import staport.finance.gBanque.demandesCaution.dtos.request.SelectionDemandesDto;
import staport.finance.gBanque.demandesCaution.dtos.response.ApercuCourrierDto;
import staport.finance.gBanque.demandesCaution.dtos.response.DemandeCautionResponseDto;
import staport.finance.gBanque.demandesCaution.dtos.response.DisponibiliteLigneDto;
import staport.finance.gBanque.demandesCaution.dtos.response.EnvoiEmailBanqueDto;
import staport.finance.gBanque.demandesCaution.dtos.response.FichierModeleStandardCautionDto;
import staport.finance.gBanque.demandesCaution.services.DemandeCautionCircuitService;
import staport.finance.gBanque.demandesCaution.services.DemandeSigneeService;
import staport.finance.gBanque.demandesCaution.services.IDemandeCautionService;

import java.util.List;

/**
 * Circuit sans papier des demandes de caution (GBAN-76, GBAN-77) : document interne imprimable à tout état, validation
 * ou refus par la Direction technique (directeur Marchés) puis par la Direction financière (directeur Finance), courrier
 * à la banque une fois la DAF passée.
 */
@Tag(name = "Circuit des demandes de caution", description = "Document interne, validations DT et DAF, refus, courrier à la banque")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/demandes-caution")
public class DemandeCautionCircuitController {

    private static final String CAUTION_ACCESS =
            "hasAuthority('SYSTEM_ADMIN') or hasAuthority('DEPT_Finance:MEMBER') or hasAuthority('DEPT_Finance:DIRECTOR')"
                    + " or hasAuthority('DEPT_MARCHES:MEMBER') or hasAuthority('DEPT_MARCHES:DIRECTOR')";
    /** Direction technique : directeur du département Marchés. */
    private static final String DT = "hasAuthority('SYSTEM_ADMIN') or hasAuthority('DEPT_MARCHES:DIRECTOR')";
    /** Direction financière : directeur du département Finance. */
    private static final String DAF = "hasAuthority('SYSTEM_ADMIN') or hasAuthority('DEPT_Finance:DIRECTOR')";
    /** Courrier à la banque : service Finance. */
    private static final String FINANCE_OR_ADMIN =
            "hasAuthority('SYSTEM_ADMIN') or hasAuthority('DEPT_Finance:MEMBER') or hasAuthority('DEPT_Finance:DIRECTOR')";

    private final IDemandeCautionService demandes;
    private final DemandeCautionCircuitService circuit;
    private final DemandeSigneeService demandeSignee;

    public DemandeCautionCircuitController(IDemandeCautionService demandes, DemandeCautionCircuitService circuit,
                                           DemandeSigneeService demandeSignee) {
        this.demandes = demandes;
        this.circuit = circuit;
        this.demandeSignee = demandeSignee;
    }

    @Operation(summary = "Télécharger le document interne (PDF) d'une ou plusieurs demandes",
            description = "À tout état du circuit. Une demande : formulaire détaillé ; plusieurs : un tableau. Les validations "
                    + "électroniques déjà acquises y figurent. Rien n'est enregistré. Document interne, jamais envoyé à la banque.")
    @PostMapping("/document")
    @PreAuthorize(CAUTION_ACCESS)
    public ResponseEntity<ByteArrayResource> document(@Valid @RequestBody SelectionDemandesDto dto) {
        FichierModeleStandardCautionDto document = demandes.document(dto.demandeIds());
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(document.nomFichier()).build().toString())
                .header("X-Content-Type-Options", "nosniff")
                .body(new ByteArrayResource(document.contenu()));
    }

    @Operation(summary = "Valider des demandes (Direction technique)",
            description = "Demandes « À valider DT » uniquement, tout ou rien. Elles passent à « À valider DAF ».")
    @PostMapping("/validation-dt")
    @PreAuthorize(DT)
    public List<DemandeCautionResponseDto> validerParDt(@Valid @RequestBody SelectionDemandesDto dto, Authentication authentication) {
        return circuit.validerParDt(dto.demandeIds(), authentication.getName());
    }

    @Operation(summary = "Refuser des demandes (Direction technique)",
            description = "Demandes « À valider DT » uniquement, motif obligatoire. Elles passent à « Refusée », état définitif.")
    @PostMapping("/refus-dt")
    @PreAuthorize(DT)
    public List<DemandeCautionResponseDto> refuserParDt(@Valid @RequestBody RefusDemandesDto dto, Authentication authentication) {
        return circuit.refuserParDt(dto.demandeIds(), dto.motif(), authentication.getName());
    }

    @Operation(summary = "Situation des lignes de caution pour les banques proposées par la DAF",
            description = "Plafond, encours, disponible avant et après chaque demande ; un dépassement est signalé sans bloquer. N'enregistre rien.")
    @PostMapping("/disponibilites")
    @PreAuthorize(DAF)
    public List<DisponibiliteLigneDto> disponibilites(@Valid @RequestBody AffectationsBanquesDto dto) {
        return circuit.disponibilites(dto.affectations());
    }

    @Operation(summary = "Valider des demandes avec leur banque (Direction financière)",
            description = "Demandes « À valider DAF » uniquement, une banque obligatoire pour chacune, tout ou rien. Dépôt physique : "
                    + "« À récupérer par secrétariat » ; dépôt électronique : « À déposer sur le portail ».")
    @PostMapping("/validation-daf")
    @PreAuthorize(DAF)
    public List<DemandeCautionResponseDto> validerParDaf(@Valid @RequestBody AffectationsBanquesDto dto, Authentication authentication) {
        return circuit.validerParDaf(dto.affectations(), authentication.getName());
    }

    @Operation(summary = "Refuser des demandes (Direction financière)",
            description = "Demandes « À valider DAF » uniquement, motif obligatoire. Elles passent à « Refusée », état définitif.")
    @PostMapping("/refus-daf")
    @PreAuthorize(DAF)
    public List<DemandeCautionResponseDto> refuserParDaf(@Valid @RequestBody RefusDemandesDto dto, Authentication authentication) {
        return circuit.refuserParDaf(dto.demandeIds(), dto.motif(), authentication.getName());
    }

    @Operation(summary = "Aperçu du courrier à la banque d'une demande validée par la DAF")
    @GetMapping("/{id}/courrier")
    @PreAuthorize(FINANCE_OR_ADMIN)
    public ApercuCourrierDto apercuCourrier(@PathVariable Long id) {
        return circuit.apercuCourrier(id);
    }

    @Operation(summary = "Envoyer le courrier d'une demande à sa banque",
            description = "Service Finance. Pièce jointe : le modèle (standard de la banque ou spécifique) ; le document interne n'est pas joint.")
    @PostMapping("/{id}/courrier")
    @PreAuthorize(FINANCE_OR_ADMIN)
    public ResponseEntity<EnvoiEmailBanqueDto> envoyerCourrier(@PathVariable Long id, @Valid @RequestBody EnvoiCourrierDto dto,
                                                               Authentication authentication) {
        return ResponseEntity.status(HttpStatus.CREATED).body(circuit.envoyerCourrier(id, dto, authentication.getName()));
    }

    // ── Demande remplie à la main puis scannée (GBAN-96) ─────────────────────

    @Operation(summary = "Télécharger le formulaire vierge de la banque, à imprimer et remplir à la main",
            description = "Banque qui exige une demande remplie à la main, demande à modèle standard validée par la DAF. "
                    + "Le fichier du modèle standard est renvoyé tel qu'enregistré, sans aucun préremplissage. Marchés ou Finance.")
    @GetMapping("/{id}/formulaire-banque")
    @PreAuthorize(CAUTION_ACCESS)
    public ResponseEntity<ByteArrayResource> formulaireBanque(@PathVariable Long id) {
        return fichier(demandeSignee.formulaireVierge(id));
    }

    @Operation(summary = "Télécharger la demande signée jointe à une demande")
    @GetMapping("/{id}/demande-signee")
    @PreAuthorize(CAUTION_ACCESS)
    public ResponseEntity<ByteArrayResource> demandeSignee(@PathVariable Long id) {
        return fichier(demandeSignee.telecharger(id));
    }

    @Operation(summary = "Joindre (ou remplacer) la demande signée scannée",
            description = "Un fichier PDF ou Word de 10 Mo au plus. Marchés ou Finance, jusqu'à l'envoi du courrier à la banque ; "
                    + "l'auteur, son département et la date sont enregistrés.")
    @PostMapping(value = "/{id}/demande-signee", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize(CAUTION_ACCESS)
    public DemandeCautionResponseDto joindreDemandeSignee(@PathVariable Long id, @RequestPart("fichier") MultipartFile fichier,
                                                          Authentication authentication) {
        return demandeSignee.joindre(id, fichier, authentication);
    }

    @Operation(summary = "Retirer la demande signée jointe", description = "Marchés ou Finance, jusqu'à l'envoi du courrier à la banque.")
    @DeleteMapping("/{id}/demande-signee")
    @PreAuthorize(CAUTION_ACCESS)
    public DemandeCautionResponseDto retirerDemandeSignee(@PathVariable Long id, Authentication authentication) {
        return demandeSignee.retirer(id, authentication.getName());
    }

    private static ResponseEntity<ByteArrayResource> fichier(FichierModeleStandardCautionDto fichier) {
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(fichier.nomFichier()).build().toString())
                .header("X-Content-Type-Options", "nosniff")
                .body(new ByteArrayResource(fichier.contenu()));
    }
}
