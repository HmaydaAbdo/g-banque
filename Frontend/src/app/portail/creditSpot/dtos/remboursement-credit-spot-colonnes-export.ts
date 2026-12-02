import { ColonneExportable } from '../../global/shared-components/export-liste/export-liste.component';

/** Colonnes exportables (PDF et Excel), dans l'ordre de la liste ; clés alignées sur `RemboursementCreditSpotExportService.COLONNES_EXPORT` côté backend. */
export const REMBOURSEMENT_CREDIT_SPOT_COLONNES_EXPORT: ReadonlyArray<ColonneExportable> = [
  { cle: 'banque', libelle: 'Banque' },
  { cle: 'credit', libelle: 'Crédit' },
  { cle: 'libelle', libelle: 'Libellé' },
  { cle: 'montant', libelle: 'Montant' },
  { cle: 'agiosTtc', libelle: 'Agios TTC' },
  { cle: 'dateEmission', libelle: "Date d'émission" },
  { cle: 'statut', libelle: 'Statut' },
  { cle: 'dateOperation', libelle: "Date d'opération" },
  { cle: 'dateValeur', libelle: 'Date de valeur' },
  { cle: 'observation', libelle: 'Observation' },
];
