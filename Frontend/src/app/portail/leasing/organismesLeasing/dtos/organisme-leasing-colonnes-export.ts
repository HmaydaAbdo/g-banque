import { ColonneExportable } from '../../../global/shared-components/export-liste/export-liste.component';

/** Colonnes exportables (PDF et Excel), dans l'ordre de la liste ; clés alignées sur `OrganismeLeasingServiceImpl.COLONNES_EXPORT` côté backend. */
export const ORGANISME_LEASING_COLONNES_EXPORT: ReadonlyArray<ColonneExportable> = [
  { cle: 'nom', libelle: 'Nom' },
  { cle: 'dateCreation', libelle: 'Date de création' },
  { cle: 'contratsCadres', libelle: 'Contrats cadres' },
];
