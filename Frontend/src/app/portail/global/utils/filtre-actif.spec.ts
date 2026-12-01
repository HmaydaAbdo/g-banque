import { filtreActif } from './filtre-actif';

describe('filtreActif', () => {
  it('est faux quand aucun filtre n’est posé', () => {
    expect(filtreActif({ numero: '', montant: null, banque: undefined, statuts: [] })).toBeFalse();
  });

  it('est vrai dès qu’un filtre est renseigné', () => {
    expect(filtreActif({ numero: '12', montant: null })).toBeTrue();
    expect(filtreActif({ montant: 0 })).toBeTrue();
    expect(filtreActif({ statuts: ['ENCOURS'] })).toBeTrue();
    expect(filtreActif({ dateValeurFrom: new Date(2026, 10, 30) })).toBeTrue();
  });
});
