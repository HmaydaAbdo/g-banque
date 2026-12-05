import { TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { provideNoopAnimations } from '@angular/platform-browser/animations';
import { ConfirmationService, MessageService } from 'primeng/api';
import { of, throwError } from 'rxjs';
import { DemandeCautionService } from '../../services/demande-caution.service';
import { CircuitDemandeService } from '../../services/circuit-demande.service';
import { AuthService } from '../../../../auth/services/auth.service';
import { DemandesCautionDashboardComponent } from './demandes-caution-dashboard.component';

const REBOURS: Record<number, { jours: number; urgence: string } | null> = {
  1: { jours: -2, urgence: 'DEPASSEE' }, 2: { jours: 4, urgence: 'URGENTE' }, 3: { jours: 12, urgence: 'DANS_LES_DELAIS' }, 8: null, 9: { jours: 0, urgence: 'URGENTE' },
};

/** Profils du circuit : autorités telles que le serveur les renvoie à la connexion. */
const PROFILS: Record<string, string[]> = {
  agent: ['DEPT_MARCHES:MEMBER'], dt: ['DEPT_MARCHES:DIRECTOR'], daf: ['DEPT_Finance:DIRECTOR'], finance: ['DEPT_Finance:MEMBER'],
};

describe('DemandesCautionDashboardComponent — circuit sans papier et impression', () => {
  const d = (id: number, statut = 'A_VALIDER_DT', extra: Record<string, unknown> = {}) => ({ id, referenceContexte: `AO ${id}`, nomMarche: `Objet long ${id}`, typeCaution: 'PROVISOIRE', montantCaution: 10, dateSouhaitee: '2026-12-01', dateOuverture: REBOURS[id] ? '2026-12-08' : null, compteARebours: REBOURS[id] ?? null, statut, banqueNom: null, modeDepot: id === 2 ? 'ELECTRONIQUE' : 'PHYSIQUE', ...extra });
  const toutes = [d(1), d(2), d(3), d(8, 'REFUSEE', { motifRefus: 'Hors budget', refusPar: 'dt.marches', refusLe: '2026-12-02T09:00:00Z' })];
  let fixture: ReturnType<typeof TestBed.createComponent<DemandesCautionDashboardComponent>>;
  let circuit: jasmine.SpyObj<CircuitDemandeService>;

  const creer = (profil = 'agent') => {
    const autorites = PROFILS[profil];
    const service = jasmine.createSpyObj<DemandeCautionService>('DemandeCautionService', ['lister', 'compter']);
    service.compter.and.callFake((statut: string) => of(statut === 'A_VALIDER_DT' ? 6 : statut === 'A_VALIDER_DAF' ? 2 : 0));
    service.lister.and.callFake(((statut: string | null) => {
      if (statut === 'A_VALIDER_DAF') return of({ content: [d(9, 'A_VALIDER_DAF')], totalElements: 1 });
      if (statut === 'A_VALIDER_DT') return of({ content: [d(1), d(2), d(3)], totalElements: 3 });
      if (statut === 'REFUSEE') return of({ content: [toutes[3]], totalElements: 1 });
      if (statut) return of({ content: [], totalElements: 0 });
      return of({ content: toutes, totalElements: toutes.length });
    }) as never);
    circuit = jasmine.createSpyObj<CircuitDemandeService>('CircuitDemandeService', ['telechargerDocument', 'validerParDt', 'refuserParDt', 'refuserParDaf', 'apercuCourrier']);
    circuit.telechargerDocument.and.returnValue(of(undefined));
    circuit.validerParDt.and.returnValue(of([]));
    circuit.refuserParDt.and.returnValue(of([]));
    TestBed.configureTestingModule({
      imports: [DemandesCautionDashboardComponent],
      providers: [provideRouter([]), provideNoopAnimations(), MessageService, { provide: DemandeCautionService, useValue: service }, { provide: CircuitDemandeService, useValue: circuit },
        { provide: AuthService, useValue: { isSystemAdmin: () => false, hasDepartmentRole: (dep: string, role: string) => autorites.includes(`DEPT_${dep}:${role}`), belongsToDepartment: (dep: string) => autorites.some(a => a.startsWith(`DEPT_${dep}:`)) } }],
    });
    fixture = TestBed.createComponent(DemandesCautionDashboardComponent);
    fixture.detectChanges();
  };

  const barre = () => fixture.nativeElement.querySelector('.barre-selection') as HTMLElement | null;
  const boutonsBarre = () => Array.from(barre()?.querySelectorAll('button') ?? []).map(b => b.textContent?.trim());

  it('toute demande se coche, quel que soit son état, et s’imprime dans un seul PDF sans rien enregistrer', () => {
    creer();
    const entete = fixture.nativeElement.querySelector('th.sel input') as HTMLInputElement;
    entete.checked = true;
    entete.dispatchEvent(new Event('change'));
    fixture.detectChanges();
    expect([...fixture.componentInstance.selection.keys()].sort()).toEqual([1, 2, 3, 8]);
    expect(fixture.nativeElement.querySelectorAll('tbody td.sel input:disabled').length).toBe(0);

    fixture.componentInstance.basculer(toutes[1] as never);
    fixture.componentInstance.imprimerSelection();
    expect(circuit.telechargerDocument).toHaveBeenCalledOnceWith([1, 3, 8]);
    // La sélection est conservée : l'impression ne change rien au circuit
    expect(fixture.componentInstance.selection.size).toBe(3);
  });

  it('agent Marchés : impression seulement, ni validation ni refus', () => {
    creer('agent');
    fixture.componentInstance.basculer(toutes[0] as never);
    fixture.detectChanges();
    expect(boutonsBarre()).toEqual(['Tout désélectionner', 'Imprimer (PDF)']);
    expect(fixture.nativeElement.querySelector('button[aria-label="Valider (DT)"]')).toBeNull();
    expect(fixture.nativeElement.querySelectorAll('button[aria-label="Imprimer la demande (PDF)"]').length).toBe(4);
  });

  it('DT : validation et refus en masse des demandes « À valider DT », avec confirmation', () => {
    creer('dt');
    fixture.componentInstance.basculer(toutes[0] as never);
    fixture.componentInstance.basculer(toutes[2] as never);
    fixture.detectChanges();
    expect(boutonsBarre()).toContain('Valider (DT)');
    expect(boutonsBarre()).toContain('Refuser');

    const confirmation = fixture.debugElement.injector.get(ConfirmationService);
    spyOn(confirmation, 'confirm').and.callFake(options => { options.accept?.(); return confirmation; });
    (Array.from(barre()!.querySelectorAll('button')).find(b => b.textContent?.includes('Valider (DT)')) as HTMLButtonElement).click();
    expect(circuit.validerParDt).toHaveBeenCalledOnceWith([1, 3]);
    expect(fixture.componentInstance.selection.size).toBe(0);

    fixture.componentInstance.ouvrirRefus('DT', [2]);
    fixture.componentInstance.refuser('Hors budget');
    expect(circuit.refuserParDt).toHaveBeenCalledOnceWith([2], 'Hors budget');
  });

  it('DT : une sélection mêlant des états ne propose que l’impression', () => {
    creer('dt');
    fixture.componentInstance.basculer(toutes[0] as never);
    fixture.componentInstance.basculer(toutes[3] as never);
    fixture.detectChanges();
    expect(boutonsBarre()).toEqual(['Tout désélectionner', 'Imprimer (PDF)']);
  });

  it('DAF : les demandes « À valider DAF » ouvrent la page de choix des banques', () => {
    creer('daf');
    const navigate = spyOn(TestBed.inject(Router), 'navigate').and.resolveTo(true);
    fixture.componentInstance.changerVue('kanban');
    fixture.detectChanges();
    fixture.componentInstance.basculer(d(9, 'A_VALIDER_DAF') as never);
    fixture.detectChanges();
    expect(boutonsBarre()).toContain('Banques et validation (DAF)');
    (Array.from(barre()!.querySelectorAll('button')).find(b => b.textContent?.includes('Banques et validation')) as HTMLButtonElement).click();
    expect(navigate.calls.mostRecent().args[0]).toEqual(['a-valider']);
    expect(navigate.calls.mostRecent().args[1]?.queryParams).toEqual({ direction: 'daf', ids: '9' });
  });

  it('la fiche (objet, refus et motif) s’ouvre au clic sur la ligne ou la carte, pas au clic sur la case', () => {
    creer();
    const el = fixture.nativeElement as HTMLElement;
    const fiche = () => document.querySelector('.dc-fiche')?.textContent ?? '';
    (el.querySelector('tbody td.sel input') as HTMLInputElement).click();
    fixture.detectChanges();
    expect(fixture.componentInstance.enFiche).toBeNull();
    (el.querySelector('tbody tr.ligne') as HTMLElement).click();
    fixture.detectChanges();
    expect(fiche()).toContain('Objet long 1');
    expect(fiche()).toContain('Demande n° 1');
    fixture.componentInstance.fermerFiche();
    (el.querySelectorAll('tbody tr.ligne')[3] as HTMLElement).click();
    fixture.detectChanges();
    expect(fiche()).toContain('Hors budget');
    fixture.componentInstance.fermerFiche();
    fixture.componentInstance.changerVue('kanban');
    fixture.detectChanges();
    (el.querySelector('.card .card-sel input') as HTMLInputElement).click();
    expect(fixture.componentInstance.enFiche).toBeNull();
    (el.querySelector('.card') as HTMLElement).click();
    expect(fixture.componentInstance.enFiche).not.toBeNull();
    fixture.componentInstance.fermerFiche();
    fixture.detectChanges();
  });

  it('Kanban : une colonne par état du circuit (5), cartes cochables, sans glisser-déposer', () => {
    creer();
    fixture.componentInstance.changerVue('kanban');
    fixture.detectChanges();
    const el = fixture.nativeElement as HTMLElement;
    expect(Array.from(el.querySelectorAll('.lane header span')).map(s => s.textContent?.trim()))
      .toEqual(['À valider DT', 'À valider DAF', 'À récupérer par secrétariat', 'À déposer sur le portail', 'Refusée']);
    expect(el.querySelectorAll('.card').length).toBe(5);
    expect(el.querySelector('[draggable="true"]')).toBeNull();
    expect(el.querySelectorAll('.card-sel input:disabled').length).toBe(0);
    expect(el.querySelector('.card-motif')?.textContent).toContain('Hors budget');
  });

  it('mode de dépôt (GBAN-73) : colonne « Dépôt » au tableau, mention sur la carte Kanban', () => {
    creer();
    const el = fixture.nativeElement as HTMLElement;
    const entetes = Array.from(el.querySelectorAll('thead th')).map(th => th.textContent?.trim());
    expect(entetes).toContain('Dépôt');
    const lignes = Array.from(el.querySelectorAll('tbody tr.ligne')).map(tr => tr.textContent ?? '');
    expect(lignes[0]).toContain('Physique (banque)');
    expect(lignes[1]).toContain('Électronique (portail)');
  });

  const etapes = () => Array.from(fixture.nativeElement.querySelectorAll('app-frise-circuit button') as NodeListOf<HTMLButtonElement>);
  const etapeActive = () => etapes().find(b => b.getAttribute('aria-pressed') === 'true')?.textContent?.replace(/\s+/g, ' ').trim();

  it('GBAN-86 : arrivée depuis une carte du tableau de bord (?statut=) : la frise marque cet état', async () => {
    creer();
    await TestBed.inject(Router).navigateByUrl('/?statut=A_VALIDER_DAF');
    fixture.detectChanges();
    expect(fixture.componentInstance.filtre).toBe('A_VALIDER_DAF');
    expect(etapeActive()).toBe('2À valider DAF2');
  });

  it('GBAN-78 : la frise affiche les nombres par état et filtre la liste, même depuis le Kanban', () => {
    creer();
    expect(etapes().map(b => b.textContent?.replace(/\s+/g, ' ').trim()))
      .toEqual(['Toutes8', '1À valider DT6', '2À valider DAF2', '3À récupérer par secrétariat0', 'À déposer sur le portail0', 'Refusées0']);
    expect(fixture.nativeElement.querySelector('select')).toBeNull();
    const navigate = spyOn(TestBed.inject(Router), 'navigate').and.resolveTo(true);
    fixture.componentInstance.changerVue('kanban');
    etapes()[1].click();
    expect(fixture.componentInstance.vue).toBe('tableau');
    expect(navigate.calls.mostRecent().args[1]?.queryParams).toEqual({ statut: 'A_VALIDER_DT' });
  });

  it('GBAN-78 : bouton « À valider » réservé aux directions, avec le nombre qui les attend', () => {
    creer('agent');
    expect(fixture.nativeElement.querySelector('.a-valider')).toBeNull();
    TestBed.resetTestingModule();
    creer('dt');
    expect(fixture.nativeElement.querySelector('.a-valider b').textContent.trim()).toBe('6');
    TestBed.resetTestingModule();
    creer('daf');
    expect(fixture.nativeElement.querySelector('.a-valider b').textContent.trim()).toBe('2');
  });

  it('sans sélection, aucune barre d’action', () => {
    creer();
    expect(barre()).toBeNull();
  });

  it('GBAN-81 : colonne Ouverture avec le compte à rebours du serveur, sans légende au-dessus de la liste', () => {
    creer();
    const el = fixture.nativeElement as HTMLElement;
    const cellules = Array.from(el.querySelectorAll('tbody tr.ligne td.ouverture')).map(td => td.textContent?.replace(/\s+/g, ''));
    expect(cellules).toEqual(['08/12/2026Dépassée', '08/12/2026J-4·urgent', '08/12/2026J-12', '—']);
    expect(el.querySelector('.legende')).toBeNull();
  });

  it('GBAN-80 : un échec de chargement affiche une erreur et « Réessayer », jamais la liste vide', () => {
    creer();
    const service = TestBed.inject(DemandeCautionService) as jasmine.SpyObj<DemandeCautionService>;
    const el = fixture.nativeElement as HTMLElement;
    for (const vue of ['tableau', 'kanban'] as const) {
      service.lister.and.returnValue(throwError(() => new Error('500')));
      fixture.componentInstance.changerVue(vue);
      fixture.detectChanges();
      expect(el.querySelector('[role="alert"]')?.textContent).toContain('n’ont pas pu être chargées');
      expect(el.textContent).not.toContain('Aucune demande');
      service.lister.and.returnValue(of({ content: [], totalElements: 0 }) as never);
      (el.querySelector('[role="alert"] button') as HTMLButtonElement).click();
      fixture.detectChanges();
      expect(el.querySelector('[role="alert"]')).toBeNull();
    }
  });
});
