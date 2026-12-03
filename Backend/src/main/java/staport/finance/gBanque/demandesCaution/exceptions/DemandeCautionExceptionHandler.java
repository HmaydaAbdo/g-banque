package staport.finance.gBanque.demandesCaution.exceptions;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import staport.finance.gBanque.demandesCaution.controllers.DemandeCautionController;
import staport.finance.gBanque.demandesCaution.controllers.DemandeCautionCircuitController;
import staport.finance.gBanque.exception.ErrorResponse;

import java.util.stream.Collectors;

@RestControllerAdvice(assignableTypes = {DemandeCautionController.class, DemandeCautionCircuitController.class})
public class DemandeCautionExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(DemandeCautionExceptionHandler.class);

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> handleValidation(MethodArgumentNotValidException ex) {
        String details = ex.getBindingResult().getFieldErrors().stream()
                .map(FieldError::getDefaultMessage)
                .collect(Collectors.joining("; "));
        log.warn("Données invalides pour une demande de caution: {}", details);
        return ResponseEntity.badRequest().body(ErrorResponse.of(400, "Opération refusée", details));
    }
}
