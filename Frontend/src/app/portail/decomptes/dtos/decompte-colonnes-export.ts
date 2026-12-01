import { ColonneExportable } from '../../global/shared-components/export-liste/export-liste.component';

/** Colonnes exportables (PDF et Excel), dans l'ordre de la liste ; clés alignées sur `DecompteServiceImpl.COLONNES_EXPORT` côté backend. */
export const DECOMPTE_COLONNES_EXPORT: ReadonlyArray<ColonneExportable> = [
  { cle: 'id', libelle: 'ID' },
  { cle: 'marche', libelle: 'Marché' },
  { cle: 'banque', libelle: "Banque d'encaissement" },
  { cle: 'montant', libelle: 'Montant' },
  { cle: 'observation', libelle: 'Observation' },
  { cle: 'dateEmission', libelle: "Date d'émission" },
  { cle: 'dateOperation', libelle: "Date d'opération" },
  { cle: 'dateValeur', libelle: 'Date de valeur' },
  { cle: 'statut', libelle: 'Statut' },
];
