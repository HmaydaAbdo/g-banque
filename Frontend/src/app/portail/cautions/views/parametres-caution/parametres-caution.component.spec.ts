import { CUSTOM_ELEMENTS_SCHEMA } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { ActivatedRoute, Router, convertToParamMap } from '@angular/router';
import { NoopAnimationsModule } from '@angular/platform-browser/animations';
import { BreadcrumbModule } from 'primeng/breadcrumb';
import { ToastModule } from 'primeng/toast';
import { BehaviorSubject } from 'rxjs';
import { ParametresCautionComponent } from './parametres-caution.component';

describe('ParametresCautionComponent (GBAN-83)', () => {
  let params: BehaviorSubject<ReturnType<typeof convertToParamMap>>;
  let router: jasmine.SpyObj<Router>;

  const creer = (onglet: string | null) => {
    params = new BehaviorSubject(convertToParamMap(onglet ? { onglet } : {}));
    router = jasmine.createSpyObj<Router>('Router', ['navigate']);
    TestBed.configureTestingModule({
      imports: [ParametresCautionComponent, NoopAnimationsModule],
      providers: [
        { provide: ActivatedRoute, useValue: { queryParamMap: params } },
        { provide: Router, useValue: router },
      ],
    });
    // les onglets sont testés chacun dans leur spec : ici, seul l'aiguillage compte
    TestBed.overrideComponent(ParametresCautionComponent, {
      set: { imports: [BreadcrumbModule, ToastModule], schemas: [CUSTOM_ELEMENTS_SCHEMA] },
    });
    const fixture = TestBed.createComponent(ParametresCautionComponent);
    fixture.detectChanges();
    return fixture;
  };

  const onglets = (hote: HTMLElement) => Array.from(hote.querySelectorAll<HTMLButtonElement>('[role="tab"]'));

  it('quatre onglets ; sans paramètre ou avec un onglet inconnu, « Délai et jours fériés » est affiché', () => {
    const fixture = creer(null);
    const hote = fixture.nativeElement as HTMLElement;
    expect(onglets(hote).map(o => o.textContent?.trim()))
      .toEqual(['Délai et jours fériés', 'Commissions', 'Courrier aux banques', 'Modèles standards']);
    expect(onglets(hote)[0].getAttribute('aria-selected')).toBe('true');
    expect(hote.querySelector('app-onglet-delai-caution')).not.toBeNull();

    params.next(convertToParamMap({ onglet: 'inconnu' }));
    fixture.detectChanges();
    expect(fixture.componentInstance.onglet).toBe('delai');
  });

  it('l’onglet vient de l’adresse : une ancienne adresse redirigée ouvre le bon onglet', () => {
    const fixture = creer('modeles');
    const hote = fixture.nativeElement as HTMLElement;
    expect(hote.querySelector('app-modeles-standards-list')).not.toBeNull();
    expect(hote.querySelector('app-onglet-delai-caution')).toBeNull();

    params.next(convertToParamMap({ onglet: 'commissions' }));
    fixture.detectChanges();
    expect(hote.querySelector('app-onglet-commissions-caution')).not.toBeNull();
    expect(onglets(hote)[1].getAttribute('aria-selected')).toBe('true');
    expect(onglets(hote)[1].tabIndex).toBe(0);
    expect(onglets(hote)[0].tabIndex).toBe(-1);
  });

  it('un clic ou les flèches changent l’onglet dans l’adresse', () => {
    const fixture = creer('delai');
    const hote = fixture.nativeElement as HTMLElement;
    onglets(hote)[2].click();
    expect(router.navigate).toHaveBeenCalledWith([], jasmine.objectContaining({ queryParams: { onglet: 'courrier' } }));

    router.navigate.calls.reset();
    hote.querySelector('[role="tablist"]')!.dispatchEvent(new KeyboardEvent('keydown', { key: 'ArrowLeft' }));
    expect(router.navigate).toHaveBeenCalledWith([], jasmine.objectContaining({ queryParams: { onglet: 'modeles' } }));

    router.navigate.calls.reset();
    onglets(hote)[0].click();
    expect(router.navigate).not.toHaveBeenCalled();
  });
});
