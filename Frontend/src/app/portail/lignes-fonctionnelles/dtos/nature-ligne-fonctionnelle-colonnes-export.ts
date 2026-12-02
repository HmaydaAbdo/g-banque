import { ColonneExportable } from '../../global/shared-components/export-liste/export-liste.component';

/** Colonnes exportables (PDF et Excel), dans l'ordre de la liste ; clés alignées sur `NatureLigneFonctionnelleService.COLONNES_EXPORT` côté backend. */
export const NATURE_LIGNE_FONCTIONNELLE_COLONNES_EXPORT: ReadonlyArray<ColonneExportable> = [
  { cle: 'code', libelle: 'Code' },
  { cle: 'libelle', libelle: 'Libellé' },
  { cle: 'description', libelle: 'Description' },
  { cle: 'portee', libelle: 'Portée' },
];
