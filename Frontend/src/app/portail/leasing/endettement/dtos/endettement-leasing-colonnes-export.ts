import { ColonneExportable } from '../../../global/shared-components/export-liste/export-liste.component';

/**
 * Colonnes exportables (PDF et Excel) ; clés alignées sur `EndettementLeasingExportService.COLONNES_EXPORT` côté backend.
 * La colonne « Mois », qui porte l'intitulé des lignes, est toujours exportée.
 */
export const ENDETTEMENT_LEASING_COLONNES_EXPORT: ReadonlyArray<ColonneExportable> = [
  { cle: 'prelevement', libelle: 'Prélèvement mensuel leasing' },
  { cle: 'investissement', libelle: 'Investissement leasing' },
  { cle: 'endettement', libelle: 'Endettement leasing' },
];
