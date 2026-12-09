import { TestBed } from '@angular/core/testing';
import { NoopAnimationsModule } from '@angular/platform-browser/animations';
import { MessageService } from 'primeng/api';
import { of, throwError } from 'rxjs';
import { AuthService } from '../../../../auth/services/auth.service';
import { ParametresCautionService } from '../../service/parametres-caution.service';
import { BanqueService } from '../../../comptes-bancaire/services/BanqueService';
import { ADRESSES_EMAIL, OngletCourrierCautionComponent } from './onglet-courrier-caution.component';

const BANQUES = [
  { banqueId: 2, nom: 'AWB', emailsCourrier: 'caution@awb.ma', demandeManuscrite: false },
  { banqueId: 3, nom: 'BP', emailsCourrier: null, demandeManuscrite: true },
];

describe('OngletCourrierCautionComponent (GBAN-83)', () => {
  let parametres: jasmine.SpyObj<ParametresCautionService>;
  let banques: jasmine.SpyObj<BanqueService>;

  const creer = (profil: 'admin' | 'finance' | 'marches', echec = false) => {
    parametres = jasmine.createSpyObj<ParametresCautionService>('ParametresCautionService', ['getCourrier', 'modifierCourrier']);
    parametres.getCourrier.and.returnValue(of({ copies: 'secretariat@staport.ma', dateModification: '2026-11-30T10:00:00Z' }));
    parametres.modifierCourrier.and.callFake(dto => of({ copies: dto.copies, dateModification: '2026-11-30T11:00:00Z' }));
    banques = jasmine.createSpyObj<BanqueService>('BanqueService', ['listerEmailsCourrier', 'modifierEmailsCourrier', 'modifierDemandeManuscrite']);
    banques.listerEmailsCourrier.and.returnValue(echec ? throwError(() => new Error('réseau')) : of(BANQUES));
    banques.modifierEmailsCourrier.and.callFake((id, emails) => of({ banqueId: id, nom: 'BP', emailsCourrier: emails || null, demandeManuscrite: true }));
    banques.modifierDemandeManuscrite.and.callFake((id, actif) => of({ banqueId: id, nom: 'AWB', emailsCourrier: 'caution@awb.ma', demandeManuscrite: actif }));
    TestBed.configureTestingModule({
      imports: [OngletCourrierCautionComponent, NoopAnimationsModule],
      providers: [
        { provide: ParametresCautionService, useValue: parametres },
        { provide: BanqueService, useValue: banques },
        { provide: AuthService, useValue: { isSystemAdmin: () => profil === 'admin', belongsToDepartment: (d: string) => d === 'Finance' && profil === 'finance' } },
        { provide: MessageService, useValue: jasmine.createSpyObj('MessageService', ['add']) },
      ],
    });
    const fixture = TestBed.createComponent(OngletCourrierCautionComponent);
    fixture.detectChanges();
    return fixture;
  };

  it('administrateur : adresses en copie enregistrées sans espaces superflus ; adresse invalide refusée', () => {
    const c = creer('admin').componentInstance;
    expect(c.copiesForm.value.copies).toBe('secretariat@staport.ma');
    c.copiesForm.setValue({ copies: 'pas-une-adresse' });
    c.enregistrerCopies();
    expect(parametres.modifierCourrier).not.toHaveBeenCalled();
    c.copiesForm.setValue({ copies: ' secretariat@staport.ma ; finance@staport.ma ' });
    c.enregistrerCopies();
    expect(parametres.modifierCourrier).toHaveBeenCalledOnceWith({ copies: 'secretariat@staport.ma ; finance@staport.ma' });
    expect(ADRESSES_EMAIL.test('a@b.ma, c@d.ma')).toBeTrue();
    expect(ADRESSES_EMAIL.test('')).toBeTrue();
    expect(ADRESSES_EMAIL.test('a@b')).toBeFalse();
  });

  it('Finance : modifie les adresses d’une banque, pas les adresses en copie', () => {
    const fixture = creer('finance');
    const c = fixture.componentInstance;
    const hote = fixture.nativeElement as HTMLElement;
    expect(c.peutModifierBanques).toBeTrue();
    expect(hote.querySelector('#copies')).toBeNull();
    expect(hote.textContent).toContain('—'); // BP sans adresse

    c.ouvrirBanque(BANQUES[1]);
    c.banqueForm.setValue({ emailsCourrier: 'caution@bp.ma, agence@bp' });
    c.enregistrerBanque();
    expect(banques.modifierEmailsCourrier).not.toHaveBeenCalled();
    c.banqueForm.setValue({ emailsCourrier: ' caution@bp.ma ' });
    c.enregistrerBanque();
    expect(banques.modifierEmailsCourrier).toHaveBeenCalledOnceWith(3, 'caution@bp.ma');
    expect(c.banques[1].emailsCourrier).toBe('caution@bp.ma');
    expect(c.dialogueVisible).toBeFalse();
  });

  it('Marchés : tout en lecture seule', () => {
    const hote = creer('marches').nativeElement as HTMLElement;
    expect(hote.querySelector('input')).toBeNull();
    expect(hote.querySelector('[aria-label^="Modifier les adresses"]')).toBeNull();
    expect(hote.textContent).toContain('secretariat@staport.ma');
    expect(hote.textContent).toContain('caution@awb.ma');
  });

  it('demande remplie à la main (GBAN-96) : réglée par l’administrateur seul, les autres la lisent', () => {
    const admin = creer('admin');
    admin.componentInstance.basculerManuscrite(BANQUES[0], true);
    expect(banques.modifierDemandeManuscrite).toHaveBeenCalledOnceWith(2, true);
    expect(admin.componentInstance.banques[0].demandeManuscrite).toBeTrue();
    expect((admin.nativeElement as HTMLElement).querySelectorAll('p-inputswitch').length).toBe(2);
    TestBed.resetTestingModule();

    const finance = creer('finance');
    const hote = finance.nativeElement as HTMLElement;
    expect(hote.querySelectorAll('p-inputswitch').length).toBe(0);
    expect(hote.textContent).toContain('Demande remplie à la main');
    expect(hote.textContent).toContain('Oui');
  });

  it('échec du chargement des banques : message et Réessayer', () => {
    const fixture = creer('admin', true);
    const hote = fixture.nativeElement as HTMLElement;
    expect(hote.textContent).toContain('Les banques n’ont pas pu être chargées.');
    banques.listerEmailsCourrier.and.returnValue(of(BANQUES));
    (hote.querySelector('[role="alert"] button') as HTMLButtonElement).click();
    fixture.detectChanges();
    expect(fixture.componentInstance.banques.length).toBe(2);
  });
});
