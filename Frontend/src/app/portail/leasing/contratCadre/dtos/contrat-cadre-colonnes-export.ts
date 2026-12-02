import { ColonneExportable } from '../../../global/shared-components/export-liste/export-liste.component';

/** Colonnes exportables (PDF et Excel), dans l'ordre de la liste ; clés alignées sur `ContratCadreServiceImpl.COLONNES_EXPORT` côté backend. */
export const CONTRAT_CADRE_COLONNES_EXPORT: ReadonlyArray<ColonneExportable> = [
  { cle: 'organisme', libelle: 'Organisme' },
  { cle: 'plafond', libelle: 'Plafond' },
  { cle: 'dateDebut', libelle: 'Date de début' },
  { cle: 'dateFin', libelle: 'Date de fin' },
  { cle: 'statut', libelle: 'Statut' },
];
