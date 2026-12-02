import { ColonneExportable } from '../../global/shared-components/export-liste/export-liste.component';

/** Colonnes exportables (PDF et Excel), dans l'ordre de la liste ; clés alignées sur `OperationErroneServiceImpl.COLONNES_EXPORT` côté backend. */
export const OPERATION_ERRONE_COLONNES_EXPORT: ReadonlyArray<ColonneExportable> = [
  { cle: 'libelle', libelle: 'Libellé' },
  { cle: 'banque', libelle: 'Banque' },
  { cle: 'motif', libelle: 'Motif' },
  { cle: 'montant', libelle: 'Montant' },
  { cle: 'dateEmission', libelle: "Date d'émission" },
  { cle: 'dateOperation', libelle: "Date d'opération" },
  { cle: 'dateValeur', libelle: 'Date de valeur' },
  { cle: 'observation', libelle: 'Observation' },
  { cle: 'statut', libelle: 'Statut' },
];
