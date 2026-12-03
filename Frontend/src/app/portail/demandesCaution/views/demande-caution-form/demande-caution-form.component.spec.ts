import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { ActivatedRoute, convertToParamMap, provideRouter, Router } from '@angular/router';
import { MessageService } from 'primeng/api';
import { of } from 'rxjs';
import { MarcheResponseDTO } from '../../../Marches/dtos/marche-response.dto';
import { DemandeCautionService } from '../../services/demande-caution.service';
import { DemandeCautionFormComponent } from './demande-caution-form.component';

const marche = { id: 12, numero: 'M-2026-01', nom: 'Marché du marché', montant: 5000000, maitreDouvrage: 'DPETL Marché', actif: true } as MarcheResponseDTO;

describe('DemandeCautionFormComponent — champs repris du marché (GBAN-59)', () => {
  const creer = (service: Partial<DemandeCautionService> = {}) => {
    TestBed.configureTestingModule({
      imports: [DemandeCautionFormComponent],
      providers: [
        provideRouter([]), provideHttpClient(), provideHttpClientTesting(), MessageService,
        { provide: DemandeCautionService, useValue: service },
        { provide: ActivatedRoute, useValue: { snapshot: { paramMap: convertToParamMap({}) } } },
      ],
    });
    const fixture = TestBed.createComponent(DemandeCautionFormComponent);
    fixture.componentInstance.form.controls.typeCaution.setValue('DEFINITIVE');
    fixture.componentInstance.typeCautionChange();
    fixture.detectChanges();
    return fixture;
  };

  it('le marché choisi préremplit numéro, nom, montant et maître d’ouvrage, qui restent affichés et modifiables', () => {
    const fixture = creer();
    fixture.componentInstance.marcheChange(marche);
    fixture.detectChanges();

    const c = fixture.componentInstance.form.controls;
    expect(c.referenceContexte.value).toBe('M-2026-01');
    expect(c.nomMarche.value).toBe('Marché du marché');
    expect(c.montantMarche.value).toBe(5000000);
    expect(c.maitreOuvrage.value).toBe('DPETL Marché');
    [c.referenceContexte, c.nomMarche, c.montantMarche, c.maitreOuvrage].forEach(controle => expect(controle.enabled).toBeTrue());

    const hote = fixture.nativeElement as HTMLElement;
    ['referenceContexte', 'nomMarche', 'montantMarche', 'maitreOuvrage'].forEach(nom => {
      const champ = hote.querySelector(`[formControlName="${nom}"]`) as HTMLInputElement;
      expect(champ).withContext(nom).not.toBeNull();
      expect(champ.readOnly).withContext(nom).toBeFalse();
      expect(champ.type).withContext(nom).not.toBe('hidden');
    });
  });

  it('une valeur modifiée est celle de la demande, avec le lien vers le marché', () => {
    const creerDemande = jasmine.createSpy('creer').and.returnValue(of({ id: 1 }));
    const fixture = creer({ creer: creerDemande } as Partial<DemandeCautionService>);
    const f = fixture.componentInstance;
    f.marcheChange(marche);
    f.form.patchValue({ nomMarche: 'Nom corrigé pour la demande', villeExecution: 'Meknès', montantCaution: 1000,
      dateSouhaitee: new Date(Date.now() + 5 * 86400000).toISOString().slice(0, 10), modeleCaution: 'STANDARD', modeDepot: 'PHYSIQUE' });
    f.deposer();

    expect(creerDemande).toHaveBeenCalledTimes(1);
    const dto = creerDemande.calls.mostRecent().args[0];
    expect(dto.nomMarche).toBe('Nom corrigé pour la demande');
    expect(dto.referenceContexte).toBe('M-2026-01');
    expect(dto.marcheId).toBe(12);
  });
});

describe('DemandeCautionFormComponent — mode de dépôt (GBAN-73)', () => {
  const creer = (service: Partial<DemandeCautionService> = {}) => {
    TestBed.configureTestingModule({
      imports: [DemandeCautionFormComponent],
      providers: [
        provideRouter([]), provideHttpClient(), provideHttpClientTesting(), MessageService,
        { provide: DemandeCautionService, useValue: service },
        { provide: ActivatedRoute, useValue: { snapshot: { paramMap: convertToParamMap({}) } } },
      ],
    });
    const fixture = TestBed.createComponent(DemandeCautionFormComponent);
    const f = fixture.componentInstance;
    f.form.patchValue({ referenceContexte: 'AO-1', nomMarche: 'Objet', montantMarche: 100000, villeExecution: 'Rabat',
      maitreOuvrage: 'DPETL', dateOuverture: new Date(Date.now() + 9 * 86400000).toISOString().slice(0, 10),
      montantCaution: 1000, dateSouhaitee: new Date(Date.now() + 5 * 86400000).toISOString().slice(0, 10), modeleCaution: 'STANDARD' });
    f.etape = 2;
    fixture.detectChanges();
    return fixture;
  };

  it('aucun mode n’est choisi par défaut : la demande n’est pas envoyée et un message le signale', () => {
    const creerDemande = jasmine.createSpy('creer').and.returnValue(of({ id: 1 }));
    const fixture = creer({ creer: creerDemande } as Partial<DemandeCautionService>);
    expect(fixture.componentInstance.form.controls.modeDepot.value).toBeNull();
    fixture.componentInstance.deposer();
    fixture.detectChanges();
    expect(creerDemande).not.toHaveBeenCalled();
    expect((fixture.nativeElement as HTMLElement).textContent).toContain('Choisissez le mode de dépôt de cette demande.');
  });

  it('les deux modes sont proposés en boutons radio et le mode choisi part avec la demande', () => {
    const creerDemande = jasmine.createSpy('creer').and.returnValue(of({ id: 1 }));
    const fixture = creer({ creer: creerDemande } as Partial<DemandeCautionService>);
    const radios = (fixture.nativeElement as HTMLElement).querySelectorAll('input[type="radio"][formControlName="modeDepot"]') as NodeListOf<HTMLInputElement>;
    expect(radios.length).toBe(2);
    expect((fixture.nativeElement as HTMLElement).textContent).toContain('portail des marchés publics');
    radios[0].click();
    fixture.detectChanges();
    fixture.componentInstance.deposer();
    expect(creerDemande).toHaveBeenCalledTimes(1);
    expect(creerDemande.calls.mostRecent().args[0].modeDepot).toBe('ELECTRONIQUE');
  });
});

describe('DemandeCautionFormComponent — date souhaitée proposée par le serveur (GBAN-80)', () => {
  const creer = (service: Partial<DemandeCautionService>) => {
    TestBed.configureTestingModule({
      imports: [DemandeCautionFormComponent],
      providers: [
        provideRouter([]), provideHttpClient(), provideHttpClientTesting(), MessageService,
        { provide: DemandeCautionService, useValue: service },
        { provide: ActivatedRoute, useValue: { snapshot: { paramMap: convertToParamMap({}) } } },
      ],
    });
    const fixture = TestBed.createComponent(DemandeCautionFormComponent);
    fixture.componentInstance.etape = 2;
    fixture.detectChanges();
    return fixture;
  };

  it('la date d’ouverture saisie, le serveur propose la date souhaitée et la règle s’affiche', () => {
    const proposer = jasmine.createSpy('proposerDateSouhaitee')
      .and.returnValue(of({ dateSouhaitee: '2026-12-03', urgente: false, delaiJoursOuvres: 3 }));
    const fixture = creer({ proposerDateSouhaitee: proposer } as Partial<DemandeCautionService>);
    const f = fixture.componentInstance;
    f.form.controls.dateOuverture.setValue('2026-12-08');
    f.dateOuvertureChange();
    fixture.detectChanges();
    expect(proposer).toHaveBeenCalledOnceWith('2026-12-08');
    expect(f.form.controls.dateSouhaitee.value).toBe('2026-12-03');
    expect((fixture.nativeElement as HTMLElement).textContent).toContain('Proposée 3 jours ouvrés avant l’ouverture ; modifiable.');
  });

  it('délai impossible : la demande est signalée urgente', () => {
    const proposer = jasmine.createSpy('proposerDateSouhaitee')
      .and.returnValue(of({ dateSouhaitee: '2026-11-27', urgente: true, delaiJoursOuvres: 3 }));
    const fixture = creer({ proposerDateSouhaitee: proposer } as Partial<DemandeCautionService>);
    fixture.componentInstance.form.controls.dateOuverture.setValue('2026-11-30');
    fixture.componentInstance.dateOuvertureChange();
    fixture.detectChanges();
    expect((fixture.nativeElement as HTMLElement).textContent).toContain('Délai de 3 jours ouvrés impossible : demande urgente.');
  });

  it('une date saisie par l’utilisateur n’est pas remplacée', () => {
    const proposer = jasmine.createSpy('proposerDateSouhaitee');
    const fixture = creer({ proposerDateSouhaitee: proposer } as Partial<DemandeCautionService>);
    const souhaitee = fixture.componentInstance.form.controls.dateSouhaitee;
    souhaitee.setValue('2026-12-01');
    souhaitee.markAsDirty();
    fixture.componentInstance.form.controls.dateOuverture.setValue('2026-12-08');
    fixture.componentInstance.dateOuvertureChange();
    expect(proposer).not.toHaveBeenCalled();
    expect(souhaitee.value).toBe('2026-12-01');
  });

  it('une date souhaitée le jour de l’ouverture ou après est refusée', () => {
    const fixture = creer({ proposerDateSouhaitee: () => of({ dateSouhaitee: '2099-01-01', urgente: false, delaiJoursOuvres: 3, compteARebours: { jours: 9, urgence: 'DANS_LES_DELAIS' as const } }) } as Partial<DemandeCautionService>);
    const c = fixture.componentInstance.form.controls;
    const ouverture = new Date(Date.now() + 9 * 86400000).toISOString().slice(0, 10);
    c.dateOuverture.setValue(ouverture);
    c.dateSouhaitee.setValue(ouverture);
    c.dateSouhaitee.markAsTouched();
    fixture.detectChanges();
    expect(c.dateSouhaitee.errors?.['apresOuverture']).toBeTrue();
    expect((fixture.nativeElement as HTMLElement).textContent).toContain('La date souhaitée doit être antérieure à la date d’ouverture.');
    c.dateSouhaitee.setValue(new Date(Date.now() + 5 * 86400000).toISOString().slice(0, 10));
    expect(c.dateSouhaitee.errors).toBeNull();
  });
});

describe('DemandeCautionFormComponent — caution diverse (fournisseur)', () => {
  const creer = (service: Partial<DemandeCautionService> = {}) => {
    TestBed.configureTestingModule({
      imports: [DemandeCautionFormComponent],
      providers: [
        provideRouter([]), provideHttpClient(), provideHttpClientTesting(), MessageService,
        { provide: DemandeCautionService, useValue: service },
        { provide: ActivatedRoute, useValue: { snapshot: { paramMap: convertToParamMap({}) } } },
      ],
    });
    const fixture = TestBed.createComponent(DemandeCautionFormComponent);
    fixture.componentInstance.form.controls.typeCaution.setValue('DIVERSE');
    fixture.componentInstance.typeCautionChange();
    fixture.detectChanges();
    return fixture;
  };

  it('fournisseur obligatoire, ni marché, ni montant du marché, ni date d’ouverture', () => {
    const fixture = creer();
    const f = fixture.componentInstance;
    const hote = fixture.nativeElement as HTMLElement;
    expect(f.contexte).toBe('FOURNISSEUR');
    expect(hote.textContent).toContain('Fournisseur concerné');
    expect(hote.querySelector('[formControlName="fournisseur"]')).not.toBeNull();
    expect(hote.querySelector('[formControlName="montantMarche"]')).toBeNull();
    expect(hote.querySelector('[formControlName="dateOuverture"]')).toBeNull();
    expect(hote.querySelector('app-select-marche')).toBeNull();
    expect(hote.textContent).toContain('Bénéficiaire');

    f.continuer();
    expect(f.etape).toBe(1);
    expect(f.form.controls.fournisseur.hasError('required')).toBeTrue();
    f.form.patchValue({ fournisseur: 'SOTRAMA', referenceContexte: 'FR-1', nomMarche: 'Fourniture', villeExecution: 'Rabat', maitreOuvrage: 'ONEE' });
    f.continuer();
    expect(f.etape).toBe(2);
  });

  it('envoie le fournisseur, sans montant du marché, puis revient à la liste', () => {
    const creerDemande = jasmine.createSpy('creer').and.returnValue(of({ id: 3 }));
    const fixture = creer({ creer: creerDemande } as Partial<DemandeCautionService>);
    const navigate = spyOn(TestBed.inject(Router), 'navigate').and.resolveTo(true);
    const f = fixture.componentInstance;
    f.form.patchValue({ fournisseur: '  SOTRAMA  ', referenceContexte: 'FR-1', nomMarche: 'Fourniture', villeExecution: 'Rabat',
      maitreOuvrage: 'ONEE', montantCaution: 1000, dateSouhaitee: new Date(Date.now() + 5 * 86400000).toISOString().slice(0, 10),
      modeleCaution: 'STANDARD', modeDepot: 'PHYSIQUE' });
    f.deposer();
    const dto = creerDemande.calls.mostRecent().args[0];
    expect(dto.typeCaution).toBe('DIVERSE');
    expect(dto.fournisseur).toBe('SOTRAMA');
    expect(dto.montantMarche).toBeNull();
    expect(dto.marcheId).toBeNull();
    expect(dto.dateOuverture).toBeNull();
    expect(navigate).toHaveBeenCalledWith(['/portail/demandes-caution']);
  });

  it('repasser à une autre nature retire le fournisseur', () => {
    const f = creer().componentInstance;
    f.form.controls.fournisseur.setValue('SOTRAMA');
    f.form.controls.typeCaution.setValue('PROVISOIRE');
    f.typeCautionChange();
    expect(f.form.controls.fournisseur.value).toBe('');
    expect(f.form.controls.montantMarche.hasError('required')).toBeTrue();
  });
});
