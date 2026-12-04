import { ComponentFixture, TestBed } from '@angular/core/testing';
import { HttpTestingController } from '@angular/common/http/testing';
import { SimpleChange } from '@angular/core';

import { FusionAgiosDialogComponent } from './fusion-agios-dialog.component';
import { AgiosFusionCandidatDto } from '../../dtos/AgiosFusionCandidatDto';
import { AgiosResponseDto } from '../../dtos/AgiosResponseDto';
import { testProviders } from '../../../../../testing/test-providers';

describe('FusionAgiosDialogComponent — fenêtre guidée de fusion', () => {
  let fixture: ComponentFixture<FusionAgiosDialogComponent>;
  let component: FusionAgiosDialogComponent;
  let http: HttpTestingController;

  const agios = (id: number, marche: string, calcule: number): AgiosResponseDto => ({
    id, libelle: `AGIOS / PRÉFINANCEMENT T4 2026 – ${marche}`, observation: '', banqueId: 1, banqueNom: 'BP', marcheId: id,
    marcheNumero: marche, groupe: false, agiosGroupeId: null, status: 'PREVU', typeAgios: 'PREFINANCEMENT', periodicite: 'TRIMESTRIEL',
    periodeNumero: 4, annee: 2026, montantFacture: null, montantCalcule: calcule,
  } as unknown as AgiosResponseDto);

  const groupes: AgiosFusionCandidatDto[] = [
    { banqueId: 1, banqueNom: 'BP', typeAgios: 'PREFINANCEMENT' as never, periodicite: 'TRIMESTRIEL', periodeNumero: 4, annee: 2026,
      totalCalcule: 300, agios: [agios(1, 'M-1', 100), agios(2, 'M-2', 150), agios(3, 'M-3', 50)] },
    { banqueId: 2, banqueNom: 'CIH', typeAgios: 'FACTORING' as never, periodicite: 'MENSUEL', periodeNumero: 11, annee: 2026,
      totalCalcule: 20, agios: [agios(4, 'F-1', 10), agios(5, 'F-2', 10)] },
  ];

  const ouvrir = () => {
    component.visible = true;
    component.ngOnChanges({ visible: new SimpleChange(false, true, false) });
    fixture.detectChanges();
  };
  const texte = () => document.body.textContent ?? '';
  const bouton = (libelle: string) => Array.from(document.body.querySelectorAll('button')).find(b => b.textContent?.includes(libelle));

  beforeEach(() => {
    TestBed.configureTestingModule({ imports: [FusionAgiosDialogComponent], providers: [...testProviders] });
    fixture = TestBed.createComponent(FusionAgiosDialogComponent);
    component = fixture.componentInstance;
    http = TestBed.inject(HttpTestingController);
    fixture.detectChanges();
  });

  afterEach(() => {
    component.visible = false;
    fixture.detectChanges();
    http.verify();
  });

  it('chargement, puis les groupes ; le premier est choisi avec tous ses marchés cochés', () => {
    ouvrir();
    expect(texte()).toContain('Recherche des agios fusionnables');
    http.expectOne(r => r.method === 'GET' && r.url.endsWith('agios/fusions/candidats')).flush(groupes);
    fixture.detectChanges();

    expect(texte()).toContain('2 groupes possibles');
    expect(texte()).toContain('Préfinancement · T4 2026');
    expect(texte()).toContain('Factoring · 11/2026');
    expect(component.coches.size).toBe(3);
    expect(component.totalCoche).toBe(300);
    expect(bouton('Fusionner 3 agios')).toBeDefined();
  });

  it('décocher un marché le sort du total ; sous deux marchés le bouton est désactivé avec une aide', () => {
    ouvrir();
    http.expectOne(r => r.url.endsWith('agios/fusions/candidats')).flush(groupes);
    fixture.detectChanges();

    component.basculer(groupes[0].agios[2]);
    fixture.detectChanges();
    expect(component.totalCoche).toBe(250);
    expect(bouton('Fusionner 2 agios')!.disabled).toBeFalse();

    component.basculer(groupes[0].agios[1]);
    fixture.detectChanges();
    expect(bouton('Fusionner 1 agios')!.disabled).toBeTrue();
    expect(texte()).toContain('Gardez au moins deux marchés');
  });

  it('changer de groupe recoche tous les marchés du nouveau groupe', () => {
    ouvrir();
    http.expectOne(r => r.url.endsWith('agios/fusions/candidats')).flush(groupes);
    component.basculer(groupes[0].agios[0]);
    component.choisir(groupes[1]);
    expect([...component.coches]).toEqual([4, 5]);
  });

  it('« Fusionner » envoie les agios cochés, émet la fusion et ferme la fenêtre', () => {
    const fusionne = jasmine.createSpy('fusionne');
    const ferme = jasmine.createSpy('visibleChange');
    component.fusionne.subscribe(fusionne);
    component.visibleChange.subscribe(ferme);
    ouvrir();
    http.expectOne(r => r.url.endsWith('agios/fusions/candidats')).flush(groupes);
    fixture.detectChanges();
    component.basculer(groupes[0].agios[2]);
    fixture.detectChanges();

    bouton('Fusionner 2 agios')!.click();
    const req = http.expectOne(r => r.method === 'POST' && r.url.endsWith('agios/fusions'));
    expect(req.request.body).toEqual({ agiosIds: [1, 2] });
    req.flush({ id: 50, libelle: 'FUSION' });
    expect(fusionne).toHaveBeenCalledWith(jasmine.objectContaining({ id: 50 }));
    expect(ferme).toHaveBeenCalledWith(false);
  });

  it('aucun groupe : message expliquant la règle', () => {
    ouvrir();
    http.expectOne(r => r.url.endsWith('agios/fusions/candidats')).flush([]);
    fixture.detectChanges();
    expect(texte()).toContain('Aucun agios à fusionner pour le moment');
    expect(texte()).toContain('même banque, du même type et de la même période');
  });

  it('échec du chargement : erreur et « Réessayer » qui relance la recherche', () => {
    ouvrir();
    http.expectOne(r => r.url.endsWith('agios/fusions/candidats')).flush(null, { status: 500, statusText: 'Erreur' });
    fixture.detectChanges();
    expect(texte()).toContain('n\'ont pas pu être chargés');

    bouton('Réessayer')!.click();
    http.expectOne(r => r.url.endsWith('agios/fusions/candidats')).flush(groupes);
    fixture.detectChanges();
    expect(texte()).toContain('2 groupes possibles');
  });
});
