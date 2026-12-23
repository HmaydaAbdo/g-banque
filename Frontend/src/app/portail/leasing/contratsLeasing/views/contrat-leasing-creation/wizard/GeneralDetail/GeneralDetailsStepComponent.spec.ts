import { ComponentFixture, TestBed } from '@angular/core/testing';
import { of } from 'rxjs';

import { testProviders } from '../../../../../../../../testing/test-providers';
import { MoyenPaiementAvance } from '../../../../dtos/avance-leasing';
import { EcheanceLeasingService } from '../../../../services/EcheanceLeasingService';
import { LeasingContractWizardService } from '../../../../services/LeasingContractWizardService';
import { GeneralDetailsStepComponent } from './GeneralDetailsStepComponent';

describe('GeneralDetailsStepComponent : avance réglée par un prélèvement', () => {
  let fixture: ComponentFixture<GeneralDetailsStepComponent>;
  let component: GeneralDetailsStepComponent;
  let echeances: jasmine.SpyObj<EcheanceLeasingService>;

  const prelevement: MoyenPaiementAvance = {
    type: 'PRELEVEMENT', id: 7, numero: null, libelle: 'Loyer majoré', montant: 3000, statut: 'ENCOURS',
    dateEmission: '2026-11-01', dateOperation: null, dateValeur: null, beneficiaire: null, nomBanque: 'BMCI'
  };

  beforeEach(() => {
    echeances = jasmine.createSpyObj('EcheanceLeasingService', ['getMoyensPaiementDisponibles']);
    echeances.getMoyensPaiementDisponibles.and.returnValue(
      of({ content: [prelevement], page: { size: 20, number: 0, totalElements: 1, totalPages: 1 } } as any));
    TestBed.configureTestingModule({
      imports: [GeneralDetailsStepComponent],
      providers: [...testProviders, LeasingContractWizardService, { provide: EcheanceLeasingService, useValue: echeances }]
    });
    fixture = TestBed.createComponent(GeneralDetailsStepComponent);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('propose le prélèvement, en plus du chèque, de la LCN et du virement', () => {
    expect(component.typesMoyen.map(t => t.value)).toEqual(['CHEQUE', 'LCN', 'VIREMENT', 'PRELEVEMENT']);
  });

  it('charge les prélèvements, cherchés et présentés par leur libellé', () => {
    component.typeMoyenAvanceControl.setValue('PRELEVEMENT');

    expect(echeances.getMoyensPaiementDisponibles).toHaveBeenCalledWith('PRELEVEMENT', '', null, 0, 20);
    expect(component.moyens).toEqual([prelevement]);
    expect(component.critereRecherche).toBe('libellé');
    expect(component.titreOption(prelevement)).toBe('Loyer majoré');
  });

  it('retient le prélèvement choisi et le désigne par son libellé, sans bénéficiaire vide', () => {
    component.typeMoyenAvanceControl.setValue('PRELEVEMENT');
    component.moyenAvanceControl.setValue(prelevement);
    fixture.detectChanges();

    const detail = fixture.nativeElement.querySelector('.avance__choisie-detail').textContent;
    expect(detail).toContain('Prélèvement « Loyer majoré » · BMCI');
    expect(detail).not.toContain('—');
  });
});
