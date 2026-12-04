import { protegerChampsNumeriques } from './molette-champs-numeriques';

describe('molette sur les champs numériques', () => {
  let documentTest: Document;

  beforeAll(() => {
    documentTest = document;
    protegerChampsNumeriques(documentTest);
  });

  const champ = (type: string): HTMLInputElement => {
    const input = documentTest.createElement('input');
    input.type = type;
    documentTest.body.appendChild(input);
    input.focus();
    return input;
  };
  const molette = (cible: HTMLElement) => cible.dispatchEvent(new WheelEvent('wheel', { deltaY: 100, bubbles: true }));

  afterEach(() => documentTest.querySelectorAll('body > input').forEach(e => e.remove()));

  it('un champ montant actif perd le focus avant que la molette ne change sa valeur', () => {
    const input = champ('number');
    input.value = '3000';
    molette(input);
    expect(documentTest.activeElement).not.toBe(input);
    expect(input.value).toBe('3000');
  });

  it('les autres champs gardent le focus', () => {
    const input = champ('text');
    molette(input);
    expect(documentTest.activeElement).toBe(input);
  });
});
