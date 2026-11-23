export interface CourrierCautionConfigRequest {
  /** Adresses séparées par une virgule ou un point-virgule. */
  copies: string;
}

export interface CourrierCautionConfigResponse {
  copies: string;
  dateModification: string;
}
