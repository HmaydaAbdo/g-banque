import { ColonneExportable } from '../../../../../global/shared-components/export-liste/export-liste.component';

/** Colonnes exportables (PDF et Excel), dans l'ordre de la liste ; clés alignées sur `RecapitulatifServiceImpl.COLONNES_EXPORT` côté backend. */
export const RECAPITULATIF_COLONNES_EXPORT: ReadonlyArray<ColonneExportable> = [
  { cle: 'sens', libelle: 'Sens' },
  { cle: 'dateEmission', libelle: "Date d'émission" },
  { cle: 'dateEcheance', libelle: "Date d'échéance" },
  { cle: 'libelle', libelle: 'Libellé' },
  { cle: 'observations', libelle: 'Observations' },
  { cle: 'debit', libelle: 'Débit' },
  { cle: 'credit', libelle: 'Crédit' },
  { cle: 'source', libelle: 'Source' },
  { cle: 'idSource', libelle: 'ID source' },
];
