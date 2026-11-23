import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { DossierSignatureService } from './dossier-signature.service';

describe('DossierSignatureService', () => {
  let service: DossierSignatureService;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [provideHttpClient(), provideHttpClientTesting()] });
    service = TestBed.inject(DossierSignatureService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('ouvrirEtTelecharger : ouvre le document, demande son PDF au serveur et l’enregistre sous demandes-caution-n.pdf', () => {
    const enregistres: string[] = [];
    spyOn(HTMLAnchorElement.prototype, 'click').and.callFake(function (this: HTMLAnchorElement) { enregistres.push(this.download); });
    let ouvert: number | null = null;

    service.ouvrirEtTelecharger([4, 5]).subscribe(dossier => ouvert = dossier.id);

    const ouverture = http.expectOne(req => req.method === 'POST' && req.url.endsWith('dossiers-signature'));
    expect(ouverture.request.body).toEqual({ demandeIds: [4, 5] });
    ouverture.flush({ id: 12 });

    const pdf = http.expectOne(req => req.method === 'GET' && req.url.endsWith('dossiers-signature/12/document'));
    expect(pdf.request.responseType).toBe('blob');
    pdf.flush(new Blob(['%PDF-'], { type: 'application/pdf' }));

    expect(ouvert as number | null).toBe(12);
    expect(enregistres).toEqual(['demandes-caution-12.pdf']);
  });
});
