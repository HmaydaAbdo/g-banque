import { ColonneExportable } from '../../global/shared-components/export-liste/export-liste.component';

/** Colonnes exportables (PDF et Excel), dans l'ordre de la liste ; clés alignées sur `DeblocageCreditSpotExportService.COLONNES_EXPORT` côté backend. */
export const DEBLOCAGE_CREDIT_SPOT_COLONNES_EXPORT: ReadonlyArray<ColonneExportable> = [
  { cle: 'banque', libelle: 'Banque' },
  { cle: 'credit', libelle: 'Crédit' },
  { cle: 'libelle', libelle: 'Libellé' },
  { cle: 'montant', libelle: 'Montant' },
  { cle: 'dateEmission', libelle: "Date d'émission" },
  { cle: 'dateEcheance', libelle: "Date d'échéance" },
  { cle: 'statut', libelle: 'Statut' },
  { cle: 'dateOperation', libelle: "Date d'opération" },
  { cle: 'dateValeur', libelle: 'Date de valeur' },
  { cle: 'observation', libelle: 'Observation' },
];
