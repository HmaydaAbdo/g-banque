import { ColonneExportable } from '../../global/shared-components/export-liste/export-liste.component';

/** Colonnes exportables (PDF et Excel), dans l'ordre de la liste ; clés alignées sur `ProvisionServiceImpl.COLONNES_EXPORT` côté backend. */
export const PROVISION_COLONNES_EXPORT: ReadonlyArray<ColonneExportable> = [
  { cle: 'libelle', libelle: 'Libellé' },
  { cle: 'banque', libelle: 'Banque' },
  { cle: 'motif', libelle: 'Motif' },
  { cle: 'sens', libelle: 'Sens' },
  { cle: 'montant', libelle: 'Montant' },
  { cle: 'dateEmission', libelle: "Date d'émission" },
  { cle: 'dateOperation', libelle: "Date d'opération" },
  { cle: 'dateValeur', libelle: 'Date de valeur' },
  { cle: 'observation', libelle: 'Observation' },
  { cle: 'statut', libelle: 'Statut' },
];
