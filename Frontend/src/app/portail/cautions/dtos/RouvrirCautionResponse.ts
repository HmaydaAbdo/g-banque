import { CautionResponseDto } from './CautionResponseDto';

export interface RouvrirCautionResponse {
  caution:       CautionResponseDto;
  /** Renseigné quand la commission de clôture était déjà réglée : elle est conservée. */
  avertissement: string | null;
}
