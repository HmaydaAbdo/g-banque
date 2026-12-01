import { ColonneExportable } from '../../global/shared-components/export-liste/export-liste.component';

/** Colonnes exportables (PDF et Excel), dans l'ordre de la liste ; clés alignées sur `TransactionServiceImpl.COLONNES_HISTORIQUE` côté backend. */
export const HISTORIQUE_COLONNES_EXPORT: ReadonlyArray<ColonneExportable> = [
  { cle: 'id', libelle: 'ID' },
  { cle: 'banque', libelle: 'Banque' },
  { cle: 'dateEmission', libelle: "Date d'émission" },
  { cle: 'dateOperation', libelle: "Date d'opération" },
  { cle: 'dateValeur', libelle: 'Date de valeur' },
  { cle: 'debit', libelle: 'Débit' },
  { cle: 'credit', libelle: 'Crédit' },
  { cle: 'tvaDeductible', libelle: 'TVA déductible' },
  { cle: 'tvaCollectee', libelle: 'TVA collectée' },
  { cle: 'source', libelle: 'Source' },
  { cle: 'statut', libelle: 'Statut' },
  { cle: 'libelle', libelle: 'Libellé' },
  { cle: 'observation', libelle: 'Observation' },
  { cle: 'referent', libelle: 'Référent' },
];
