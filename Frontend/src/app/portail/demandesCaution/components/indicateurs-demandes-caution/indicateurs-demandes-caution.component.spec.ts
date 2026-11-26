import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { of, throwError } from 'rxjs';
import { DemandeCautionService } from '../../services/demande-caution.service';
import { IndicateursDemandesCautionComponent } from './indicateurs-demandes-caution.component';

describe('IndicateursDemandesCautionComponent (GBAN-86)', () => {
  let service: jasmine.SpyObj<DemandeCautionService>;

  const creer = (echec = false) => {
    service = jasmine.createSpyObj<DemandeCautionService>('DemandeCautionService', ['compter']);
    const nombres: Record<string, number> = { A_SIGNER_DT: 4, A_SIGNER_DAF: 2, A_RECUPERER_SECRETARIAT: 0 };
    service.compter.and.callFake(statut => echec ? throwError(() => new Error('réseau')) : of(nombres[statut]));
    TestBed.configureTestingModule({
      imports: [IndicateursDemandesCautionComponent],
      providers: [provideRouter([]), { provide: DemandeCautionService, useValue: service }],
    });
    const fixture = TestBed.createComponent(IndicateursDemandesCautionComponent);
    fixture.detectChanges();
    return fixture;
  };

  it('une carte par état avec son nombre, qui ouvre la liste filtrée sur cet état', () => {
    const el = creer().nativeElement as HTMLElement;
    const cartes = Array.from(el.querySelectorAll('a.carte'));
    expect(cartes.length).toBe(3);
    expect(cartes.map(c => c.querySelector('.nombre')?.textContent?.trim())).toEqual(['4', '2', '0']);
    expect(cartes[0].textContent).toContain('À signer DT');
    expect(cartes[1].getAttribute('href')).toBe('/portail/demandes-caution?statut=A_SIGNER_DAF');
    expect(service.compter.calls.allArgs().map(a => a[0])).toEqual(['A_SIGNER_DT', 'A_SIGNER_DAF', 'A_RECUPERER_SECRETARIAT']);
  });

  it('échec du chargement : message et bouton Réessayer qui relance les comptages', () => {
    const fixture = creer(true);
    const el = fixture.nativeElement as HTMLElement;
    expect(el.querySelector('[role="alert"]')?.textContent).toContain('n’ont pas pu être chargés');
    expect(el.querySelector('a.carte')).toBeNull();

    service.compter.and.returnValue(of(1));
    (el.querySelector('[role="alert"] button') as HTMLButtonElement).click();
    fixture.detectChanges();
    expect(el.querySelectorAll('a.carte').length).toBe(3);
  });
});
