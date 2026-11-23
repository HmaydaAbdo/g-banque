import { TestBed } from '@angular/core/testing';
import { ActivatedRoute, convertToParamMap, provideRouter } from '@angular/router';
import { MessageService } from 'primeng/api';
import { of } from 'rxjs';
import { AuthService } from '../../../../auth/services/auth.service';
import { DemandeCautionResponseDto } from '../../dtos/demande-caution-create.dto';
import { ApercuCourrier, DossierSignature, StatutDemande } from '../../dtos/dossier-signature.dto';
import { DossierSignatureService } from '../../services/dossier-signature.service';
import { DossierDetailComponent } from './dossier-detail.component';

function dossier(statut: StatutDemande, banqueId: number | null = null): DossierSignature {
  const d = { id: 1, statut, typeCaution: 'PROVISOIRE', referenceContexte: 'AO 1', nomMarche: 'Objet', montantCaution: 100, modeleCaution: 'STANDARD', dossierId: 7,
    banqueId, banqueNom: banqueId ? 'BP' : null } as DemandeCautionResponseDto;
  return { id: 7, statut, creePar: 'x', createdAt: '2026-11-23T10:00:00', total: 100, demandes: [d], scanDt: null, scanSigne: null, envois: [] };
}

describe('DossierDetailComponent', () => {
  const creer = (d: DossierSignature, authorities: string[]): string => {
    const service = jasmine.createSpyObj<DossierSignatureService>('DossierSignatureService', ['consulter']);
    service.consulter.and.returnValue(of(d));
    TestBed.resetTestingModule();
    TestBed.configureTestingModule({
      imports: [DossierDetailComponent],
      providers: [
        provideRouter([]), MessageService,
        { provide: DossierSignatureService, useValue: service },
        { provide: AuthService, useValue: {
          isSystemAdmin: () => authorities.includes('SYSTEM_ADMIN'),
          belongsToDepartment: (dep: string) => authorities.some(a => a.startsWith(`DEPT_${dep}:`)) } },
        { provide: ActivatedRoute, useValue: { snapshot: { paramMap: convertToParamMap({ id: '7' }) } } },
      ],
    });
    const fixture = TestBed.createComponent(DossierDetailComponent);
    fixture.detectChanges();
    return (fixture.nativeElement as HTMLElement).textContent as string;
  };

  it('À signer DT : Marchés peut déposer le scan, Finance non', () => {
    expect(creer(dossier('A_SIGNER_DT'), ['DEPT_MARCHES:MEMBER'])).toContain('Déposer le scan signé par la DT');
    const finance = creer(dossier('A_SIGNER_DT'), ['DEPT_Finance:MEMBER']);
    expect(finance).not.toContain('Déposer le scan signé par la DT');
    expect(finance).toContain('réservé au service Marchés');
  });

  it('À signer DAF : Finance saisit les banques ; le dépôt du document signé exige toutes les banques', () => {
    const sans = creer(dossier('A_SIGNER_DAF'), ['DEPT_Finance:DIRECTOR']);
    expect(sans).toContain('Saisir les banques');
    expect(sans).not.toContain('Déposer le scan signé DT + DAF');
    expect(sans).toContain('0 / 1 banque');
    const complet = creer(dossier('A_SIGNER_DAF', 3), ['DEPT_Finance:DIRECTOR']);
    expect(complet).toContain('Revoir les banques');
    expect(complet).toContain('Déposer le scan signé DT + DAF');
  });

  it('À récupérer par secrétariat : courriers par banque, réservés à Finance', () => {
    expect(creer(dossier('A_RECUPERER_SECRETARIAT', 3), ['DEPT_Finance:MEMBER'])).toContain('Préparer le courrier');
    const marches = creer(dossier('A_RECUPERER_SECRETARIAT', 3), ['DEPT_MARCHES:MEMBER']);
    expect(marches).not.toContain('Préparer le courrier');
    expect(marches).toContain('réservé au service Finance');
  });

  it('Télécharger le document : le PDF vient du serveur, sous le nom demandes-caution-n.pdf', () => {
    const service = jasmine.createSpyObj<DossierSignatureService>('DossierSignatureService', ['consulter', 'telechargerDocument']);
    service.consulter.and.returnValue(of(dossier('A_SIGNER_DT')));
    service.telechargerDocument.and.returnValue(of(new Blob(['%PDF-'], { type: 'application/pdf' })));
    TestBed.resetTestingModule();
    TestBed.configureTestingModule({
      imports: [DossierDetailComponent],
      providers: [provideRouter([]), MessageService, { provide: DossierSignatureService, useValue: service },
        { provide: AuthService, useValue: { isSystemAdmin: () => false, belongsToDepartment: () => true } },
        { provide: ActivatedRoute, useValue: { snapshot: { paramMap: convertToParamMap({ id: '7' }) } } }],
    });
    const fixture = TestBed.createComponent(DossierDetailComponent);
    fixture.detectChanges();
    const noms: string[] = [];
    spyOn(HTMLAnchorElement.prototype, 'click').and.callFake(function (this: HTMLAnchorElement) { noms.push(this.download); });
    const bouton = Array.from((fixture.nativeElement as HTMLElement).querySelectorAll('button')).find(b => b.textContent?.includes('Télécharger le PDF'));
    expect(bouton).toBeDefined();
    bouton!.click();
    expect(service.telechargerDocument).toHaveBeenCalledOnceWith(7);
    expect(noms).toEqual(['demandes-caution-7.pdf']);
  });

  it('courrier : un par caution, destinataires de la fiche banque et copies paramétrées préremplis', () => {
    const service = jasmine.createSpyObj<DossierSignatureService>('DossierSignatureService', ['consulter', 'apercuCourrier']);
    service.consulter.and.returnValue(of(dossier('A_RECUPERER_SECRETARIAT', 3)));
    const apercu: ApercuCourrier = { demandeId: 1, banqueId: 3, banqueNom: 'BP', objet: 'Objet', corpsHtml: '<p>x</p>', piecesJointes: ['signe.pdf', 'modele.pdf'],
      dejaEnvoye: false, destinatairesSuggeres: 'caution@bp.ma', copiesSuggerees: 'secretariat@staport.ma' };
    service.apercuCourrier.and.returnValue(of(apercu));
    TestBed.resetTestingModule();
    TestBed.configureTestingModule({
      imports: [DossierDetailComponent],
      providers: [provideRouter([]), MessageService, { provide: DossierSignatureService, useValue: service },
        { provide: AuthService, useValue: { isSystemAdmin: () => false, belongsToDepartment: (dep: string) => dep === 'Finance' } },
        { provide: ActivatedRoute, useValue: { snapshot: { paramMap: convertToParamMap({ id: '7' }) } } }],
    });
    const fixture = TestBed.createComponent(DossierDetailComponent);
    fixture.detectChanges();
    expect((fixture.nativeElement as HTMLElement).textContent).toContain('DC-1');
    fixture.componentInstance.preparerCourrier(1);
    expect(service.apercuCourrier).toHaveBeenCalledOnceWith(7, 1);
    expect(fixture.componentInstance.destinataires).toBe('caution@bp.ma');
    expect(fixture.componentInstance.copies).toBe('secretariat@staport.ma');
  });
});
