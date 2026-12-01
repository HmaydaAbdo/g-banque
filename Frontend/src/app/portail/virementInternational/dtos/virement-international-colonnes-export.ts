import { ColonneExportable } from '../../global/shared-components/export-liste/export-liste.component';

/** Colonnes exportables (PDF et Excel), dans l'ordre de la liste ; clés alignées sur `VirementInternationalService.COLONNES_EXPORT` côté backend. */
export const VIREMENT_INTERNATIONAL_COLONNES_EXPORT: ReadonlyArray<ColonneExportable> = [
  { cle: 'dateEmission', libelle: "Date d'émission" },
  { cle: 'dateOperation', libelle: "Date d'opération" },
  { cle: 'dateValeur', libelle: 'Date de valeur' },
  { cle: 'beneficiaire', libelle: 'Bénéficiaire' },
  { cle: 'emetteur', libelle: 'Émetteur' },
  { cle: 'banque', libelle: 'Banque' },
  { cle: 'montant', libelle: 'Montant' },
  { cle: 'type', libelle: 'Type' },
  { cle: 'libelle', libelle: 'Libellé' },
  { cle: 'observation', libelle: 'Observation' },
  { cle: 'statut', libelle: 'Statut' },
];
