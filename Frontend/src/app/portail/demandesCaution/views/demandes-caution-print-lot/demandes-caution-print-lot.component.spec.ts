import { TestBed } from '@angular/core/testing';
import { ActivatedRoute, convertToParamMap } from '@angular/router';
import { of, throwError } from 'rxjs';
import { DemandeCautionResponseDto } from '../../dtos/demande-caution-create.dto';
import { DemandeCautionService } from '../../services/demande-caution.service';
import { DemandesCautionPrintLotComponent } from './demandes-caution-print-lot.component';

function demande(id: number): DemandeCautionResponseDto {
  return { id, contexte: 'APPEL_OFFRES', statut: 'A_SIGNER_DT', creePar: 'x', createdAt: '2026-11-23T10:00:00', marcheId: null, modeleCaution: 'STANDARD', exempleNomFichier: null,
    typeCaution: 'PROVISOIRE', referenceContexte: `AO ${id}`, nomMarche: `Objet ${id}`, montantMarche: 1000, villeExecution: 'Rabat', maitreOuvrage: 'MO', montantCaution: 100 * id, dateSouhaitee: '2026-12-01', dateOuverture: '2026-12-05' } as DemandeCautionResponseDto;
}

describe('DemandesCautionPrintLotComponent', () => {
  let service: jasmine.SpyObj<DemandeCautionService>;
  const creer = (ids: string | null) => {
    TestBed.configureTestingModule({
      imports: [DemandesCautionPrintLotComponent],
      providers: [
        { provide: DemandeCautionService, useValue: service },
        { provide: ActivatedRoute, useValue: { snapshot: { queryParamMap: convertToParamMap(ids === null ? {} : { ids }) } } },
      ],
    });
    const fixture = TestBed.createComponent(DemandesCautionPrintLotComponent);
    fixture.detectChanges();
    return fixture;
  };

  beforeEach(() => { service = jasmine.createSpyObj<DemandeCautionService>('DemandeCautionService', ['consulter']); });

  it('regroupe les demandes dans un seul document, sans doublon, avec le total', () => {
    service.consulter.and.callFake(id => of(demande(id)));
    const fixture = creer('1,2,2,3');
    expect(service.consulter).toHaveBeenCalledTimes(3);
    expect(fixture.nativeElement.querySelectorAll('article.document').length).toBe(1);
    expect(fixture.nativeElement.querySelectorAll('tbody tr').length).toBe(3);
    expect(fixture.nativeElement.textContent).toContain('3 demandes dans le document');
    expect(fixture.componentInstance.total).toBe(600);
  });

  it('porte une colonne banque par caution et un seul bloc de signature DT et DF', () => {
    service.consulter.and.callFake(id => of(demande(id)));
    const fixture = creer('1,2');
    const texte = fixture.nativeElement.textContent as string;
    expect(fixture.nativeElement.querySelectorAll('tbody td.banque').length).toBe(2);
    expect(texte.match(/Direction technique \(DT\)/g)?.length).toBe(1);
    expect(texte.match(/Direction financière \(DF\)/g)?.length).toBe(1);
  });

  it('refuse un lot vide ou trop grand', () => {
    expect(creer(null).componentInstance.erreur).toContain('Aucune demande');
    TestBed.resetTestingModule();
    const trop = Array.from({ length: 51 }, (_, i) => i + 1).join(',');
    expect(creer(trop).componentInstance.erreur).toContain('Au plus 50');
    expect(service.consulter).not.toHaveBeenCalled();
  });

  it('signale une demande introuvable', () => {
    service.consulter.and.returnValue(throwError(() => new Error('404')));
    expect(creer('9').componentInstance.erreur).toContain('Impossible de charger');
  });
});
