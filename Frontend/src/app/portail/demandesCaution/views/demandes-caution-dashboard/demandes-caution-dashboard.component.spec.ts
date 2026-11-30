import { TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { MessageService } from 'primeng/api';
import { of } from 'rxjs';
import { DemandeCautionService } from '../../services/demande-caution.service';
import { DossierSignature } from '../../dtos/dossier-signature.dto';
import { DossierSignatureService } from '../../services/dossier-signature.service';
import { AuthService } from '../../../../auth/services/auth.service';
import { ParametresCautionService } from '../../../cautions/service/parametres-caution.service';
import { DemandesCautionDashboardComponent } from './demandes-caution-dashboard.component';

const REBOURS: Record<number, { jours: number; urgence: string } | null> = {
  1: { jours: -2, urgence: 'DEPASSEE' }, 2: { jours: 4, urgence: 'URGENTE' }, 3: { jours: 12, urgence: 'DANS_LES_DELAIS' }, 8: null, 9: { jours: 0, urgence: 'URGENTE' },
};

describe('DemandesCautionDashboardComponent — circuit et impression', () => {
  const d = (id: number, statut = 'A_SIGNER_DT', dossierId: number | null = null) => ({ id, referenceContexte: `AO ${id}`, nomMarche: `Objet long ${id}`, typeCaution: 'PROVISOIRE', montantCaution: 10, dateSouhaitee: '2026-12-01', dateOuverture: REBOURS[id] ? '2026-12-08' : null, compteARebours: REBOURS[id] ?? null, statut, dossierId, banqueNom: null, modeDepot: id === 2 ? 'ELECTRONIQUE' : 'PHYSIQUE' });
  const toutes = [d(1), d(2), d(3), d(8, 'A_SIGNER_DT', 5)];
  let fixture: ReturnType<typeof TestBed.createComponent<DemandesCautionDashboardComponent>>;
  let dossiers: jasmine.SpyObj<DossierSignatureService>;

  beforeEach(() => {
    const service = jasmine.createSpyObj<DemandeCautionService>('DemandeCautionService', ['lister']);
    service.lister.and.callFake(((statut: string | null) => {
      if (statut === 'A_SIGNER_DAF') return of({ content: [d(9, 'A_SIGNER_DAF', 4)], totalElements: 1 });
      if (statut === 'A_RECUPERER_SECRETARIAT') return of({ content: [], totalElements: 0 });
      if (statut === 'A_SIGNER_DT') return of({ content: toutes, totalElements: toutes.length });
      return of({ content: toutes, totalElements: toutes.length });
    }) as never);
    dossiers = jasmine.createSpyObj<DossierSignatureService>('DossierSignatureService', ['ouvrirEtTelecharger']);
    dossiers.ouvrirEtTelecharger.and.returnValue(of({ id: 21 } as unknown as DossierSignature));
    TestBed.configureTestingModule({
      imports: [DemandesCautionDashboardComponent],
      providers: [provideRouter([]), MessageService, { provide: DemandeCautionService, useValue: service }, { provide: DossierSignatureService, useValue: dossiers },
        { provide: AuthService, useValue: { isSystemAdmin: () => false } },
        { provide: ParametresCautionService, useValue: { getParametres: () => of({ delaiJoursOuvres: 3, dateModification: '' }) } }],
    });
    fixture = TestBed.createComponent(DemandesCautionDashboardComponent);
    fixture.detectChanges();
  });

  it('coche les demandes sélectionnables, ouvre le document puis sa page d’impression', () => {
    const navigate = spyOn(TestBed.inject(Router), 'navigate').and.resolveTo(true);
    const entete = fixture.nativeElement.querySelector('th.sel input') as HTMLInputElement;
    entete.checked = true;
    entete.dispatchEvent(new Event('change'));
    fixture.detectChanges();
    // 1, 2, 3 sélectionnables ; 8 est déjà dans le suivi 5 : exclu
    expect([...fixture.componentInstance.selection].sort()).toEqual([1, 2, 3]);
    expect(fixture.nativeElement.querySelector('.barre-selection').textContent).toContain('Télécharger le PDF des demandes sélectionnées');

    fixture.componentInstance.basculer(2);
    fixture.componentInstance.telechargerSelection();
    expect(dossiers.ouvrirEtTelecharger).toHaveBeenCalledOnceWith([1, 3]);
    expect(navigate.calls.mostRecent().args[0]).toEqual(['dossier', 21]);
    expect(fixture.componentInstance.selection.size).toBe(0);
  });

  it('une demande déjà dans un document n’est pas sélectionnable et renvoie vers son document', () => {
    const cases = fixture.nativeElement.querySelectorAll('tbody td.sel input') as NodeListOf<HTMLInputElement>;
    expect(cases[3].disabled).toBeTrue();
    expect(fixture.nativeElement.querySelector('tbody a[href*="dossier/5"]')).not.toBeNull();
  });

  it('l’objet n’apparaît qu’au clic sur la ligne, pas au clic sur la case à cocher', () => {
    const el = fixture.nativeElement as HTMLElement;
    expect(el.textContent).not.toContain('Objet long 1');
    (el.querySelector('tbody td.sel input') as HTMLInputElement).click();
    fixture.detectChanges();
    expect(el.textContent).not.toContain('Objet long 1');
    (el.querySelector('tbody tr.ligne') as HTMLElement).click();
    fixture.detectChanges();
    expect(el.textContent).toContain('Objet long 1');
    (el.querySelector('tbody tr.ligne') as HTMLElement).click();
    fixture.detectChanges();
    expect(el.textContent).not.toContain('Objet long 1');
  });

  it('télécharger une seule demande ouvre son propre document', () => {
    spyOn(TestBed.inject(Router), 'navigate').and.resolveTo(true);
    fixture.componentInstance.telechargerUne(toutes[0] as never);
    expect(dossiers.ouvrirEtTelecharger).toHaveBeenCalledOnceWith([1]);
  });

  it('Kanban : une colonne par état du circuit, cartes cochables, sans glisser-déposer', () => {
    fixture.componentInstance.changerVue('kanban');
    fixture.detectChanges();
    const el = fixture.nativeElement as HTMLElement;
    expect(el.querySelectorAll('.lane').length).toBe(3);
    expect(el.querySelectorAll('.card').length).toBe(5);
    expect(el.querySelector('[draggable="true"]')).toBeNull();
    // DC-8 (déjà dans un document) et DC-9 (déjà signée par la DT) ne sont pas cochables
    expect(el.querySelectorAll('.card-sel input:disabled').length).toBe(2);
    (el.querySelector('.card-sel input:not(:disabled)') as HTMLInputElement).dispatchEvent(new Event('change'));
    fixture.detectChanges();
    expect(el.querySelector('.barre-selection')?.textContent).toContain('Télécharger le PDF des demandes sélectionnées');
  });

  it('mode de dépôt (GBAN-73) : colonne « Dépôt » au tableau, mention sur la carte Kanban', () => {
    const el = fixture.nativeElement as HTMLElement;
    const entetes = Array.from(el.querySelectorAll('thead th')).map(th => th.textContent?.trim());
    expect(entetes).toContain('Dépôt');
    const lignes = Array.from(el.querySelectorAll('tbody tr.ligne')).map(tr => tr.textContent ?? '');
    expect(lignes[0]).toContain('Physique (banque)');
    expect(lignes[1]).toContain('Électronique (portail)');

    fixture.componentInstance.changerVue('kanban');
    fixture.detectChanges();
    const depots = Array.from(el.querySelectorAll('.card-depot')).map(span => span.textContent?.trim());
    expect(depots).toContain('Dépôt électronique (portail)');
    expect(depots).toContain('Dépôt physique (banque)');
    expect(depots.length).toBe(5);
  });

  it('GBAN-86 : plus de cartes d’indicateurs sur la liste (elles sont sur les tableaux de bord)', () => {
    const el = fixture.nativeElement as HTMLElement;
    expect(el.querySelector('.kpis, .kpi')).toBeNull();
    expect(el.querySelector('select')).not.toBeNull();
  });

  it('GBAN-86 : arrivée depuis une carte du tableau de bord (?statut=) : la liste État affiche cet état', async () => {
    await TestBed.inject(Router).navigateByUrl('/?statut=A_SIGNER_DAF');
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();
    expect(fixture.componentInstance.filtre).toBe('A_SIGNER_DAF');
    expect((fixture.nativeElement.querySelector('select') as HTMLSelectElement).value).toBe('A_SIGNER_DAF');
  });

  it('sans sélection, aucune barre d’action', () => {
    expect(fixture.nativeElement.querySelector('.barre-selection')).toBeNull();
  });

  it('GBAN-81 : colonne Ouverture avec le compte à rebours du serveur, légende avec le délai, même étiquette sur le Kanban', () => {
    const el = fixture.nativeElement as HTMLElement;
    const cellules = Array.from(el.querySelectorAll('tbody tr.ligne td.ouverture')).map(td => td.textContent?.replace(/\s+/g, ''));
    expect(cellules).toEqual(['08/12/2026Dépassée', '08/12/2026J-4·urgent', '08/12/2026J-12', '—']);
    const tags = Array.from(el.querySelectorAll('tbody td.ouverture .p-tag')).map(t => t.className);
    expect(tags[0]).toContain('p-tag-danger');
    expect(tags[1]).toContain('p-tag-warning');
    expect(tags[2]).toContain('p-tag-secondary');
    expect(el.querySelector('.legende')?.textContent).toContain('3 jours ouvrés ou moins avant l’ouverture');

    fixture.componentInstance.changerVue('kanban');
    fixture.detectChanges();
    const carteDaf = Array.from(el.querySelectorAll('.card')).find(c => c.textContent?.includes('Demande #9'));
    expect(carteDaf?.querySelector('.card-ouverture')?.textContent).toContain('Aujourd’hui · urgent');
  });
});
