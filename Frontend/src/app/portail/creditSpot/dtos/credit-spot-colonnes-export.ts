import { ColonneExportable } from '../../global/shared-components/export-liste/export-liste.component';

/** Colonnes exportables (PDF et Excel), dans l'ordre de la liste ; clés alignées sur `CreditSpotExportService.COLONNES_EXPORT` côté backend. */
export const CREDIT_SPOT_COLONNES_EXPORT: ReadonlyArray<ColonneExportable> = [
  { cle: 'banque', libelle: 'Banque' },
  { cle: 'plafond', libelle: 'Plafond' },
  { cle: 'encours', libelle: 'Encours' },
  { cle: 'disponible', libelle: 'Disponible' },
  { cle: 'tauxAnnuel', libelle: 'Taux annuel (%)' },
  { cle: 'dateDebut', libelle: 'Début' },
  { cle: 'dateFin', libelle: 'Fin' },
  { cle: 'statut', libelle: 'Statut' },
];
