import { ColonneExportable } from '../../global/shared-components/export-liste/export-liste.component';

/** Colonnes exportables (PDF et Excel), dans l'ordre de la liste ; clés alignées sur `CommissionService.COLONNES_EXPORT` côté backend. */
export const COMMISSION_COLONNES_EXPORT: ReadonlyArray<ColonneExportable> = [
  { cle: 'libelle', libelle: 'Libellé' },
  { cle: 'banque', libelle: 'Banque' },
  { cle: 'nature', libelle: 'Nature' },
  { cle: 'montant', libelle: 'Montant commission' },
  { cle: 'montantCaution', libelle: 'Montant caution' },
  { cle: 'dateEmission', libelle: "Date d'émission" },
  { cle: 'dateOperation', libelle: "Date d'opération" },
  { cle: 'dateValeur', libelle: 'Date de valeur' },
  { cle: 'observation', libelle: 'Observation' },
  { cle: 'statut', libelle: 'Statut' },
];
