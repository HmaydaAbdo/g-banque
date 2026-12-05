import { ColonneExportable } from '../../global/shared-components/export-liste/export-liste.component';

/**
 * Colonnes exportables du Recap Encaissement / Décaissement (PDF et Excel), dans l'ordre de la liste ; clés alignées
 * sur `RecapMoyenPaiementServiceImpl.colonnesExport` côté backend. Le tiers est l'émetteur à l'encaissement et le
 * bénéficiaire au décaissement.
 */
export function recapMoyensPaiementColonnesExport(encaissement: boolean): ReadonlyArray<ColonneExportable> {
  return [
    { cle: 'source', libelle: 'Moyen de paiement' },
    { cle: 'banque', libelle: 'Banque' },
    { cle: 'numero', libelle: 'Numéro' },
    { cle: 'tiers', libelle: encaissement ? 'Émetteur' : 'Bénéficiaire' },
    { cle: 'montant', libelle: 'Montant' },
    { cle: 'dateEmission', libelle: "Date d'émission" },
    { cle: 'dateOperation', libelle: "Date d'opération" },
    { cle: 'dateValeur', libelle: 'Date de valeur' },
    { cle: 'dateEcheance', libelle: "Date d'échéance" },
    { cle: 'statut', libelle: 'Statut' },
    { cle: 'libelle', libelle: 'Libellé' },
  ];
}
