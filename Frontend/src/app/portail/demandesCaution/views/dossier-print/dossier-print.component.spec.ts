import { TestBed } from '@angular/core/testing';
import { ActivatedRoute, convertToParamMap, provideRouter } from '@angular/router';
import { of, throwError } from 'rxjs';
import { DemandeCautionResponseDto } from '../../dtos/demande-caution-create.dto';
import { DossierSignature } from '../../dtos/dossier-signature.dto';
import { DossierSignatureService } from '../../services/dossier-signature.service';
import { DossierPrintComponent } from './dossier-print.component';

function demande(id: number): DemandeCautionResponseDto {
  return { id, contexte: 'APPEL_OFFRES', statut: 'A_SIGNER_DT', creePar: 'x', createdAt: '2026-11-23T10:00:00', marcheId: null, modeleCaution: 'STANDARD', exempleNomFichier: null,
    dossierId: 7, banqueId: null, banqueNom: null,
    typeCaution: 'PROVISOIRE', referenceContexte: `AO ${id}`, nomMarche: `Objet ${id}`, montantMarche: 1000, villeExecution: 'Rabat', maitreOuvrage: 'MO', montantCaution: 100 * id, dateSouhaitee: '2026-12-01', dateOuverture: '2026-12-05' } as DemandeCautionResponseDto;
}

function dossier(ids: number[]): DossierSignature {
  const demandes = ids.map(demande);
  return { id: 7, statut: 'A_SIGNER_DT', creePar: 'x', createdAt: '2026-11-23T10:00:00', total: demandes.reduce((s, d) => s + d.montantCaution, 0), demandes, scanDt: null, scanSigne: null, envois: [] };
}

describe('DossierPrintComponent', () => {
  let service: jasmine.SpyObj<DossierSignatureService>;
  const creer = (id: string) => {
    TestBed.configureTestingModule({
      imports: [DossierPrintComponent],
      providers: [
        provideRouter([]),
        { provide: DossierSignatureService, useValue: service },
        { provide: ActivatedRoute, useValue: { snapshot: { paramMap: convertToParamMap({ id }) } } },
      ],
    });
    const fixture = TestBed.createComponent(DossierPrintComponent);
    fixture.detectChanges();
    return fixture;
  };

  beforeEach(() => { service = jasmine.createSpyObj<DossierSignatureService>('DossierSignatureService', ['consulter']); });

  it('plusieurs demandes : un seul document, une colonne banque par caution, un seul bloc de signature DT et DF', () => {
    service.consulter.and.returnValue(of(dossier([1, 2, 3])));
    const fixture = creer('7');
    const el = fixture.nativeElement as HTMLElement;
    expect(el.querySelectorAll('article.document').length).toBe(1);
    expect(el.querySelectorAll('tbody tr').length).toBe(3);
    expect(el.querySelectorAll('tbody td.banque').length).toBe(3);
    const texte = el.textContent as string;
    expect(texte.match(/Direction technique \(DT\)/g)?.length).toBe(1);
    expect(texte.match(/Direction financière \(DF\)/g)?.length).toBe(1);
    expect(texte).toContain('Document DS-7');
    expect(texte).toContain('3 demandes');
  });

  it('une seule demande : formulaire détaillé de la demande, rappel du document', () => {
    service.consulter.and.returnValue(of(dossier([4])));
    const el = creer('7').nativeElement as HTMLElement;
    expect(el.querySelector('app-demande-caution-document')).not.toBeNull();
    expect(el.querySelector('table')).toBeNull();
    expect(el.textContent).toContain('DS-7');
    expect(el.textContent).toContain('Banque émettrice');
  });

  it('signale un identifiant invalide ou un document introuvable', () => {
    expect(creer('abc').componentInstance.erreur).toContain('introuvable');
    TestBed.resetTestingModule();
    service.consulter.and.returnValue(throwError(() => new Error('404')));
    expect(creer('9').componentInstance.erreur).toContain('Impossible de charger');
  });
});
