package staport.finance.gBanque.creditspot.exceptions;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import staport.finance.gBanque.creditspot.controller.CreditSpotController;
import staport.finance.gBanque.creditspot.controller.DeblocageCreditSpotController;
import staport.finance.gBanque.creditspot.controller.RemboursementCreditSpotController;
import staport.finance.gBanque.exception.customExceptions.ResourceNotFoundException;
import staport.finance.gBanque.exception.ErrorResponse;

import java.time.Instant;
import java.util.stream.Collectors;

/** 404 pour un crédit ou une banque introuvable, 400 pour une validation de champ ; le reste est géré globalement. */
@RestControllerAdvice(assignableTypes = {CreditSpotController.class, DeblocageCreditSpotController.class,
        RemboursementCreditSpotController.class})
public class CreditSpotExceptionHandler {

    @ExceptionHandler(ResourceNotFoundException.class)
    public ResponseEntity<ErrorResponse> handleNotFound(ResourceNotFoundException ex) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ErrorResponse.of(404, "Introuvable", ex.getMessage(), ex));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> handleValidation(MethodArgumentNotValidException ex) {
        String erreurs = ex.getBindingResult().getFieldErrors().stream()
                .map(e -> e.getDefaultMessage()).collect(Collectors.joining("; "));
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(new ErrorResponse(400, "Opération refusée", "Validation échouée : " + erreurs, null, Instant.now()));
    }
}
