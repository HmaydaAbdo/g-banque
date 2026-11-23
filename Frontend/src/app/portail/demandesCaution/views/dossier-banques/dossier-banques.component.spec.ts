import { TestBed } from '@angular/core/testing';
import { ActivatedRoute, convertToParamMap, provideRouter, Router } from '@angular/router';
import { MessageService } from 'primeng/api';
import { of } from 'rxjs';
import { BanqueService } from '../../../comptes-bancaire/services/BanqueService';
import { DemandeCautionResponseDto } from '../../dtos/demande-caution-create.dto';
import { DisponibiliteLigne, DossierSignature } from '../../dtos/dossier-signature.dto';
import { DossierSignatureService } from '../../services/dossier-signature.service';
import { DossierBanquesComponent } from './dossier-banques.component';

function demande(id: number, montant: number): DemandeCautionResponseDto {
  return { id, statut: 'A_SIGNER_DAF', typeCaution: 'PROVISOIRE', referenceContexte: `AO ${id}`, nomMarche: `Objet ${id}`, montantCaution: montant,
    dateSouhaitee: '2026-12-01', modeleCaution: 'STANDARD', dossierId: 7, banqueId: null, banqueNom: null } as DemandeCautionResponseDto;
}

function ligne(demandeId: number, avant: number, montant: number): DisponibiliteLigne {
  return { demandeId, banqueId: 1, banqueNom: 'BP', ligneTrouvee: true, typeLigne: 'GENERALE', natureLibelle: 'Cautions Provisoires', plafond: 1000, encoursActuel: 0,
    disponibleAvant: avant, montantDemande: montant, disponibleApres: avant - montant, depassement: avant - montant < 0, message: avant - montant < 0 ? 'Dépassement' : null };
}

describe('DossierBanquesComponent', () => {
  let service: jasmine.SpyObj<DossierSignatureService>;
  let dossier: DossierSignature;

  const creer = () => {
    TestBed.configureTestingModule({
      imports: [DossierBanquesComponent],
      providers: [
        provideRouter([]), MessageService,
        { provide: DossierSignatureService, useValue: service },
        { provide: BanqueService, useValue: { getAllBanques: () => of({ content: [{ id: 1, nom: 'BP' }, { id: 2, nom: 'BMCE' }], page: { totalElements: 2 } }) } },
        { provide: ActivatedRoute, useValue: { snapshot: { paramMap: convertToParamMap({ id: '7' }) } } },
      ],
    });
    const fixture = TestBed.createComponent(DossierBanquesComponent);
    fixture.detectChanges();
    return fixture;
  };

  beforeEach(() => {
    service = jasmine.createSpyObj<DossierSignatureService>('DossierSignatureService', ['consulter', 'disponibilites', 'enregistrerBanques']);
    dossier = { id: 7, statut: 'A_SIGNER_DAF', creePar: 'x', createdAt: '2026-11-23T10:00:00', total: 1300, demandes: [demande(1, 800), demande(2, 500)], scanDt: null, scanSigne: null, envois: [] };
    service.consulter.and.returnValue(of(dossier));
  });

  it('calcule la ligne à chaque choix et signale le dépassement sans bloquer', () => {
    service.disponibilites.and.returnValue(of([ligne(1, 1000, 800), ligne(2, 200, 500)]));
    const fixture = creer();
    const c = fixture.componentInstance;
    expect(service.disponibilites).not.toHaveBeenCalled(); // aucune banque saisie : rien à calculer

    c.choisir(dossier.demandes[0], 1);
    c.choisir(dossier.demandes[1], 1);
    expect(service.disponibilites.calls.mostRecent().args[1]).toEqual([{ demandeId: 1, banqueId: 1 }, { demandeId: 2, banqueId: 1 }]);
    expect(c.nbChoisies).toBe(2);
    expect(c.nbDepassements).toBe(1);

    c.aller(1);
    fixture.detectChanges();
    expect((fixture.nativeElement as HTMLElement).textContent).toContain('Dépassement');
    expect(c.dispo(2)?.depassement).toBeTrue();
  });

  it('enregistre toutes les affectations puis retourne au document', () => {
    service.disponibilites.and.returnValue(of([ligne(1, 1000, 800)]));
    service.enregistrerBanques.and.returnValue(of(dossier));
    const fixture = creer();
    const navigate = spyOn(TestBed.inject(Router), 'navigate').and.resolveTo(true);
    fixture.componentInstance.choisir(dossier.demandes[0], 2);
    fixture.componentInstance.enregistrer();
    expect(service.enregistrerBanques).toHaveBeenCalledOnceWith(7, [{ demandeId: 1, banqueId: 2 }, { demandeId: 2, banqueId: null }]);
    expect(navigate).toHaveBeenCalledWith(['/portail/demandes-caution/dossier', 7]);
  });

  it('refuse l’assistant tant que le document n’est pas signé par la DT', () => {
    dossier.statut = 'A_SIGNER_DT';
    const fixture = creer();
    expect(fixture.componentInstance.erreur).toContain('Les banques se saisissent');
    expect(fixture.componentInstance.dossier).toBeNull();
  });
});
