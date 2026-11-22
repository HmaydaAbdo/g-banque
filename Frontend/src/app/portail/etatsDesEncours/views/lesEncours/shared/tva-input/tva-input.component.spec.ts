import { ComponentFixture, TestBed } from '@angular/core/testing';

import { TvaInputComponent } from './tva-input.component';
import {
  decrireSaisieTva,
  MODE_SAISIE_MONTANT,
  messageErreurTva,
  SaisieTva,
  saisieTvaParDefaut,
} from './saisie-tva.model';
import { testProviders } from '../../../../../../../testing/test-providers';

describe('TvaInputComponent — TVA libre à la validation (GBAN-33)', () => {
  let fixture: ComponentFixture<TvaInputComponent>;
  let component: TvaInputComponent;
  let emises: (SaisieTva | null)[];

  const valider = () => component.validate(null as never);

  beforeEach(() => {
    TestBed.configureTestingModule({ imports: [TvaInputComponent], providers: [...testProviders] });
    fixture = TestBed.createComponent(TvaInputComponent);
    component = fixture.componentInstance;
    emises = [];
    component.registerOnChange(valeur => emises.push(valeur));
    fixture.detectChanges();
  });

  it('propose les taux marocains puis la saisie du montant, sauf en lot', () => {
    expect(component.options.map(o => o.label)).toEqual(['0 %', '10 %', '14 %', '20 %', 'Saisir le montant…']);

    component.autoriserSaisieLibre = false;
    component.ngOnChanges({ autoriserSaisieLibre: {} as never });
    expect(component.options.map(o => o.label)).toEqual(['0 %', '10 %', '14 %', '20 %']);
  });

  it('un taux choisi émet un taux et aucun montant', () => {
    component.onModeChange(20);

    expect(emises).toEqual([{ tauxTva: 20, montantTva: null }]);
    expect(valider()).toBeNull();
  });

  it('un montant saisi émet un montant et aucun taux', () => {
    component.onModeChange(MODE_SAISIE_MONTANT);
    component.onMontantChange(12.34);

    expect(emises[emises.length - 1]).toEqual({ tauxTva: null, montantTva: 12.34 });
    expect(valider()).toBeNull();
  });

  it('passer de la saisie du montant à un taux efface le montant : jamais les deux', () => {
    component.onModeChange(MODE_SAISIE_MONTANT);
    component.onMontantChange(50);

    component.onModeChange(10);

    expect(component.montant).toBeNull();
    expect(emises[emises.length - 1]).toEqual({ tauxTva: 10, montantTva: null });
  });

  it('un taux de 0 % et un montant de 0 sont des saisies valides', () => {
    component.onModeChange(0);
    expect(valider()).toBeNull();

    component.onModeChange(MODE_SAISIE_MONTANT);
    component.onMontantChange(0);
    expect(valider()).toBeNull();
  });

  it('refuse une saisie vide, un montant manquant, négatif ou supérieur au TTC', () => {
    expect(valider()).toEqual({ tvaRequise: true });

    component.onModeChange(MODE_SAISIE_MONTANT);
    expect(valider()).toEqual({ montantTvaRequis: true });

    component.onMontantChange(-1);
    expect(valider()).toEqual({ montantTvaNegatif: true });

    component.montantMax = 120;
    component.onMontantChange(120.01);
    expect(valider()).toEqual({ montantTvaSuperieurAuTotal: { max: 120 } });

    component.onMontantChange(120);
    expect(valider()).toBeNull();
  });

  it('relit une valeur existante : un montant ouvre la saisie libre, un taux sélectionne le taux', () => {
    component.writeValue({ tauxTva: null, montantTva: 7 });
    expect(component.estSaisieLibre).toBeTrue();
    expect(component.montant).toBe(7);

    component.writeValue({ tauxTva: 14, montantTva: null });
    expect(component.estSaisieLibre).toBeFalse();
    expect(component.mode).toBe(14);
    expect(component.montant).toBeNull();

    component.writeValue(null);
    expect(component.mode).toBeNull();
  });

  it('affiche le champ montant seulement en saisie libre', () => {
    expect(fixture.nativeElement.querySelector('p-inputNumber')).toBeNull();

    component.onModeChange(MODE_SAISIE_MONTANT);
    fixture.detectChanges();

    expect(fixture.nativeElement.querySelector('p-inputNumber')).not.toBeNull();
  });
});

describe('saisie-tva.model — libellés et messages (GBAN-33)', () => {
  it('la saisie par défaut est un taux de 0 %', () => {
    expect(saisieTvaParDefaut()).toEqual({ tauxTva: 0, montantTva: null });
  });

  it('décrit la saisie dans les récapitulatifs de confirmation', () => {
    expect(decrireSaisieTva({ tauxTva: 20, montantTva: null })).toBe('20 %');
    expect(decrireSaisieTva({ tauxTva: 0, montantTva: null })).toBe('0 %');
    expect(decrireSaisieTva({ tauxTva: null, montantTva: 0 })).toContain('MAD');
    expect(decrireSaisieTva(null)).toBe('-');
  });

  it('choisit le message d\'erreur selon l\'erreur du champ', () => {
    expect(messageErreurTva(null)).toBe('');
    expect(messageErreurTva({ montantTvaSuperieurAuTotal: true })).toContain('dépasser');
    expect(messageErreurTva({ montantTvaNegatif: true })).toContain('négatif');
    expect(messageErreurTva({ montantTvaRequis: true })).toContain('Saisir');
    expect(messageErreurTva({ tvaRequise: true })).toBe('La TVA est obligatoire');
  });
});
