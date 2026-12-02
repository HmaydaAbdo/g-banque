import { ColonneExportable } from '../../global/shared-components/export-liste/export-liste.component';

/** Colonnes exportables (PDF et Excel), dans l'ordre de la liste ; clés alignées sur `MarcheService.COLONNES_EXPORT` côté backend. */
export const MARCHE_COLONNES_EXPORT: ReadonlyArray<ColonneExportable> = [
  { cle: 'numero', libelle: 'N° Marché' },
  { cle: 'nom', libelle: 'Nom' },
  { cle: 'montant', libelle: 'Montant' },
  { cle: 'maitreDouvrage', libelle: "Maître d'ouvrage" },
  { cle: 'banque', libelle: 'Banque' },
  { cle: 'dateDebutDesTravaux', libelle: 'Début des travaux' },
  { cle: 'dateDAchievementDesTravaux', libelle: 'Fin des travaux' },
  { cle: 'decomptesEncaisses', libelle: 'Décomptes encaissés' },
  { cle: 'statut', libelle: 'Statut' },
];
