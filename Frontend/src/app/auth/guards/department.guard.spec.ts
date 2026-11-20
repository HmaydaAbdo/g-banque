import { TestBed } from '@angular/core/testing';
import { ActivatedRouteSnapshot, Router, RouterStateSnapshot } from '@angular/router';

import { departmentGuard } from './department.guard';
import { AuthService } from '../services/auth.service';
import { testProviders } from '../../../testing/test-providers';

describe('departmentGuard', () => {
  let authorities: string[];

  const executer = (department: string | string[]) =>
    TestBed.runInInjectionContext(() => departmentGuard(department)(
      {} as ActivatedRouteSnapshot, { url: '/portail/cautions' } as RouterStateSnapshot));

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: testProviders });
    const auth = TestBed.inject(AuthService);
    spyOn(auth, 'isAuthenticated').and.returnValue(true);
    spyOn(auth, 'getAuthorities').and.callFake(() => authorities);
    spyOn(TestBed.inject(Router), 'navigate').and.resolveTo(true);
  });

  it('accepte un membre de l’un des départements listés', () => {
    authorities = ['DEPT_MARCHES:DIRECTOR'];
    expect(executer(['Finance', 'MARCHES'])).toBeTrue();
  });

  it('refuse un utilisateur hors des départements listés', () => {
    authorities = ['DEPT_TRESORERIE:MEMBER'];
    expect(executer(['Finance', 'MARCHES'])).toBeFalse();
  });

  it('conserve le comportement à un seul département', () => {
    authorities = ['DEPT_Finance:MEMBER'];
    expect(executer('Finance')).toBeTrue();
    expect(executer('MARCHES')).toBeFalse();
  });
});
