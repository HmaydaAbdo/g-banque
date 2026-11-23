import { ComponentFixture, TestBed } from '@angular/core/testing';
import { HttpTestingController } from '@angular/common/http/testing';
import { Router } from '@angular/router';

import { AgiosListComponent } from './agios-list.component';
import { AgiosResponseDto } from '../../dtos/AgiosResponseDto';
import { Status } from '../../../prefinancements/enums/Status';
import { testProviders } from '../../../../../testing/test-providers';

describe('AgiosListComponent — compléments regroupés sous leur agios (GBAN-25)', () => {
  let fixture: ComponentFixture<AgiosListComponent>;
  let component: AgiosListComponent;
  let http: HttpTestingController;

  const agios = (id: number, surcharge: Partial<AgiosResponseDto> = {}): AgiosResponseDto => ({
    id, libelle: `Agios ${id}`, observation: 'obs', banqueId: 1, banqueNom: 'AWB', dateEmission: '2026-09-30',
    dateValeur: '2026-10-05', dateOperation: '2026-10-05', status: 'PAYE', typeAgios: 'FACILITE_CAISSE',
    periodicite: 'TRIMESTRIEL', periodeNumero: 3, annee: 2026, montantFacture: 1000, montantCalcule: 900,
    montantCalculeHt: null, lcnId: null, prefinancementId: null, individuel: false, agiosPrincipalId: null,
    montantComplements: null, tauxAnnuel: null, tauxTvaCalcul: null, ecart: 100, natureEcart: 'RECLAMATION',
    ...surcharge,
  } as AgiosResponseDto);

  const complement = (id: number, principalId: number): AgiosResponseDto =>
    agios(id, { agiosPrincipalId: principalId, status: 'PREVU', montantCalcule: null, montantFacture: 250, ecart: null } as never);

  const page = (lignes: AgiosResponseDto[]) =>
    ({ content: lignes, page: { size: 10, number: 0, totalElements: lignes.length, totalPages: 1 } });

  /** Répond à la recherche d'agios de l'écran et neutralise les autres appels (liste des banques). */
  const chargerLaListe = (lignes: AgiosResponseDto[]) => {
    http.match(r => r.method === 'POST' && r.url.endsWith('agios/search')).forEach(req => req.flush(page(lignes)));
    http.match(r => !r.url.includes('agios')).forEach(req => req.flush(page([])));
    fixture.detectChanges();
  };

  const repondreComplements = (principalId: number, lignes: AgiosResponseDto[]) => {
    http.expectOne(r => r.method === 'GET' && r.url.endsWith(`agios/${principalId}/complements`)).flush(lignes);
    fixture.detectChanges();
  };

  const lignesDeLaTable = (): number => fixture.nativeElement.querySelectorAll('tbody tr').length;

  beforeEach(() => {
    TestBed.configureTestingModule({ imports: [AgiosListComponent], providers: [...testProviders] });
    fixture = TestBed.createComponent(AgiosListComponent);
    component = fixture.componentInstance;
    http = TestBed.inject(HttpTestingController);
    fixture.detectChanges();
  });

  afterEach(() => {
    http.match(() => true).forEach(req => req.flush(page([])));
    http.verify();
  });

  it('propose le complément sur un agios calculé payé, jamais sur un agios prévu, un complément ou une saisie manuelle', () => {
    expect(component.peutAjouterComplement(agios(1))).toBeTrue();
    expect(component.peutAjouterComplement(agios(2, { status: 'PREVU' } as never))).toBeFalse();
    expect(component.peutAjouterComplement(agios(3, { agiosPrincipalId: 1 }))).toBeFalse();
    expect(component.peutAjouterComplement(agios(4, { typeAgios: null, montantCalcule: null }))).toBeFalse();
  });

  it('affiche une seule action « Ajouter un complément » par ligne éligible, plus le bouton d\'en-tête', () => {
    chargerLaListe([agios(1), agios(2, { status: 'PREVU' } as never)]);

    expect(fixture.nativeElement.querySelectorAll('tbody span.pi-plus-circle').length).toBe(1);
    expect(fixture.nativeElement.textContent).toContain('Ajouter un complément');
  });

  it('le crayon est désactivé sur un agios payé et actif sur un agios à payer', () => {
    chargerLaListe([agios(1), agios(2, { status: 'PREVU' } as never)]);

    const crayons = [...fixture.nativeElement.querySelectorAll('tbody span.pi-pencil')]
      .map((icone: Element) => (icone.closest('button') as HTMLButtonElement).disabled);
    expect(crayons).toEqual([true, false]);
  });

  it('le bouton d\'en-tête ouvre la saisie sans principal, celui de la ligne avec le principal choisi', () => {
    const navigate = spyOn(TestBed.inject(Router), 'navigate').and.resolveTo(true);

    component.ajouterComplement();
    expect(navigate).toHaveBeenCalledWith(['/portail/agios/new'], {});

    component.ajouterComplement(agios(7));
    expect(navigate).toHaveBeenCalledWith(['/portail/agios/new'], { queryParams: { principalId: 7 } });
  });

  it('le libellé et l’observation n’apparaissent qu’au clic sur la ligne, pas au clic sur une action', () => {
    chargerLaListe([agios(1, { libelle: 'AGIOS LONG LIBELLE', observation: 'OBS LONGUE' })]);
    const el = fixture.nativeElement as HTMLElement;
    expect(el.textContent).not.toContain('AGIOS LONG LIBELLE');
    (el.querySelector('tbody tr td:last-child button') as HTMLElement | null)?.click();
    fixture.detectChanges();
    expect(el.textContent).not.toContain('AGIOS LONG LIBELLE');
    (el.querySelector('tbody tr') as HTMLElement).click();
    fixture.detectChanges();
    expect(el.textContent).toContain('AGIOS LONG LIBELLE');
    expect(el.textContent).toContain('OBS LONGUE');
    (el.querySelector('tbody tr') as HTMLElement).click();
    fixture.detectChanges();
    expect(el.textContent).not.toContain('AGIOS LONG LIBELLE');
  });

  it('le chevron n\'existe que pour un agios qui porte des compléments ; il déplie puis replie les compléments sous lui', () => {
    chargerLaListe([agios(1, { montantComplements: 250 }), agios(2)]);
    expect(fixture.nativeElement.querySelectorAll('tbody span.pi-chevron-right').length).toBe(1);
    expect(lignesDeLaTable()).toBe(2);

    component.basculerComplements(component.agios[0]);
    repondreComplements(1, [complement(9, 1)]);

    expect(lignesDeLaTable()).toBe(3);
    expect(fixture.nativeElement.querySelectorAll('tbody span.pi-chevron-down').length).toBe(1);
    expect(fixture.nativeElement.textContent).toContain('Complément de l\'agios 1');

    component.basculerComplements(component.agios[0]);
    fixture.detectChanges();
    expect(lignesDeLaTable()).toBe(2);
  });

  it('les compléments restent dépliés quand la liste se recharge, et sont oubliés quand leur principal sort de la page', () => {
    chargerLaListe([agios(1, { montantComplements: 250 })]);
    component.basculerComplements(component.agios[0]);
    repondreComplements(1, [complement(9, 1)]);

    component.loadAgios({ first: 0, rows: 10 });
    chargerLaListe([agios(1, { montantComplements: 250 })]);
    repondreComplements(1, [complement(9, 1), complement(10, 1)]);
    expect(component.complementsDe(1).length).toBe(2);

    component.loadAgios({ first: 0, rows: 10 });
    chargerLaListe([agios(5)]);
    expect(component.complementsOuverts.has(1)).toBeFalse();
  });

  it('le bouton Recalculer relance le calcul puis recharge la liste (GBAN-47)', () => {
    chargerLaListe([agios(1, { status: Status.PREVU })]);

    const bouton = Array.from(fixture.nativeElement.querySelectorAll('button') as NodeListOf<HTMLButtonElement>)
      .find(b => b.textContent?.includes('Recalculer'));
    expect(bouton).withContext('bouton Recalculer présent').toBeTruthy();

    bouton!.click();
    expect(component.recalculating).toBeTrue();
    http.expectOne(r => r.method === 'POST' && r.url.endsWith('agios/calcul/recalculer')).flush('Recalcul des agios terminé');

    expect(component.recalculating).toBeFalse();
    http.match(r => r.method === 'POST' && r.url.endsWith('agios/search')).forEach(req => req.flush(page([agios(1)])));
  });
});
