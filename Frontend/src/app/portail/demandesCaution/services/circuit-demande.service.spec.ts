import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { CircuitDemandeService } from './circuit-demande.service';

describe('CircuitDemandeService', () => {
  let service: CircuitDemandeService;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    service = TestBed.inject(CircuitDemandeService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('telechargerDocument : demande le PDF des demandes cochées au serveur et l’enregistre, sans rien créer', () => {
    const enregistres: string[] = [];
    spyOn(HTMLAnchorElement.prototype, 'click').and.callFake(function (this: HTMLAnchorElement) { enregistres.push(this.download); });

    service.telechargerDocument([4, 5]).subscribe();
    const plusieurs = http.expectOne(req => req.method === 'POST' && req.url.endsWith('demandes-caution/document'));
    expect(plusieurs.request.body).toEqual({ demandeIds: [4, 5] });
    expect(plusieurs.request.responseType).toBe('blob');
    plusieurs.flush(new Blob(['%PDF-'], { type: 'application/pdf' }));

    service.telechargerDocument([7]).subscribe();
    http.expectOne(req => req.url.endsWith('demandes-caution/document')).flush(new Blob(['%PDF-']));

    expect(enregistres).toEqual(['demandes-caution-2.pdf', 'demande-caution-DC-7.pdf']);
  });

  it('validations et refus : chaque direction a son adresse, le motif accompagne le refus', () => {
    service.validerParDt([1, 2]).subscribe();
    expect(http.expectOne(req => req.url.endsWith('validation-dt')).request.body).toEqual({ demandeIds: [1, 2] });
    service.refuserParDt([3], 'Hors budget').subscribe();
    expect(http.expectOne(req => req.url.endsWith('refus-dt')).request.body).toEqual({ demandeIds: [3], motif: 'Hors budget' });
    service.validerParDaf([{ demandeId: 1, banqueId: 9 }]).subscribe();
    expect(http.expectOne(req => req.url.endsWith('validation-daf')).request.body).toEqual({ affectations: [{ demandeId: 1, banqueId: 9 }] });
    service.refuserParDaf([2], 'Plafond').subscribe();
    expect(http.expectOne(req => req.url.endsWith('refus-daf')).request.body).toEqual({ demandeIds: [2], motif: 'Plafond' });
    service.apercuCourrier(4).subscribe();
    http.expectOne(req => req.method === 'GET' && req.url.endsWith('demandes-caution/4/courrier'));
  });
});
