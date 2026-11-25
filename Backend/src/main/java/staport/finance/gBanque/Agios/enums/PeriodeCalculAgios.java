package staport.finance.gBanque.Agios.enums;

/**
 * Périodicité du calcul automatique d'agios.
 *
 * <ul>
 *   <li>{@link #TRIMESTRIEL} — la période est un trimestre (1–4).
 *       S'applique à la Facilité de Caisse, au Préfinancement et aux Droits Constatés.</li>
 *   <li>{@link #MENSUEL} — la période est un mois (1–12).
 *       S'applique au Factoring.</li>
 * </ul>
 *
 * <p>Le numéro de période d'un agios ({@code periodeNumero}) vaut :</p>
 * <ul>
 *   <li>1–4  pour les types {@link #TRIMESTRIEL}</li>
 *   <li>1–12 pour les types {@link #MENSUEL}</li>
 * </ul>
 */
public enum PeriodeCalculAgios {
    TRIMESTRIEL,
    MENSUEL,
    PAR_LCN,
    /** Un agios par remboursement de crédit spot, calculé à sa validation (jamais par le calcul automatique). */
    PAR_REMBOURSEMENT
}
