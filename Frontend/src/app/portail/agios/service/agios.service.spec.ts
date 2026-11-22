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

  it("l'export PDF appelle /export/pdf avec les filtres de l'écran", () => {
    service.exportAgiosPdf({ banqueId: 3, status: 'PAYE' } as never).subscribe();

    const req = http.expectOne(r => r.url.endsWith('/export/pdf'));
    expect(req.request.params.get('banqueId')).toBe('3');
    expect(req.request.params.get('status')).toBe('PAYE');
    expect(req.request.responseType).toBe('blob');
    req.flush(new Blob());
  });

  it("l'export Excel appelle /export/excel avec les mêmes filtres", () => {
    service.exportAgiosExcel({ banqueId: 3, libelle: 'T4' } as never).subscribe();

    const req = http.expectOne(r => r.url.endsWith('/export/excel'));
    expect(req.request.params.get('banqueId')).toBe('3');
    expect(req.request.params.get('libelle')).toBe('T4');
    expect(req.request.responseType).toBe('blob');
    req.flush(new Blob());
  });
});
