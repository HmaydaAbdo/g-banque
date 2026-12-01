import { ColonneExportable } from '../../global/shared-components/export-liste/export-liste.component';

/** Colonnes exportables (PDF et Excel), dans l'ordre de la liste ; clés alignées sur `MiseADispositionService.COLONNES_EXPORT` côté backend. */
export const MAD_COLONNES_EXPORT: ReadonlyArray<ColonneExportable> = [
  { cle: 'numero', libelle: 'N° MAD' },
  { cle: 'dateEmission', libelle: "Date d'émission" },
  { cle: 'dateOperation', libelle: "Date d'opération" },
  { cle: 'dateValeur', libelle: 'Date de valeur' },
  { cle: 'beneficiaire', libelle: 'Bénéficiaire' },
  { cle: 'cinBeneficiaire', libelle: 'CIN bénéficiaire' },
  { cle: 'montant', libelle: 'Montant' },
  { cle: 'banque', libelle: 'Banque' },
  { cle: 'libelle', libelle: 'Libellé' },
  { cle: 'observation', libelle: 'Observation' },
  { cle: 'statut', libelle: 'Statut' },
];
