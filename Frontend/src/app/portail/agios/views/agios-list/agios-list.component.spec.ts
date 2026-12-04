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
    id, libelle: `Agios ${id}`, observation: 'obs', banqueId: 1, banqueNom: 'AWB', marcheId: null, marcheNumero: null, groupe: false, agiosGroupeId: null, dateEmission: '2026-09-30',
    dateValeur: '2026-10-05', dateOperation: '2026-10-05', status: 'PAYE', typeAgios: 'FACILITE_CAISSE',
    periodicite: 'TRIMESTRIEL', periodeNumero: 3, annee: 2026, montantFacture: 1000, montantCalcule: 900,
    montantCalculeHt: null, lcnId: null, prefinancementId: null, remboursementCreditSpotId: null, individuel: false, agiosPrincipalId: null,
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

  it('le crayon n’est affiché que sur un agios modifiable : absent si payé ou calculé automatiquement', () => {
    chargerLaListe([agios(1), agios(2, { status: 'PREVU' } as never), agios(3, { status: 'PREVU', individuel: true } as never)]);

    const lignes = Array.from((fixture.nativeElement as HTMLElement).querySelectorAll('tbody tr'));
    expect(lignes.map(l => !!l.querySelector('span.pi-pencil'))).toEqual([false, true, false]);
    expect(lignes[2].textContent).not.toContain('Auto');
  });

  it('le bouton d\'en-tête ouvre la saisie sans principal, celui de la ligne avec le principal choisi', () => {
    const navigate = spyOn(TestBed.inject(Router), 'navigate').and.resolveTo(true);

    component.ajouterComplement();
    expect(navigate).toHaveBeenCalledWith(['/portail/agios/new'], {});

    component.ajouterComplement(agios(7));
    expect(navigate).toHaveBeenCalledWith(['/portail/agios/new'], { queryParams: { principalId: 7 } });
  });

  it('GBAN-92 : un agios de marché affiche son marché sous le type, un agios sans marché n’en affiche pas', () => {
    chargerLaListe([agios(1, { typeAgios: 'DROIT_CONSTATE', marcheId: 12, marcheNumero: 'HZ/18/2025' } as never), agios(2)]);

    const lignes = Array.from((fixture.nativeElement as HTMLElement).querySelectorAll('tbody tr'));
    expect(lignes[0].textContent).toContain('Marché : HZ/18/2025');
    expect(lignes[1].textContent).not.toContain('Marché :');
  });

  it('le libellé et l’observation sont des colonnes du tableau, visibles sans cliquer', () => {
    chargerLaListe([agios(1, { libelle: 'AGIOS LONG LIBELLE', observation: 'OBS LONGUE' }),
      agios(2, { libelle: 'AUTRE', observation: null as never })]);
    const el = fixture.nativeElement as HTMLElement;

    const entetes = Array.from(el.querySelectorAll('thead th')).map(th => th.textContent?.trim());
    expect(entetes).toContain('Libellé');
    expect(entetes).toContain('Observation');

    const cellules = Array.from(el.querySelectorAll('tbody tr:first-child td.agios-texte')).map(td => td.textContent?.trim());
    expect(cellules).toEqual(['AGIOS LONG LIBELLE', 'OBS LONGUE']);
    expect(Array.from(el.querySelectorAll('tbody tr:nth-child(2) td.agios-texte')).map(td => td.textContent?.trim())).toEqual(['AUTRE', '—']);
  });

  it('administrateur : aucun passage manuel à payé ou à prévu (GBAN-70), suppression seulement si possible ; aucune icône inexistante', () => {
    spyOn(component, 'isSystemAdmin').and.returnValue(true);
    chargerLaListe([agios(1, { status: 'PREVU' } as never), agios(2), agios(3, { status: 'PREVU', individuel: true } as never)]);
    const el = fixture.nativeElement as HTMLElement;
    const lignes = Array.from(el.querySelectorAll('tbody tr'));

    expect(lignes.map(l => !!l.querySelector('span.pi-check-circle'))).toEqual([false, false, false]);
    expect(lignes.map(l => !!l.querySelector('span.pi-undo'))).toEqual([false, false, false]);
    expect(lignes.map(l => !!l.querySelector('span.pi-trash'))).toEqual([true, false, false]);
    expect(el.querySelector('tbody span.pi-toggle-on, tbody span.pi-toggle-off')).toBeNull();
    const sansNom = Array.from(el.querySelectorAll('tbody td:last-child button'))
      .filter(b => !b.getAttribute('aria-label') && !b.textContent?.trim());
    expect(sansNom.length).withContext('bouton d’action sans nom accessible').toBe(0);
  });

  it('les montants sont alignés à droite, avec l’unité dans l’en-tête', () => {
    chargerLaListe([agios(1)]);
    const el = fixture.nativeElement as HTMLElement;

    expect(Array.from(el.querySelectorAll('thead th.agios-num')).map(th => th.textContent?.trim()))
      .toEqual(['Facturé (DH)', 'Calculé (DH TTC)', 'Écart (DH)']);
    expect(el.querySelectorAll('tbody tr:first-child td.agios-num').length).toBe(3);
    expect(el.querySelector('tbody tr:first-child td.agios-num')!.textContent).not.toContain('DH');
  });

  it('le bouton de réinitialisation n’apparaît que lorsqu’un filtre est posé', () => {
    chargerLaListe([agios(1)]);
    const el = fixture.nativeElement as HTMLElement;
    const present = () => Array.from(el.querySelectorAll('button')).some(b => b.textContent?.includes('Réinitialiser'));
    expect(present()).toBeFalse();

    component.filterForm.patchValue({ libelle: 'abc' });
    fixture.detectChanges();
    expect(present()).toBeTrue();
  });

  it('GBAN-93 : le filtre marché actif envoie le marché choisi à la recherche et fait apparaître « Réinitialiser »', () => {
    chargerLaListe([agios(1)]);
    expect(fixture.nativeElement.querySelector('app-select-marche')).not.toBeNull();
    expect(component.hasActiveFilter).toBeFalse();

    component.choisirMarche({ id: 12, numero: 'HZ/18/2025' } as never);
    component.loadAgios({ first: 0, rows: 10 });
    const req = http.expectOne(r => r.method === 'POST' && r.url.endsWith('agios/search'));
    expect(req.request.body.marcheId).toBe(12);
    req.flush(page([]));
    expect(component.hasActiveFilter).toBeTrue();

    component.clearFilters();
    expect(component.filterForm.controls.marcheId.value).toBeNull();
  });

  it('filtre « Type » : les 6 types proposés par leur libellé, envoyés à la recherche, avec « Réinitialiser »', () => {
    chargerLaListe([agios(1)]);
    expect(component.typeOptions.map(o => o.label)).toEqual(
      ['Facilité de Caisse', 'Préfinancement', 'Droits Constatés', 'Factoring', 'Escompte LCN', 'Crédit spot']);
    expect(fixture.nativeElement.textContent).toContain('Tous les types');

    component.filterForm.patchValue({ typeAgios: 'DROIT_CONSTATE' as never });
    component.loadAgios({ first: 0, rows: 10 });
    const req = http.expectOne(r => r.method === 'POST' && r.url.endsWith('agios/search'));
    expect(req.request.body.typeAgios).toBe('DROIT_CONSTATE');
    req.flush(page([]));
    expect(component.hasActiveFilter).toBeTrue();
  });

  it('la colonne Type affiche le libellé du type, pas son code', () => {
    chargerLaListe([agios(1, { typeAgios: 'DROIT_CONSTATE' } as never)]);
    const texte = (fixture.nativeElement as HTMLElement).querySelector('tbody')!.textContent!;
    expect(texte).toContain('Droits Constatés');
    expect(texte).not.toContain('DROIT_CONSTATE');
  });

  describe('GBAN-93 : fusion d’agios de marché', () => {
    const marche = (id: number, surcharge: Partial<AgiosResponseDto> = {}) => agios(id, {
      status: 'PREVU', typeAgios: 'DROIT_CONSTATE', periodicite: 'TRIMESTRIEL', periodeNumero: 4, annee: 2026,
      marcheId: id, marcheNumero: `M-${id}`, montantFacture: null, ecart: null, natureEcart: null, ...surcharge,
    } as never);
    const bouton = (texte: string) => Array.from((fixture.nativeElement as HTMLElement).querySelectorAll('button'))
      .find(b => b.textContent?.includes(texte));

    it('plus aucune case à cocher dans la liste : « Fusionner des agios » ouvre la fenêtre guidée', () => {
      chargerLaListe([marche(1), marche(2), marche(3, { periodeNumero: 3 })]);
      expect(fixture.nativeElement.querySelectorAll('tbody span.pi-stop, tbody span.pi-check-square').length).toBe(0);
      expect(component.fusionOuverte).toBeFalse();

      bouton('Fusionner des agios')!.click();
      fixture.detectChanges();
      expect(component.fusionOuverte).toBeTrue();
      http.expectOne(r => r.method === 'GET' && r.url.endsWith('agios/fusions/candidats')).flush([]);
    });

    it('après une fusion : message de confirmation et liste rechargée', () => {
      chargerLaListe([marche(1), marche(2)]);
      component.apresFusion(marche(50, { groupe: true, marcheId: null, marcheNumero: null, libelle: 'AGIOS / DC T4 2026 – FUSION M-1, M-2' }));
      expect(http.match(r => r.url.endsWith('agios/search')).length).toBe(1);
    });

    it('une fusion se déplie sur ses agios de marché ; « Défusionner » seulement à payer et sans complément ; ni suppression ni sélection', () => {
      const groupe = marche(50, { groupe: true, marcheId: null, marcheNumero: null });
      expect(component.peutDefusionner(groupe)).toBeTrue();
      expect(component.peutDefusionner({ ...groupe, status: 'PAYE' } as never)).toBeFalse();
      expect(component.peutDefusionner({ ...groupe, montantComplements: 5 })).toBeFalse();
      expect(component.peutSupprimer(groupe)).toBeFalse();
      expect(component.peutSupprimer(marche(1, { agiosGroupeId: 50 }))).toBeFalse();
      expect(component.peutModifier(marche(1, { agiosGroupeId: 50 }))).toBeFalse();
      expect(component.peutAjouterComplement(marche(1, { agiosGroupeId: 50, status: 'PAYE' } as never))).toBeFalse();

      chargerLaListe([groupe]);
      expect(fixture.nativeElement.textContent).toContain('Fusion d\'agios de marché');
      expect(fixture.nativeElement.querySelector('tbody span.pi-undo')).not.toBeNull();
      component.basculerMembres(component.agios[0]);
      http.expectOne(r => r.method === 'GET' && r.url.endsWith('agios/50/membres')).flush([marche(1, { agiosGroupeId: 50 }), marche(2, { agiosGroupeId: 50 })]);
      fixture.detectChanges();
      expect(lignesDeLaTable()).toBe(3);
      expect(fixture.nativeElement.textContent).toContain('Marché : M-2');
    });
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
