import { of } from 'rxjs';
import { ComponentFixture, TestBed } from '@angular/core/testing';

import { DecomptesListComponent } from './decomptes-list.component';
import { DecompteService } from '../../service/DecompteService';
import { testProviders } from '../../../../../testing/test-providers';

describe('DecomptesListComponent', () => {
  let component: DecomptesListComponent;
  let fixture: ComponentFixture<DecomptesListComponent>;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      providers: testProviders,
      imports: [DecomptesListComponent]
    })
    .compileComponents();
    
    fixture = TestBed.createComponent(DecomptesListComponent);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });
  it("exporte avec les filtres actifs, le format et les colonnes choisis", () => {
    const service = TestBed.inject(DecompteService);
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
