import { ColonneExportable } from '../../global/shared-components/export-liste/export-liste.component';

/** Colonnes exportables (PDF et Excel), dans l'ordre de la liste ; clés alignées sur `AgiosService.COLONNES_EXPORT` côté backend. */
export const AGIOS_COLONNES_EXPORT: ReadonlyArray<ColonneExportable> = [
  { cle: 'libelle', libelle: 'Libellé' },
  { cle: 'banque', libelle: 'Banque' },
  { cle: 'type', libelle: 'Type' },
  { cle: 'marche', libelle: 'Marché' },
  { cle: 'periode', libelle: 'Période' },
  { cle: 'montantFacture', libelle: 'Facturé' },
  { cle: 'montantCalcule', libelle: 'Calculé TTC' },
  { cle: 'ecart', libelle: 'Écart' },
  { cle: 'natureEcart', libelle: "Nature de l'écart" },
  { cle: 'statut', libelle: 'Statut' },
];
