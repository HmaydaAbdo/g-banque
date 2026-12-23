import { designationMoyenPaiement, MoyenPaiementAvance } from './avance-leasing';

describe('designationMoyenPaiement', () => {
  const moyen = (surcharge: Partial<MoyenPaiementAvance>): MoyenPaiementAvance => ({
    type: 'CHEQUE', id: 1, numero: '123', libelle: 'Loyer majoré', montant: 3000, statut: 'ENCOURS',
    dateEmission: null, dateOperation: null, dateValeur: null, beneficiaire: null, nomBanque: null, ...surcharge
  });

  it('désigne un chèque, une LCN ou un virement par son numéro', () => {
    expect(designationMoyenPaiement(moyen({}))).toBe('Chèque n° 123');
    expect(designationMoyenPaiement(moyen({ type: 'VIREMENT', numero: null }))).toBe('Virement (sans numéro)');
  });

  it('désigne un prélèvement par son libellé, puisqu\'il n\'a pas de numéro', () => {
    expect(designationMoyenPaiement(moyen({ type: 'PRELEVEMENT', numero: null }))).toBe('Prélèvement « Loyer majoré »');
  });
});
