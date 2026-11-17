package staport.finance.gBanque.Bank.enums;

/**
 * Façon dont une banque facture les agios de préfinancement.
 *
 * <ul>
 *   <li>{@link #TRIMESTRIEL} : intérêts courus jour par jour, regroupés par trimestre (calcul quotidien du module Agios) ;</li>
 *   <li>{@link #PAR_REMBOURSEMENT} : la banque facture les intérêts à l'arrivée de chaque remboursement ; un agios est
 *       créé par remboursement, avec son propre calcul.</li>
 * </ul>
 */
public enum ModeAgiosPrefinancement {
    TRIMESTRIEL,
    PAR_REMBOURSEMENT
}
