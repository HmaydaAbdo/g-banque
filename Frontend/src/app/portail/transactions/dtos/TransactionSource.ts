export enum TransactionSource {
  CMT = "CMT",
  LEASING = "LEASING",
  CHEQUE = "CHEQUE",
  /** Valeur générique héritée : jamais écrite par l'application, qui utilise les trois
   *  constantes spécialisées ci-dessous. Conservée pour rester alignée sur le backend et
   *  pouvoir relire d'anciennes lignes. */
  LCN = "LCN",
  LCN_DECAISSEMENT = "LCN_DECAISSEMENT",
  LCN_ENCAISSEMENT = "LCN_ENCAISSEMENT",
  LCN_ESCOMPTE = "LCN_ESCOMPTE",
  Virement = "Virement",
  MiseADisposition = "MiseADisposition",
  PREFINANCEMENT = "PREFINANCEMENT",
  DROIT_CONSTATE = "DROIT_CONSTATE",
  DECOMPTES = "DECOMPTES",
  COMMISSION = "COMMISSION",
  AGIOS = "AGIOS",
  FRAIS_BANCAIRE = "FRAIS_BANCAIRE",
  FACTORING = "FACTORING",
  PRELEVEMENT = "PRELEVEMENT",
  CAUTION = "CAUTION",
  IMPOT_TAXE = "IMPOT_TAXE",
  RESTITUTION = "RESTITUTION",
  OPERATION_ERRONE = "OPERATION_ERRONE",
  VIREMENT_INTERNATIONAL="VIREMENT_INTERNATIONAL",
  IMPAYEE="IMPAYEE",
  PROVISION="PROVISION",
  CREDIT_SPOT_DEBLOCAGE = "CREDIT_SPOT_DEBLOCAGE",
  Importation = "Importation",
}


export const TransactionSourceLabels: Record<TransactionSource, string> = {
  [TransactionSource.CMT]: "Crédit Moyen Terme",
  [TransactionSource.LEASING]: "Leasing",
  [TransactionSource.CHEQUE]: "Chèque",
  [TransactionSource.LCN]: "LCN (ancien)",
  [TransactionSource.LCN_DECAISSEMENT]: "LCN Décaissement",
  [TransactionSource.LCN_ENCAISSEMENT]: "LCN Encaissement",
  [TransactionSource.LCN_ESCOMPTE]: "LCN Escompte",
  [TransactionSource.Virement]: "Virement",
  [TransactionSource.MiseADisposition]: "Mise à disposition",
  [TransactionSource.PREFINANCEMENT]: "Préfinancement",
  [TransactionSource.DROIT_CONSTATE]: "Droit constaté",
  [TransactionSource.DECOMPTES]: "Décomptes",
  [TransactionSource.COMMISSION]: "Commission",
  [TransactionSource.AGIOS]: "Agios",
  [TransactionSource.FRAIS_BANCAIRE]: "Frais bancaire",
  [TransactionSource.FACTORING]: "Factoring",
  [TransactionSource.PRELEVEMENT]: "Prélèvement",
  [TransactionSource.CAUTION]: "Caution",
  [TransactionSource.IMPOT_TAXE]: "Impôt / Taxe",
  [TransactionSource.RESTITUTION]: "Restitution",
  [TransactionSource.OPERATION_ERRONE]: "Opération erronée",
  [TransactionSource.VIREMENT_INTERNATIONAL]: "Virement international",
  [TransactionSource.IMPAYEE]: "Impayé",
  [TransactionSource.PROVISION]: "Provision",
  [TransactionSource.CREDIT_SPOT_DEBLOCAGE]: "Crédit spot – Déblocage",
  [TransactionSource.Importation]: "Importation",
};



