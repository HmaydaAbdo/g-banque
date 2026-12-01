import { ColonneExportable } from '../../global/shared-components/export-liste/export-liste.component';

/**
 * Colonnes exportables des virements (PDF et Excel), dans l'ordre de la liste ; clés alignées sur
 * `VirementService.colonnesExport` côté backend. À l'encaissement, la date d'émission est la date de réception
 * et la banque bénéficiaire est la banque d'encaissement.
 */
export function virementColonnesExport(encaissement: boolean): ReadonlyArray<ColonneExportable> {
  return [
    { cle: 'numero', libelle: 'N° Virement' },
    { cle: 'dateEmission', libelle: encaissement ? 'Date de réception' : "Date d'émission" },
    { cle: 'dateOperation', libelle: "Date d'opération" },
    { cle: 'dateValeur', libelle: 'Date de valeur' },
    { cle: 'emetteur', libelle: 'Émetteur' },
    { cle: 'beneficiaire', libelle: 'Bénéficiaire' },
    { cle: 'banqueEmettrice', libelle: 'Banque émettrice' },
    { cle: 'banqueBeneficiaire', libelle: encaissement ? "Banque d'encaissement" : 'Banque bénéficiaire' },
    { cle: 'ribBeneficiaire', libelle: 'RIB bénéficiaire' },
    { cle: 'montant', libelle: 'Montant' },
    { cle: 'libelle', libelle: 'Libellé' },
    { cle: 'observation', libelle: 'Observation' },
    { cle: 'statut', libelle: 'Statut' },
  ];
}
