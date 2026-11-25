package staport.finance.gBanque.validation.services.cumul;

import staport.finance.gBanque.marches.entities.Marche;
import staport.finance.gBanque.transactions.enums.TransactionSource;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * Accès aux cumuls déblocages/remboursements d'une source soumise au contrôle GBAN-40 (Préfinancement, Droit constaté,
 * Factoring). Une implémentation par source, découverte par Spring et enregistrée via {@link #source()} : même famille de
 * registres que {@code TransactionSyncHandler}, pour que {@link DepassementRemboursementService} ne contienne aucun
 * {@code switch} sur la source.
 */
public interface CumulRemboursementSource {

    /** Source gérée par cette implémentation — clé d'enregistrement dans le registre. */
    TransactionSource source();

    /** Cumul des déblocages payés du marché. */
    BigDecimal deblocagesPayes(Marche marche);

    /** Remboursements payés du marché, du plus ancien au plus récent (date de valeur, puis numéro). */
    List<LigneRemboursement> remboursementsPayes(Marche marche);

    /** Parmi ces numéros, les remboursements encore PREVU (clé : numéro de la ligne). */
    Map<Long, RemboursementPrevu> remboursementsPrevus(Collection<Long> ids);
}
