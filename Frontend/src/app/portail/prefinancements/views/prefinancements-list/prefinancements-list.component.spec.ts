import { of } from 'rxjs';
import { ComponentFixture, TestBed } from '@angular/core/testing';

import { PrefinancementsListComponent } from './prefinancements-list.component';
import { PrefinancementService } from '../../service/PrefinancementService';
import { testProviders } from '../../../../../testing/test-providers';

describe('PrefinancementsListComponent', () => {
  let component: PrefinancementsListComponent;
  let fixture: ComponentFixture<PrefinancementsListComponent>;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      providers: testProviders,
      imports: [PrefinancementsListComponent]
    })
    .compileComponents();
    
    fixture = TestBed.createComponent(PrefinancementsListComponent);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });
  it("exporte avec les filtres actifs, le format et les colonnes choisis", () => {
    const service = TestBed.inject(PrefinancementService);
    const blob = new Blob();
    const spy = spyOn(service, 'exporter').and.returnValue(of(blob));
    component.searchForm.patchValue({ marcheId: 7 });
    component.exporter('excel', ['montant', 'statut']).subscribe();
    expect(spy).toHaveBeenCalledOnceWith(jasmine.objectContaining({ marcheId: 7 }), 'excel', ['montant', 'statut']);
  });

  it("n'affiche « Réinitialiser » que lorsqu'un filtre est posé", () => {
    expect(component.hasActiveFilter).toBeFalse();
    component.searchForm.patchValue({ marcheId: 7 });
    expect(component.hasActiveFilter).toBeTrue();
  });

  it("télécharge l'état global par marché sans tenir compte des filtres", () => {
    const service = TestBed.inject(PrefinancementService);
    const spy = spyOn(service, 'exportGlobalPdf').and.returnValue(of(new Blob()));
    spyOn(URL, 'createObjectURL').and.returnValue('blob:essai');
    spyOn(URL, 'revokeObjectURL');
    spyOn(HTMLAnchorElement.prototype, 'click');
    component.exporterGlobal();
    expect(spy).toHaveBeenCalledOnceWith();
    expect(component.exportGlobalEnCours).toBeFalse();
  });
});
