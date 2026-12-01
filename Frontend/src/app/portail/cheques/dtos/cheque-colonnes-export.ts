import { ColonneExportable } from '../../global/shared-components/export-liste/export-liste.component';

/** Colonnes exportables (PDF et Excel), dans l'ordre de la liste ; clés alignées sur `ChequeService.COLONNES_EXPORT` côté backend. */
export const CHEQUE_COLONNES_EXPORT: ReadonlyArray<ColonneExportable> = [
  { cle: 'numero', libelle: 'N° Chèque' },
  { cle: 'dateEmission', libelle: "Date d'émission" },
  { cle: 'dateEcheance', libelle: "Date d'échéance" },
  { cle: 'dateOperation', libelle: "Date d'opération" },
  { cle: 'dateValeur', libelle: 'Date de valeur' },
  { cle: 'montant', libelle: 'Montant' },
  { cle: 'emetteur', libelle: 'Émetteur' },
  { cle: 'beneficiaire', libelle: 'Bénéficiaire' },
  { cle: 'banque', libelle: 'Banque' },
  { cle: 'libelle', libelle: 'Libellé' },
  { cle: 'observation', libelle: 'Observation' },
  { cle: 'statut', libelle: 'Statut' },
];
