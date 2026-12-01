import { of } from 'rxjs';
import { ComponentFixture, TestBed } from '@angular/core/testing';

import { FactoringListComponent } from './factoring-list.component';
import { FactoringService } from '../../service/FactoringService';
import { testProviders } from '../../../../../testing/test-providers';

describe('FactoringListComponent', () => {
  let component: FactoringListComponent;
  let fixture: ComponentFixture<FactoringListComponent>;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      providers: testProviders,
      imports: [FactoringListComponent]
    })
    .compileComponents();

    fixture = TestBed.createComponent(FactoringListComponent);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });
  it("exporte avec les filtres actifs, le format et les colonnes choisis", () => {
    const service = TestBed.inject(FactoringService);
    const spy = spyOn(service, 'exporter').and.returnValue(of(new Blob()));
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
