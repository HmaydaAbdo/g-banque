import { of } from 'rxjs';
import { ComponentFixture, TestBed } from '@angular/core/testing';

import { DroitConstateListComponent } from './droit-constate-list.component';
import { DroitConstateService } from '../../service/DroitConstateService';
import { testProviders } from '../../../../../testing/test-providers';

describe('DroitConstateListComponent', () => {
  let component: DroitConstateListComponent;
  let fixture: ComponentFixture<DroitConstateListComponent>;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      providers: testProviders,
      imports: [DroitConstateListComponent]
    })
    .compileComponents();
    
    fixture = TestBed.createComponent(DroitConstateListComponent);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });
  it("exporte avec les filtres actifs, le format et les colonnes choisis", () => {
    const service = TestBed.inject(DroitConstateService);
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

});
