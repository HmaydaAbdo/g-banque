import { TestBed } from '@angular/core/testing';
import { ConfirmationService, MessageService } from 'primeng/api';
import { of } from 'rxjs';
import { AuthService } from '../../../../auth/services/auth.service';
import { NotificationService } from '../../../notification/service/NotificationService';
import { ThemeService } from '../../services/ThemeService';
import { NavbarComponent } from './navbar.component';

describe('NavbarComponent — liens de la barre du haut selon le profil', () => {
  const liens = (autorites: string[], admin = false): string[] => {
    TestBed.resetTestingModule();
    TestBed.configureTestingModule({
      providers: [
        ConfirmationService, MessageService,
        { provide: AuthService, useValue: { isSystemAdmin: () => admin, getAuthorities: () => autorites, getUsername: () => null, isAuthenticated$: of(false) } },
        { provide: NotificationService, useValue: { resetNotifications: () => undefined } },
        { provide: ThemeService, useValue: {} },
      ],
    });
    const navbar = TestBed.runInInjectionContext(() => new NavbarComponent());
    navbar.ngOnInit();
    return navbar.filteredMenuItems.map(item => item.label);
  };
  const finance = ['Accueil', 'Historique des Rapprochements', 'Comptes Bancaires', 'Lignes Ponctuelles'];

  it('un compte Marchés (membre ou directeur) ne voit que l’accueil', () => {
    expect(liens(['DEPT_MARCHES:MEMBER'])).toEqual(['Accueil']);
    expect(liens(['DEPT_MARCHES:DIRECTOR'])).toEqual(['Accueil']);
  });

  it('un compte Finance et l’administrateur système voient tous les liens', () => {
    expect(liens(['DEPT_Finance:MEMBER'])).toEqual(finance);
    expect(liens(['DEPT_Finance:DIRECTOR'])).toEqual(finance);
    expect(liens([], true)).toEqual(finance);
  });
});
