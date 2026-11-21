import { TestBed } from '@angular/core/testing';
import { HttpTestingController } from '@angular/common/http/testing';

import { FraisArreteCompteConfigService } from './frais-arrete-compte-config.service';
import { testProviders } from '../../../../../testing/test-providers';

describe('FraisArreteCompteConfigService', () => {
  let service: FraisArreteCompteConfigService;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({ providers: testProviders });
    service = TestBed.inject(FraisArreteCompteConfigService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('liste les configurations sur frais-bancaires/arrete-compte-config', () => {
    service.findAll().subscribe(res => expect(res.length).toBe(1));
    const req = http.expectOne(r => r.url.endsWith('frais-bancaires/arrete-compte-config'));
    expect(req.request.method).toBe('GET');
    req.flush([{ id: 1, banqueId: 2, banqueNom: 'AWB', montant: 110 }]);
  });

  it('crée, modifie et supprime une configuration', () => {
    service.create({ banqueId: 2, montant: 110 }).subscribe();
    const post = http.expectOne(r => r.method === 'POST');
    expect(post.request.body).toEqual({ banqueId: 2, montant: 110 });
    post.flush({ id: 1, banqueId: 2, banqueNom: 'AWB', montant: 110 });

    service.update(1, { banqueId: 2, montant: 120 }).subscribe();
    const put = http.expectOne(r => r.method === 'PUT' && r.url.endsWith('frais-bancaires/arrete-compte-config/1'));
    put.flush({ id: 1, banqueId: 2, banqueNom: 'AWB', montant: 120 });

    service.delete(1).subscribe();
    http.expectOne(r => r.method === 'DELETE' && r.url.endsWith('frais-bancaires/arrete-compte-config/1')).flush(null);
  });

  it('rattrape la génération du trimestre demandé', () => {
    service.generer(2026, 4).subscribe(res => expect(res).toEqual({ generes: 2, dejaPresents: 0 }));
    const req = http.expectOne(r => r.method === 'POST' && r.url.endsWith('frais-bancaires/arrete-compte-config/generation'));
    expect(req.request.body).toEqual({ annee: 2026, trimestre: 4 });
    req.flush({ generes: 2, dejaPresents: 0 });
  });
});
