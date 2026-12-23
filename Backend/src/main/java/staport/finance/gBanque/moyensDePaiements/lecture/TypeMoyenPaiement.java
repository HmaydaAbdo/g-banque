package staport.finance.gBanque.moyensDePaiements.lecture;

/** Moyens de paiement pouvant être lus par un autre domaine (ex. règlement de l'avance d'un contrat de leasing). */
public enum TypeMoyenPaiement {
    CHEQUE,
    LCN,
    VIREMENT,
    PRELEVEMENT
}
