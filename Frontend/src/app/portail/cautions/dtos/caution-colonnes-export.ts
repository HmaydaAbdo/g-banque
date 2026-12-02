import { ColonneExportable } from '../../global/shared-components/export-liste/export-liste.component';

/** Colonnes exportables (PDF et Excel), dans l'ordre de la liste ; clés alignées sur `CautionServiceImpl.COLONNES_EXPORT` côté backend. */
export const CAUTION_COLONNES_EXPORT: ReadonlyArray<ColonneExportable> = [
  { cle: 'numeroCaution', libelle: 'N° caution' },
  { cle: 'banque', libelle: 'Banque' },
  { cle: 'nature', libelle: 'Nature' },
  { cle: 'marche', libelle: 'N° marché' },
  { cle: 'numeroAppelOffres', libelle: 'N° AO' },
  { cle: 'organisme', libelle: 'Organisme' },
  { cle: 'designation', libelle: 'Désignation' },
  { cle: 'dateDePrise', libelle: 'Date de prise' },
  { cle: 'dateDeMainLevee', libelle: 'Main levée' },
  { cle: 'montant', libelle: 'Montant' },
  { cle: 'taux', libelle: 'Taux (%)' },
  { cle: 'statut', libelle: 'Statut' },
];
