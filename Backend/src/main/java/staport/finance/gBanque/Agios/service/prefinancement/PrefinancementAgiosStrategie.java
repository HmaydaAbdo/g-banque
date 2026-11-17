package staport.finance.gBanque.Agios.service.prefinancement;

import staport.finance.gBanque.Bank.enums.ModeAgiosPrefinancement;
import staport.finance.gBanque.prefinancement.entities.Prefinancement;

/**
 * Façon dont les agios de préfinancement d'une banque sont produits (Strategy choisie par le
 * {@link ModeAgiosPrefinancement} de la banque, via {@link PrefinancementAgiosStrategies}).
 *
 * <p>Les trois méthodes d'événement sont appelées par le module Préfinancement quand un remboursement est validé,
 * modifié (via sa transaction) ou annulé. Elles retournent l'identifiant de l'agios touché (pour l'audit), ou
 * {@code null} quand le mode ne produit rien pour cet événement.</p>
 */
public interface PrefinancementAgiosStrategie {

    ModeAgiosPrefinancement mode();

    /** {@code true} si le calcul quotidien trimestriel du module Agios doit traiter les banques de ce mode. */
    boolean calculTrimestriel();

    Long remboursementValide(Prefinancement remboursement);

    Long remboursementModifie(Prefinancement remboursement);

    Long remboursementAnnule(Prefinancement remboursement);
}
