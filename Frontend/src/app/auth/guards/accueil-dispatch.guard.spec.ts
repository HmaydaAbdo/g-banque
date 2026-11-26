import { TestBed } from '@angular/core/testing';
import { ActivatedRouteSnapshot, Router, RouterStateSnapshot, UrlTree } from '@angular/router';

import { accueilDispatchGuard } from './accueil-dispatch.guard';
import { AuthService } from '../services/auth.service';
import { testProviders } from '../../../testing/test-providers';

describe('accueilDispatchGuard', () => {
  let authorities: string[];
  let admin: boolean;

  const destination = () => {
    const resultat = TestBed.runInInjectionContext(() => accueilDispatchGuard(
      {} as ActivatedRouteSnapshot, { url: '/portail/accueil' } as RouterStateSnapshot));
    return TestBed.inject(Router).serializeUrl(resultat as UrlTree);
  };

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: testProviders });
    const auth = TestBed.inject(AuthService);
    spyOn(auth, 'isAuthenticated').and.returnValue(true);
    spyOn(auth, 'isSystemAdmin').and.callFake(() => admin);
    spyOn(auth, 'getAuthorities').and.callFake(() => authorities);
    admin = false;
  });

  it('administrateur système et Finance : tableau de bord Finance', () => {
    admin = true;
    authorities = ['SYSTEM_ADMIN'];
    expect(destination()).toBe('/portail/accueil/finance');
    admin = false;
    authorities = ['DEPT_Finance:MEMBER', 'DEPT_MARCHES:MEMBER'];
    expect(destination()).toBe('/portail/accueil/finance');
  });

  it('GBAN-86 : membre ou directeur Marchés : tableau de bord Marchés', () => {
    authorities = ['DEPT_MARCHES:DIRECTOR'];
    expect(destination()).toBe('/portail/accueil/marches');
  });

  it('autre département : page de bienvenue', () => {
    authorities = ['DEPT_TRESORERIE:MEMBER'];
    expect(destination()).toBe('/portail/accueil/bienvenue');
  });
});
