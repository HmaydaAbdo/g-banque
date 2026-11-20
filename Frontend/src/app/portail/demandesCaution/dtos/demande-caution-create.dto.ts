export interface DemandeCautionCreateDto {
  referenceContexte: string;
  nomMarche: string;
  montantMarche: number;
  typeCaution: 'DEFINITIVE' | 'PROVISOIRE' | 'AVANCE' | 'RETENUE_GARANTIE';
  montantCaution: number;
  maitreOuvrage: string;
  dateSouhaitee: string;
  villeExecution: string;
  /** Date d'ouverture de l'appel d'offres (limite des candidatures) ; null pour un marché acquis. */
  dateOuverture: string | null;
  marcheId: number | null;
  modeleCaution: 'STANDARD' | 'SPECIFIQUE';
}

export interface DemandeCautionResponseDto extends DemandeCautionCreateDto {
  id: number;
  /** Déduit du type : provisoire = appel d'offres, autre type = marché acquis. */
  contexte: 'APPEL_OFFRES' | 'MARCHE_ACQUIS';
  statut: 'A_SIGNER_DT';
  creePar: string;
  createdAt: string;
  marcheId: number | null;
  modeleCaution: 'STANDARD' | 'SPECIFIQUE';
  exempleNomFichier: string | null;
}
