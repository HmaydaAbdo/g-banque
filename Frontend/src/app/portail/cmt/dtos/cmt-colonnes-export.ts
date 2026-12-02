import { ColonneExportable } from '../../global/shared-components/export-liste/export-liste.component';

/** Colonnes exportables (PDF et Excel), dans l'ordre de la liste ; clés alignées sur `CreditMoyenTermeService.COLONNES_EXPORT` côté backend. */
export const CMT_COLONNES_EXPORT: ReadonlyArray<ColonneExportable> = [
  { cle: 'designation', libelle: 'Désignation' },
  { cle: 'banque', libelle: 'Banque' },
  { cle: 'nominal', libelle: 'Nominal' },
  { cle: 'taux', libelle: 'Taux (%)' },
  { cle: 'duree', libelle: 'Durée (mois)' },
  { cle: 'echeance', libelle: 'Échéance' },
  { cle: 'dateDebut', libelle: 'Date de début' },
  { cle: 'statut', libelle: 'Statut' },
];
