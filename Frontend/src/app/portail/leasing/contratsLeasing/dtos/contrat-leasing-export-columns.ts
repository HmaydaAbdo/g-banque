import { ColonneExportable } from '../../../global/shared-components/export-liste/export-liste.component';

/**
 * Colonnes exportables (PDF et Excel) des listes de contrats leasing — clés et ordre alignés sur le catalogue
 * `colonnesExport` de `ContratLeasingServiceImpl` côté backend.
 */
export const CONTRAT_LEASING_EXPORT_COLUMNS: ReadonlyArray<ColonneExportable> = [
  { cle: 'numeroContrat', libelle: 'N° Contrat' },
  { cle: 'banque', libelle: 'Banque' },
  { cle: 'organisme', libelle: 'Organisme Leasing' },
  { cle: 'immobilisation', libelle: 'Immobilisation' },
  { cle: 'type', libelle: 'Type' },
  { cle: 'montantAchatTTC', libelle: "Montant d'achat TTC" },
  { cle: 'plafond', libelle: 'Plafond organisme' },
  { cle: 'echeances', libelle: 'Échéances' },
  { cle: 'dateDebut', libelle: 'Date début' },
  { cle: 'dateFin', libelle: 'Date fin' },
  { cle: 'duree', libelle: 'Durée' },
  { cle: 'statut', libelle: 'Statut' },
  { cle: 'endettement', libelle: 'Endettement' },
  { cle: 'resteAPayer', libelle: 'Reste à payer' },
  { cle: 'dejaPaye', libelle: 'Déjà payé' },
];
