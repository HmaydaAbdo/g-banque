import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { NoopAnimationsModule } from '@angular/platform-browser/animations';
import { MessageService } from 'primeng/api';
import { of, throwError } from 'rxjs';
import { AuthService } from '../../../../auth/services/auth.service';
import { ModeleStandardCautionService } from '../../services/modele-standard-caution.service';
import { ModelesStandardsListComponent } from './modeles-standards-list.component';

const MODELE = { id: 9, banqueId: 2, banqueNom: 'AWB', nomFichier: 'modele-awb.docx', createdAt: '2026-11-20T09:00:00' };

describe('ModelesStandardsListComponent (onglet Modèles standards, GBAN-83)', () => {
  let service: jasmine.SpyObj<ModeleStandardCautionService>;

  const creer = (admin: boolean, reponse = of([MODELE] as any[])) => {
    service = jasmine.createSpyObj<ModeleStandardCautionService>('ModeleStandardCautionService', ['lister', 'telecharger', 'supprimer']);
    service.lister.and.returnValue(reponse);
    TestBed.configureTestingModule({
      imports: [ModelesStandardsListComponent, NoopAnimationsModule],
      providers: [
        provideRouter([]),
        { provide: ModeleStandardCautionService, useValue: service },
        { provide: AuthService, useValue: { isSystemAdmin: () => admin } },
        { provide: MessageService, useValue: jasmine.createSpyObj('MessageService', ['add']) },
      ],
    });
    const fixture = TestBed.createComponent(ModelesStandardsListComponent);
    fixture.detectChanges();
    return fixture.nativeElement as HTMLElement;
  };

  it('Finance ou Marchés : ajout et modification, pas de suppression', () => {
    const hote = creer(false);
    expect(hote.textContent).toContain('modele-awb.docx');
    expect(hote.querySelector('a[href="/portail/demandes-caution/modeles-standards/nouveau"]')).not.toBeNull();
    expect(hote.querySelector('a[href="/portail/demandes-caution/modeles-standards/modifier/9"]')).not.toBeNull();
    expect(hote.querySelector('[aria-label^="Supprimer"]')).toBeNull();
  });

  it('administrateur : bouton de suppression', () => {
    expect(creer(true).querySelector('[aria-label="Supprimer le modèle de AWB"]')).not.toBeNull();
  });

  it('liste vide puis erreur : messages affichés', () => {
    expect(creer(false, of([])).textContent).toContain('Aucun modèle standard enregistré');
    TestBed.resetTestingModule();
    expect(creer(false, throwError(() => new Error('réseau'))).textContent).toContain('Les modèles standards n’ont pas pu être chargés.');
  });
});
