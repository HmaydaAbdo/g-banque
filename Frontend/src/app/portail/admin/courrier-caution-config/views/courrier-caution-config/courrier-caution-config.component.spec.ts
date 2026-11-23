import { TestBed } from '@angular/core/testing';
import { of } from 'rxjs';
import { CourrierCautionConfigService } from '../../services/courrier-caution-config.service';
import { ADRESSES_EMAIL, CourrierCautionConfigComponent } from './courrier-caution-config.component';

describe('CourrierCautionConfigComponent', () => {
  let service: jasmine.SpyObj<CourrierCautionConfigService>;

  const creer = () => {
    service = jasmine.createSpyObj<CourrierCautionConfigService>('CourrierCautionConfigService', ['getConfig', 'update']);
    service.getConfig.and.returnValue(of({ copies: 'secretariat@staport.ma', dateModification: '2026-11-23T10:00:00Z' }));
    service.update.and.callFake(dto => of({ copies: dto.copies, dateModification: '2026-11-23T11:00:00Z' }));
    TestBed.configureTestingModule({ imports: [CourrierCautionConfigComponent], providers: [{ provide: CourrierCautionConfigService, useValue: service }] });
    const fixture = TestBed.createComponent(CourrierCautionConfigComponent);
    fixture.detectChanges();
    return fixture;
  };

  it('affiche les copies enregistrées et enregistre les adresses saisies', () => {
    const fixture = creer();
    expect(fixture.componentInstance.form.value.copies).toBe('secretariat@staport.ma');
    fixture.componentInstance.form.setValue({ copies: ' secretariat@staport.ma ; finance@staport.ma ' });
    fixture.componentInstance.onSubmit();
    expect(service.update).toHaveBeenCalledOnceWith({ copies: 'secretariat@staport.ma ; finance@staport.ma' });
  });

  it('refuse une adresse invalide sans appeler le serveur', () => {
    const fixture = creer();
    fixture.componentInstance.form.setValue({ copies: 'pas-une-adresse' });
    fixture.componentInstance.onSubmit();
    expect(service.update).not.toHaveBeenCalled();
    expect(ADRESSES_EMAIL.test('a@b.ma, c@d.ma')).toBeTrue();
    expect(ADRESSES_EMAIL.test('')).toBeTrue();
    expect(ADRESSES_EMAIL.test('a@b')).toBeFalse();
  });
});
