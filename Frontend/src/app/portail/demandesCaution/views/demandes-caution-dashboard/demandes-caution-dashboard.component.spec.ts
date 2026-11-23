import { TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { MessageService } from 'primeng/api';
import { of } from 'rxjs';
import { DemandeCautionService } from '../../services/demande-caution.service';
import { AuthService } from '../../../../auth/services/auth.service';
import { DemandesCautionDashboardComponent } from './demandes-caution-dashboard.component';

describe('DemandesCautionDashboardComponent — sélection pour impression', () => {
  const d = (id: number) => ({ id, referenceContexte: `AO ${id}`, nomMarche: 'x', typeCaution: 'PROVISOIRE', montantCaution: 10, dateSouhaitee: '2026-12-01' });
  let fixture: ReturnType<typeof TestBed.createComponent<DemandesCautionDashboardComponent>>;

  beforeEach(() => {
    const service = jasmine.createSpyObj<DemandeCautionService>('DemandeCautionService', ['lister', 'compter']);
    service.lister.and.returnValue(of({ content: [d(1), d(2), d(3)], totalElements: 3 } as never) as never);
    service.compter.and.returnValue(of(3));
    TestBed.configureTestingModule({
      imports: [DemandesCautionDashboardComponent],
      providers: [provideRouter([]), MessageService, { provide: DemandeCautionService, useValue: service }, { provide: AuthService, useValue: { isSystemAdmin: () => false } }],
    });
    fixture = TestBed.createComponent(DemandesCautionDashboardComponent);
    fixture.detectChanges();
  });

  it('coche une page entière puis ouvre l’impression groupée avec les identifiants triés', () => {
    const navigate = spyOn(TestBed.inject(Router), 'navigate').and.resolveTo(true);
    const entete = fixture.nativeElement.querySelector('th.sel input') as HTMLInputElement;
    entete.checked = true;
    entete.dispatchEvent(new Event('change'));
    fixture.detectChanges();
    expect(fixture.componentInstance.selection.size).toBe(3);
    expect(fixture.nativeElement.querySelector('.barre-selection').textContent).toContain('Imprimer le document groupé');

    fixture.componentInstance.basculer(2);
    fixture.componentInstance.imprimerSelection();
    expect(navigate.calls.mostRecent().args[1]?.queryParams).toEqual({ ids: '1,3' });
  });

  it('en vue Kanban, les cartes sont sélectionnables et imprimables sans glisser-déposer', () => {
    fixture.componentInstance.changerVue('kanban');
    fixture.detectChanges();
    const el = fixture.nativeElement as HTMLElement;
    expect(el.querySelectorAll('.card').length).toBe(3);
    expect(el.querySelectorAll('.card a[href*="imprimer"]').length).toBe(3);
    expect(el.querySelector('[draggable="true"]')).toBeNull();
    (el.querySelector('.card-sel input') as HTMLInputElement).dispatchEvent(new Event('change'));
    fixture.detectChanges();
    expect(el.querySelector('.barre-selection')?.textContent).toContain('Imprimer le document groupé');
  });

  it('sans sélection, aucune barre d’action', () => {
    expect(fixture.nativeElement.querySelector('.barre-selection')).toBeNull();
  });
});
