import { CUSTOM_ELEMENTS_SCHEMA } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { NoopAnimationsModule } from '@angular/platform-browser/animations';
import { ReactiveFormsModule } from '@angular/forms';
import { ButtonModule } from 'primeng/button';
import { InputNumberModule } from 'primeng/inputnumber';
import { SkeletonModule } from 'primeng/skeleton';
import { MessageService } from 'primeng/api';
import { of, throwError } from 'rxjs';
import { AuthService } from '../../../../auth/services/auth.service';
import { ParametresCautionService } from '../../service/parametres-caution.service';
import { OngletDelaiCautionComponent } from './onglet-delai-caution.component';

describe('OngletDelaiCautionComponent (GBAN-80)', () => {
  let service: jasmine.SpyObj<ParametresCautionService>;

  const creer = (admin: boolean, echec = false) => {
    service = jasmine.createSpyObj<ParametresCautionService>('ParametresCautionService', ['getParametres', 'modifierDelai']);
    service.getParametres.and.returnValue(echec ? throwError(() => new Error('réseau'))
      : of({ delaiJoursOuvres: 3, tauxTvaCommission: 10, dateModification: '2026-11-26T10:00:00Z' }));
    service.modifierDelai.and.callFake(dto => of({ delaiJoursOuvres: dto.delaiJoursOuvres, tauxTvaCommission: 10, dateModification: '2026-11-26T11:00:00Z' }));
    TestBed.configureTestingModule({
      imports: [OngletDelaiCautionComponent, NoopAnimationsModule],
      providers: [
        { provide: ParametresCautionService, useValue: service },
        { provide: AuthService, useValue: { isSystemAdmin: () => admin } },
        { provide: MessageService, useValue: jasmine.createSpyObj('MessageService', ['add']) },
      ],
    });
    // le calendrier des jours non ouvrés a sa propre spec
    TestBed.overrideComponent(OngletDelaiCautionComponent, {
      set: { imports: [ReactiveFormsModule, ButtonModule, InputNumberModule, SkeletonModule], schemas: [CUSTOM_ELEMENTS_SCHEMA] },
    });
    const fixture = TestBed.createComponent(OngletDelaiCautionComponent);
    fixture.detectChanges();
    return fixture;
  };

  it('administrateur : délai entier de 1 à 30, rien n’est envoyé hors bornes', () => {
    const c = creer(true).componentInstance;
    expect(c.form.value.delaiJoursOuvres).toBe(3);
    c.form.setValue({ delaiJoursOuvres: 31 });
    c.enregistrer();
    c.form.setValue({ delaiJoursOuvres: 0 });
    c.enregistrer();
    expect(service.modifierDelai).not.toHaveBeenCalled();

    c.form.setValue({ delaiJoursOuvres: 5 });
    c.enregistrer();
    expect(service.modifierDelai).toHaveBeenCalledOnceWith({ delaiJoursOuvres: 5 });
    expect(c.delai).toBe(5);
    expect(c.form.pristine).toBeTrue();
  });

  it('Finance ou Marchés : valeur en lecture seule, sans champ ni bouton', () => {
    const hote = creer(false).nativeElement as HTMLElement;
    expect(hote.querySelector('p-inputnumber')).toBeNull();
    expect(hote.querySelector('button[type="submit"]')).toBeNull();
    expect(hote.textContent).toContain('3 jours ouvrés');
    expect(hote.textContent).toContain('Lecture seule');
  });

  it('échec du chargement : message et bouton Réessayer', () => {
    const fixture = creer(true, true);
    const hote = fixture.nativeElement as HTMLElement;
    expect(hote.textContent).toContain('Le délai n’a pas pu être chargé.');
    service.getParametres.and.returnValue(of({ delaiJoursOuvres: 4, tauxTvaCommission: 10, dateModification: '2026-11-26T10:00:00Z' }));
    (hote.querySelector('[role="alert"] button') as HTMLButtonElement).click();
    fixture.detectChanges();
    expect(fixture.componentInstance.erreur).toBeFalse();
    expect(fixture.componentInstance.form.value.delaiJoursOuvres).toBe(4);
  });
});
