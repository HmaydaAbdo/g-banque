import { TestBed } from '@angular/core/testing';
import { of, throwError } from 'rxjs';
import { AuthService } from '../../../../auth/services/auth.service';
import { ParametresCautionService } from '../../service/parametres-caution.service';
import { ADRESSES_EMAIL, ParametresCautionComponent } from './parametres-caution.component';

describe('ParametresCautionComponent (GBAN-80)', () => {
  let service: jasmine.SpyObj<ParametresCautionService>;

  const creer = (admin: boolean, echec = false) => {
    service = jasmine.createSpyObj<ParametresCautionService>('ParametresCautionService',
      ['getParametres', 'modifierDelai', 'getCourrier', 'modifierCourrier', 'getJoursFeries']);
    service.getJoursFeries.and.returnValue(of({ annee: 2026, jours: [], fetes: [] }));
    service.getParametres.and.returnValue(echec ? throwError(() => new Error('réseau'))
      : of({ delaiJoursOuvres: 3, dateModification: '2026-11-26T10:00:00Z' }));
    service.getCourrier.and.returnValue(of({ copies: 'secretariat@staport.ma', dateModification: '2026-11-23T10:00:00Z' }));
    service.modifierDelai.and.callFake(dto => of({ delaiJoursOuvres: dto.delaiJoursOuvres, dateModification: '2026-11-26T11:00:00Z' }));
    service.modifierCourrier.and.callFake(dto => of({ copies: dto.copies, dateModification: '2026-11-26T11:00:00Z' }));
    TestBed.configureTestingModule({
      imports: [ParametresCautionComponent],
      providers: [
        { provide: ParametresCautionService, useValue: service },
        { provide: AuthService, useValue: { isSystemAdmin: () => admin } },
      ],
    });
    const fixture = TestBed.createComponent(ParametresCautionComponent);
    fixture.detectChanges();
    return fixture;
  };

  it('administrateur : modifie le délai (entier de 1 à 30) et les adresses en copie', () => {
    const fixture = creer(true);
    const c = fixture.componentInstance;
    expect(c.delaiForm.value.delaiJoursOuvres).toBe(3);
    expect(c.copiesForm.value.copies).toBe('secretariat@staport.ma');

    c.delaiForm.setValue({ delaiJoursOuvres: 31 });
    c.enregistrerDelai();
    c.delaiForm.setValue({ delaiJoursOuvres: 0 });
    c.enregistrerDelai();
    expect(service.modifierDelai).not.toHaveBeenCalled();

    c.delaiForm.setValue({ delaiJoursOuvres: 5 });
    c.enregistrerDelai();
    expect(service.modifierDelai).toHaveBeenCalledOnceWith({ delaiJoursOuvres: 5 });
    expect(c.delaiJoursOuvres).toBe(5);

    c.copiesForm.setValue({ copies: ' secretariat@staport.ma ; finance@staport.ma ' });
    c.enregistrerCopies();
    expect(service.modifierCourrier).toHaveBeenCalledOnceWith({ copies: 'secretariat@staport.ma ; finance@staport.ma' });
  });

  it('adresse invalide refusée sans appel au serveur', () => {
    const fixture = creer(true);
    fixture.componentInstance.copiesForm.setValue({ copies: 'pas-une-adresse' });
    fixture.componentInstance.enregistrerCopies();
    expect(service.modifierCourrier).not.toHaveBeenCalled();
    expect(ADRESSES_EMAIL.test('a@b.ma, c@d.ma')).toBeTrue();
    expect(ADRESSES_EMAIL.test('')).toBeTrue();
    expect(ADRESSES_EMAIL.test('a@b')).toBeFalse();
  });

  it('utilisateur Finance ou Marchés : valeurs en lecture seule, sans champ ni bouton', () => {
    const fixture = creer(false);
    const hote = fixture.nativeElement as HTMLElement;
    expect(hote.querySelector('input')).toBeNull();
    expect(hote.querySelector('button[type="submit"]')).toBeNull();
    expect(hote.textContent).toContain('3 jours ouvrés');
    expect(hote.textContent).toContain('secretariat@staport.ma');
  });

  it('échec du chargement : message et bouton Réessayer', () => {
    const fixture = creer(true, true);
    const hote = fixture.nativeElement as HTMLElement;
    expect(hote.textContent).toContain('Les paramètres n’ont pas pu être chargés.');
    service.getParametres.and.returnValue(of({ delaiJoursOuvres: 4, dateModification: '2026-11-26T10:00:00Z' }));
    (hote.querySelector('[role="alert"] button') as HTMLButtonElement).click();
    fixture.detectChanges();
    expect(fixture.componentInstance.erreur).toBeFalse();
    expect(fixture.componentInstance.delaiForm.value.delaiJoursOuvres).toBe(4);
  });
});
