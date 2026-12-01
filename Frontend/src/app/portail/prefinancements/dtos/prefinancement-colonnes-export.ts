import { ColonneExportable } from '../../global/shared-components/export-liste/export-liste.component';

/** Colonnes exportables (PDF et Excel), dans l'ordre de la liste ; clés alignées sur `PrefinancementServiceImpl.COLONNES_EXPORT` côté backend. */
export const PREFINANCEMENT_COLONNES_EXPORT: ReadonlyArray<ColonneExportable> = [
  { cle: 'id', libelle: 'ID' },
  { cle: 'marche', libelle: 'Marché' },
  { cle: 'banque', libelle: 'Banque' },
  { cle: 'montant', libelle: 'Montant' },
  { cle: 'observation', libelle: 'Observation' },
  { cle: 'dateEmission', libelle: "Date d'émission" },
  { cle: 'dateOperation', libelle: "Date d'opération" },
  { cle: 'dateValeur', libelle: 'Date de valeur' },
  { cle: 'type', libelle: 'Type' },
  { cle: 'statut', libelle: 'Statut' },
];
