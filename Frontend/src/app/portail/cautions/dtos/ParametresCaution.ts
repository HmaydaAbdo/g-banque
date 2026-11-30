/** Paramètres du domaine Caution (page « Les Cautions › Paramètres »). */
export interface ParametresCautionResponse {
  /** Délai, en jours ouvrés, entre la date souhaitée de réception et la date d'ouverture. */
  delaiJoursOuvres: number;
  /** Taux de TVA appliqué aux commissions sur cautions, en pourcentage (10 = 10 %). */
  tauxTvaCommission: number;
  dateModification: string;
}

export interface DelaiOuvertureRequest {
  delaiJoursOuvres: number;
}

export interface CourrierCautionConfigRequest {
  /** Adresses séparées par une virgule ou un point-virgule. */
  copies: string;
}

export interface CourrierCautionConfigResponse {
  copies: string;
  dateModification: string;
}

export interface TauxTvaCommissionRequest {
  /** Pourcentage, de 0 à 100, deux décimales au plus. */
  tauxTvaCommission: number;
}
