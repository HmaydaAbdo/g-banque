package staport.finance.gBanque.validation.services;

import org.springframework.stereotype.Component;
import staport.finance.gBanque.exception.customExceptions.ConfirmationRequiseException;

import java.math.BigDecimal;
import java.util.Locale;

/**
 * Règle de cohérence commune au préfinancement, au droit constaté et au factoring (GBAN-40) : pour un marché, le
 * cumul des remboursements payés ne doit pas dépasser le cumul des déblocages payés. Un dépassement n'est jamais
 * bloquant : il doit être confirmé, puis il reste signalé par un avertissement sur la ligne de remboursement,
 * le récapitulatif et la ligne du marché (calculé à l'affichage, jamais stocké).
 */
@Component
public class ControleCumulRemboursementService {

    /**
     * @param deblocagesPayes      cumul des déblocages payés du marché, une fois l'action appliquée
     * @param remboursementsPayes  cumul des remboursements payés du marché, une fois l'action appliquée
     * @param confirme             {@code true} si l'utilisateur a déjà confirmé le dépassement
     */
    public void verifier(BigDecimal deblocagesPayes, BigDecimal remboursementsPayes, boolean confirme) {
        BigDecimal surplus = remboursementsPayes.subtract(deblocagesPayes);
        if (surplus.signum() <= 0 || confirme) {
            return;
        }
        throw new ConfirmationRequiseException(String.format(Locale.FRANCE,
                "Le cumul des remboursements (%,.2f DH) dépasse celui des déblocages (%,.2f DH) de ce marché, soit %,.2f DH de trop. "
                        + "Confirmer quand même ?",
                remboursementsPayes, deblocagesPayes, surplus));
    }
}
