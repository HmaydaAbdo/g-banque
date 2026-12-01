import { of } from 'rxjs';
import { ComponentFixture, TestBed } from '@angular/core/testing';

import { MarchesListComponent } from './marches-list.component';
import { MarcheService } from '../../service/marche-service.service';
import { testProviders } from '../../../../../testing/test-providers';

describe('MarchesListComponent', () => {
  let component: MarchesListComponent;
  let fixture: ComponentFixture<MarchesListComponent>;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      providers: testProviders,
      imports: [MarchesListComponent]
    })
    .compileComponents();
    
    fixture = TestBed.createComponent(MarchesListComponent);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });
  it("exporte avec les filtres actifs, le format et les colonnes choisis", () => {
    const service = TestBed.inject(MarcheService);
    const spy = spyOn(service, 'exporter').and.returnValue(of(new Blob()));
    component.searchForm.patchValue({ numero: 'ABC' });
    component.exporter('excel', ['montant', 'statut']).subscribe();
    expect(spy).toHaveBeenCalledOnceWith(jasmine.objectContaining({ numero: 'ABC' }), 'excel', ['montant', 'statut']);
  });

  it("n'affiche « Réinitialiser » que lorsqu'un filtre est posé", () => {
    expect(component.hasActiveFilter).toBeFalse();
    component.searchForm.patchValue({ numero: 'ABC' });
    expect(component.hasActiveFilter).toBeTrue();
  });
});
