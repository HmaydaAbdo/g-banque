package staport.finance.gBanque.exception;

import com.fasterxml.jackson.core.JsonParseException;
import com.fasterxml.jackson.databind.JsonMappingException;
import com.fasterxml.jackson.databind.exc.InvalidFormatException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authorization.AuthorizationDeniedException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.servlet.resource.NoResourceFoundException;
import staport.finance.gBanque.exception.customExceptions.ConfirmationRequiseException;
import staport.finance.gBanque.exception.customExceptions.DuplicateEntryException;
import staport.finance.gBanque.exception.customExceptions.FileStorageException;
import staport.finance.gBanque.exception.customExceptions.ResourceNotFoundException;
import staport.finance.gBanque.exception.customExceptions.ValidationException;

import java.util.Arrays;
import java.util.stream.Collectors;

/**
 * Gestionnaire d'exceptions global — retourne toujours un {@link ErrorResponse} unifié.
 *
 * <p>Tous les handlers produisent le même shape JSON :
 * <pre>
 * {
 *   "status"    : 400,
 *   "error"     : "Opération refusée",
 *   "message"   : "...",
 *   "traces"    : null,        ← null en production
 *   "timestamp" : "2025-09-17T10:30:00Z"
 * }
 * </pre>
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    // ── 400 — Règle métier / argument invalide ────────────────────────────────

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ErrorResponse> handleIllegalArgument(IllegalArgumentException ex) {
        log.warn("Règle métier violée : {}", ex.getMessage());
        return build(HttpStatus.BAD_REQUEST, "Opération refusée",
                ex.getMessage() != null ? ex.getMessage() : "Argument invalide.");
    }

    /** Action à confirmer : le client affiche le message et renvoie la requête avec l'indicateur de confirmation. */
    @ExceptionHandler(ConfirmationRequiseException.class)
    public ResponseEntity<ErrorResponse> handleConfirmationRequise(ConfirmationRequiseException ex) {
        log.info("Confirmation requise : {}", ex.getMessage());
        return build(HttpStatus.CONFLICT, "Confirmation requise", ex.getMessage());
    }

    @ExceptionHandler(ValidationException.class)
    public ResponseEntity<ErrorResponse> handleValidation(ValidationException ex) {
        log.warn("Erreur de validation : {}", ex.getMessage());
        return build(HttpStatus.BAD_REQUEST, "Opération refusée", ex.getMessage());
    }

    /**
     * Erreurs de validation des DTOs annotés {@code @Valid} / {@code @Validated}.
     * Les messages de chaque champ invalide sont concaténés en un seul message lisible.
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> handleMethodArgumentNotValid(MethodArgumentNotValidException ex) {
        String message = ex.getBindingResult().getFieldErrors().stream()
                .map(FieldError::getDefaultMessage)
                .collect(Collectors.joining(" | "));
        log.warn("Validation DTO échouée : {}", message);
        return build(HttpStatus.BAD_REQUEST, "Opération refusée",
                message.isBlank() ? "Validation failed." : message);
    }

    /**
     * Corps de requête (ou partie JSON d'un multipart) illisible : JSON mal formé, valeur d'énumération inconnue,
     * date ou nombre mal écrit (GBAN-79). Le message nomme le champ et la valeur en cause, sans détail technique.
     */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ErrorResponse> handleMessageIllisible(HttpMessageNotReadableException ex) {
        String message = messageIllisible(ex);
        log.warn("Requête illisible : {}", message);
        return build(HttpStatus.BAD_REQUEST, "Opération refusée", message);
    }

    /** Une erreur de syntaxe prime sur le champ en cours de lecture : un JSON tronqué n'est pas une erreur de champ. */
    private static String messageIllisible(Throwable ex) {
        JsonMappingException cause = null;
        for (Throwable c = ex; c != null; c = c.getCause()) {
            if (c instanceof JsonParseException) {
                return "Le contenu envoyé n'est pas un JSON valide.";
            }
            if (cause == null && c instanceof JsonMappingException mapping) {
                cause = mapping;
            }
        }
        if (cause instanceof InvalidFormatException format && !format.getPath().isEmpty()) {
            String debut = "La valeur « " + format.getValue() + " » n'est pas valide pour le champ « " + chemin(format) + " »";
            Class<?> type = format.getTargetType();
            if (type != null && type.isEnum()) {
                return debut + ". Valeurs admises : " + Arrays.stream(type.getEnumConstants()).map(Object::toString)
                        .collect(Collectors.joining(", ")) + ".";
            }
            return debut + ".";
        }
        if (cause != null && !cause.getPath().isEmpty()) {
            return "Le champ « " + chemin(cause) + " » n'a pas le format attendu.";
        }
        return "Le contenu envoyé n'est pas un JSON valide.";
    }

    /** Chemin lisible du champ en cause, par exemple {@code modeDepot} ou {@code demandeIds[1]}. */
    private static String chemin(JsonMappingException ex) {
        StringBuilder chemin = new StringBuilder();
        for (JsonMappingException.Reference reference : ex.getPath()) {
            if (reference.getFieldName() != null) {
                chemin.append(chemin.isEmpty() ? "" : ".").append(reference.getFieldName());
            } else {
                chemin.append('[').append(reference.getIndex()).append(']');
            }
        }
        return chemin.toString();
    }

    // ── 403 — Autorisation ────────────────────────────────────────────────────

    @ExceptionHandler(AuthorizationDeniedException.class)
    public ResponseEntity<ErrorResponse> handleAuthorizationDenied(AuthorizationDeniedException ex) {
        log.warn("Accès refusé : {}", ex.getMessage());
        return build(HttpStatus.FORBIDDEN, "Accès refusé",
                "Vous n'avez pas les droits nécessaires pour effectuer cette action.");
    }

    // ── 404 — Ressource introuvable ───────────────────────────────────────────

    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<ErrorResponse> handleResourceNotFound(ResourceNotFoundException ex) {
        log.warn("Ressource introuvable : {}", ex.getMessage());
        return build(HttpStatus.NOT_FOUND, "Introuvable", ex.getMessage());
    }

    /** URL qui ne correspond à aucun endpoint (sans cela, le filet de sécurité la renverrait en 500). */
    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ErrorResponse> handleNoResourceFound(NoResourceFoundException ex) {
        log.warn("URL inexistante : {}", ex.getResourcePath());
        return build(HttpStatus.NOT_FOUND, "Introuvable", "Ressource introuvable.");
    }

    // ── 409 — Doublon ─────────────────────────────────────────────────────────

    @ExceptionHandler(DuplicateEntryException.class)
    public ResponseEntity<ErrorResponse> handleDuplicateEntry(DuplicateEntryException ex) {
        log.warn("Entrée dupliquée : {}", ex.getMessage());
        return build(HttpStatus.CONFLICT, "Conflit", ex.getMessage());
    }

    // ── 413 — Fichier envoyé trop volumineux ──────────────────────────────────

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<ErrorResponse> handleTailleFichier(MaxUploadSizeExceededException ex) {
        log.warn("Fichier trop volumineux : {}", ex.getMessage());
        return build(HttpStatus.PAYLOAD_TOO_LARGE, "Fichier trop volumineux",
                "Le fichier envoyé est trop volumineux (taille maximale : 30 Mo).");
    }

    // ── 500 — Erreurs techniques ──────────────────────────────────────────────

    @ExceptionHandler(FileStorageException.class)
    public ResponseEntity<ErrorResponse> handleFileStorage(FileStorageException ex) {
        log.error("Erreur stockage fichier : {}", ex.getMessage(), ex);
        return buildWithTraces(HttpStatus.INTERNAL_SERVER_ERROR, "File Processing Error",
                ex.getMessage(), ex);
    }

    /**
     * Double validation simultanée d'une même opération : l'index unique (source, référent) des transactions refuse la
     * seconde (GBAN-42) — message clair, rien n'est enregistré. Toute autre violation d'intégrité reste une erreur inattendue.
     */
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ErrorResponse> handleDataIntegrity(DataIntegrityViolationException ex) {
        if (ex.getMostSpecificCause().getMessage() != null
                && ex.getMostSpecificCause().getMessage().contains("ux_transaction_source_referent")) {
            log.warn("Opération déjà rattachée à une transaction : {}", ex.getMostSpecificCause().getMessage());
            return build(HttpStatus.CONFLICT, "Conflit",
                    "Cette opération vient d'être validée : une transaction de rapprochement lui est déjà rattachée.");
        }
        return handleGeneral(ex);
    }

    /**
     * Filet de sécurité — toute exception non gérée explicitement.
     * Le message interne n'est pas exposé au client pour éviter les fuites d'informations.
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleGeneral(Exception ex) {
        log.error("Exception non gérée : {}", ex.getMessage(), ex);
        return buildWithTraces(HttpStatus.INTERNAL_SERVER_ERROR, "Erreur serveur",
                "Une erreur inattendue s'est produite. Veuillez réessayer plus tard.", ex);
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private ResponseEntity<ErrorResponse> build(HttpStatus status, String error, String message) {
        return ResponseEntity.status(status)
                .body(ErrorResponse.of(status.value(), error, message));
    }

    private ResponseEntity<ErrorResponse> buildWithTraces(HttpStatus status, String error,
                                                           String message, Exception ex) {
        return ResponseEntity.status(status)
                .body(ErrorResponse.of(status.value(), error, message, ex));
    }
}
