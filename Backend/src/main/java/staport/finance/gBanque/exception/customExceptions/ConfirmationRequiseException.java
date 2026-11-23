package staport.finance.gBanque.exception.customExceptions;

/**
 * L'action est possible mais déroge à une règle de cohérence : l'appelant doit la confirmer explicitement
 * (nouvel appel avec l'indicateur de confirmation). Renvoyée en HTTP 409, {@code error = "Confirmation requise"}.
 */
public class ConfirmationRequiseException extends RuntimeException {
    public ConfirmationRequiseException(String message) {
        super(message);
    }
}
