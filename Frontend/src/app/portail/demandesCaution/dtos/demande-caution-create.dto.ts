export interface DemandeCautionCreateDto {
  contexte: 'APPEL_OFFRES' | 'MARCHE_ACQUIS';
  referenceContexte: string;
  nomMarche: string;
  montantMarche: number;
  typeCaution: 'DEFINITIVE' | 'PROVISOIRE' | 'AVANCE' | 'RETENUE_GARANTIE';
  montantCaution: number;
  maitreOuvrage: string;
  dateSouhaitee: string;
  marcheId: number | null;
  modeleCaution: 'STANDARD' | 'SPECIFIQUE';
}

export interface DemandeCautionResponseDto extends DemandeCautionCreateDto {
  id: number;
  statut: 'A_SIGNER_DT';
  creePar: string;
  createdAt: string;
  marcheId: number | null;
  modeleCaution: 'STANDARD' | 'SPECIFIQUE';
  exempleNomFichier: string | null;
}
