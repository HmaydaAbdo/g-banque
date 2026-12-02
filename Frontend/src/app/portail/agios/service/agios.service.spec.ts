import { TestBed } from '@angular/core/testing';
import { HttpTestingController } from '@angular/common/http/testing';

import { AgiosService } from './agios.service';
import { testProviders } from '../../../../testing/test-providers';

describe('AgiosService — exports de la liste', () => {
  let service: AgiosService;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: [...testProviders] });
    service = TestBed.inject(AgiosService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it("l'export PDF appelle /export/pdf avec les filtres de l'écran et les colonnes choisies", () => {
    service.exporter({ banqueId: 3, status: 'PAYE' } as never, 'pdf', ['libelle', 'statut']).subscribe();

    const req = http.expectOne(r => r.url.endsWith('/export/pdf'));
    expect(req.request.params.get('banqueId')).toBe('3');
    expect(req.request.params.get('status')).toBe('PAYE');
    expect(req.request.params.getAll('colonnes')).toEqual(['libelle', 'statut']);
    expect(req.request.responseType).toBe('blob');
    req.flush(new Blob());
  });

  it("l'export Excel appelle /export/excel avec les mêmes filtres", () => {
    service.exporter({ banqueId: 3, libelle: 'T4' } as never, 'excel', ['montantFacture']).subscribe();

    const req = http.expectOne(r => r.url.endsWith('/export/excel'));
    expect(req.request.params.get('banqueId')).toBe('3');
    expect(req.request.params.get('libelle')).toBe('T4');
    expect(req.request.responseType).toBe('blob');
    req.flush(new Blob());
  });
});

describe('AgiosService — compléments', () => {
  it("l'ajout d'un complément envoie la saisie à /agios/{id}/complements", () => {
    TestBed.configureTestingModule({ providers: [...testProviders] });
    const service = TestBed.inject(AgiosService);
    const http = TestBed.inject(HttpTestingController);

    const saisie = { libelle: 'Complément', observation: 'Revérification', montantFacture: 10, dateEmission: '2026-11-20' };
    service.creerComplement(5, saisie).subscribe();

    const req = http.expectOne(r => r.method === 'POST' && r.url.endsWith('/agios/5/complements'));
    expect(req.request.body).toEqual(saisie);
    req.flush({});
    http.verify();
  });

  it("la lecture des compléments appelle GET /agios/{id}/complements", () => {
    TestBed.configureTestingModule({ providers: [...testProviders] });
    const service = TestBed.inject(AgiosService);
    const http = TestBed.inject(HttpTestingController);

    service.getComplements(5).subscribe(r => expect(r.length).toBe(1));

    http.expectOne(r => r.method === 'GET' && r.url.endsWith('/agios/5/complements')).flush([{ id: 9 }]);
    http.verify();
  });
});
