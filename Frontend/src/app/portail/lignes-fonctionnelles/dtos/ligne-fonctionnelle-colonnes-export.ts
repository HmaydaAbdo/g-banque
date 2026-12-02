import { ColonneExportable } from '../../global/shared-components/export-liste/export-liste.component';

/** Colonnes exportables (PDF et Excel), dans l'ordre de la liste ; clés alignées sur `LigneFonctionnelleService.COLONNES_EXPORT` côté backend. */
export const LIGNE_FONCTIONNELLE_COLONNES_EXPORT: ReadonlyArray<ColonneExportable> = [
  { cle: 'banque', libelle: 'Banque' },
  { cle: 'nature', libelle: 'Nature' },
  { cle: 'marches', libelle: 'Marché(s)' },
  { cle: 'plafond', libelle: 'Plafond' },
  { cle: 'encours', libelle: 'Encours' },
  { cle: 'disponible', libelle: 'Disponible' },
  { cle: 'taux', libelle: 'Taux (%)' },
  { cle: 'dateDepart', libelle: 'Date de départ' },
  { cle: 'dateFin', libelle: 'Date de fin' },
  { cle: 'statut', libelle: 'Statut' },
];
