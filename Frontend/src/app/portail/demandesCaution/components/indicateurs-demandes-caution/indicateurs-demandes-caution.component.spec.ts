import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { of, throwError } from 'rxjs';
import { DemandeCautionService } from '../../services/demande-caution.service';
import { IndicateursDemandesCautionComponent } from './indicateurs-demandes-caution.component';

describe('IndicateursDemandesCautionComponent (GBAN-86)', () => {
  let service: jasmine.SpyObj<DemandeCautionService>;

  const creer = (echec = false, variante?: 'cartes' | 'bandeau') => {
    service = jasmine.createSpyObj<DemandeCautionService>('DemandeCautionService', ['compter']);
    const nombres: Record<string, number> = { A_VALIDER_DT: 4, A_VALIDER_DAF: 2, A_RECUPERER_SECRETARIAT: 0, A_DEPOSER_PORTAIL: 1, REFUSEE: 0 };
    service.compter.and.callFake(statut => echec ? throwError(() => new Error('réseau')) : of(nombres[statut]));
    TestBed.configureTestingModule({
      imports: [IndicateursDemandesCautionComponent],
      providers: [provideRouter([]), { provide: DemandeCautionService, useValue: service }],
    });
    const fixture = TestBed.createComponent(IndicateursDemandesCautionComponent);
    if (variante) fixture.componentRef.setInput('variante', variante);
    fixture.detectChanges();
    return fixture;
  };

  it('une carte par état avec son nombre, qui ouvre la liste filtrée sur cet état', () => {
    const el = creer().nativeElement as HTMLElement;
    const cartes = Array.from(el.querySelectorAll('a.carte'));
    expect(cartes.length).toBe(5);
    expect(cartes.map(c => c.querySelector('.nombre')?.textContent?.trim())).toEqual(['4', '2', '0', '1', '0']);
    expect(cartes[0].textContent).toContain('À valider DT');
    expect(cartes[3].textContent).toContain('À déposer sur le portail');
    expect(cartes[1].getAttribute('href')).toBe('/portail/demandes-caution?statut=A_VALIDER_DAF');
    expect(service.compter.calls.allArgs().map(a => a[0])).toEqual(['A_VALIDER_DT', 'A_VALIDER_DAF', 'A_RECUPERER_SECRETARIAT', 'A_DEPOSER_PORTAIL', 'REFUSEE']);
  });

  it('échec du chargement : message et bouton Réessayer qui relance les comptages', () => {
    const fixture = creer(true);
    const el = fixture.nativeElement as HTMLElement;
    expect(el.querySelector('[role="alert"]')?.textContent).toContain('n’ont pas pu être chargés');
    expect(el.querySelector('a.carte')).toBeNull();

    service.compter.and.returnValue(of(1));
    (el.querySelector('[role="alert"] button') as HTMLButtonElement).click();
    fixture.detectChanges();
    expect(el.querySelectorAll('a.carte').length).toBe(5);
  });

  it('bandeau (accueil Finance) : une seule ligne, une pastille par état, grisée à zéro', () => {
    const el = creer(false, 'bandeau').nativeElement as HTMLElement;
    expect(el.querySelector('a.carte')).toBeNull();
    const pastilles = Array.from(el.querySelectorAll('nav.bandeau a.etat'));
    expect(pastilles.map(p => p.querySelector('.n')?.textContent?.trim())).toEqual(['4', '2', '0', '1', '0']);
    expect(pastilles.map(p => p.classList.contains('vide'))).toEqual([false, false, true, false, true]);
    expect(pastilles[1].getAttribute('href')).toBe('/portail/demandes-caution?statut=A_VALIDER_DAF');
    expect(pastilles[1].getAttribute('title')).toContain('la DAF choisit la banque');
  });

  it('bandeau : échec du chargement, mention courte et Réessayer', () => {
    const fixture = creer(true, 'bandeau');
    const el = fixture.nativeElement as HTMLElement;
    expect(el.querySelector('[role="alert"]')?.textContent).toContain('Indicateurs indisponibles');
    service.compter.and.returnValue(of(1));
    (el.querySelector('button.reessayer') as HTMLButtonElement).click();
    fixture.detectChanges();
    expect(el.querySelectorAll('a.etat').length).toBe(5);
  });
});
