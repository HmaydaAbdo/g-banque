import { fakeAsync, TestBed, tick } from '@angular/core/testing';
import { of } from 'rxjs';
import { MarcheResponseDTO } from '../../dtos/marche-response.dto';
import { MarcheService } from '../../service/marche-service.service';
import { SelectMarcheComponent } from './select-marche.component';

function marche(id: number): MarcheResponseDTO {
  return { id, numero: `N${id}/2026`, nom: `Marché ${id}`, montant: 1000 * id, maitreDouvrage: 'DPETL', banqueNom: 'BP', banqueId: 1, actif: true } as MarcheResponseDTO;
}

function page(debut: number, taille: number, total: number) {
  return of({
    content: Array.from({ length: taille }, (_, i) => marche(debut + i)),
    page: { size: 20, number: 0, totalElements: total, totalPages: Math.ceil(total / 20) },
  });
}

describe('SelectMarcheComponent', () => {
  let service: jasmine.SpyObj<MarcheService>;

  beforeEach(() => {
    service = jasmine.createSpyObj<MarcheService>('MarcheService', ['getAllMarches', 'getMarcheById']);
    TestBed.configureTestingModule({
      imports: [SelectMarcheComponent],
      providers: [{ provide: MarcheService, useValue: service }],
    });
  });

  it('ne charge rien tant que la liste est fermée, puis la première page à l’ouverture', () => {
    service.getAllMarches.and.returnValue(page(1, 20, 45));
    const fixture = TestBed.createComponent(SelectMarcheComponent);
    fixture.detectChanges();
    expect(service.getAllMarches).not.toHaveBeenCalled();

    fixture.componentInstance.basculer();
    expect(service.getAllMarches).toHaveBeenCalledOnceWith({ actif: true, recherche: undefined }, 0, 20, 'numero,asc');
    expect(fixture.componentInstance.marches.length).toBe(20);
    expect(fixture.componentInstance.aEncore).toBeTrue();
  });

  it('charge la page suivante au défilement, sans recharger les marchés déjà affichés', () => {
    service.getAllMarches.and.returnValues(page(1, 20, 45), page(21, 20, 45));
    const fixture = TestBed.createComponent(SelectMarcheComponent);
    fixture.detectChanges();
    fixture.componentInstance.basculer();
    fixture.detectChanges();

    const liste = fixture.nativeElement.querySelector('.sm-liste') as HTMLElement;
    Object.defineProperty(liste, 'scrollHeight', { value: 500 });
    Object.defineProperty(liste, 'clientHeight', { value: 300 });
    liste.scrollTop = 200;
    liste.dispatchEvent(new Event('scroll'));

    expect(service.getAllMarches.calls.mostRecent().args.slice(1, 3)).toEqual([1, 20]);
    expect(fixture.componentInstance.marches.length).toBe(40);
  });

  it('cherche côté serveur avec un délai après la saisie', fakeAsync(() => {
    service.getAllMarches.and.returnValues(page(1, 20, 45), page(7, 1, 1));
    const fixture = TestBed.createComponent(SelectMarcheComponent);
    fixture.detectChanges();
    fixture.componentInstance.basculer();

    fixture.componentInstance.rechercher('guercif');
    tick(299);
    expect(service.getAllMarches).toHaveBeenCalledTimes(1);
    tick(1);
    expect(service.getAllMarches.calls.mostRecent().args[0]).toEqual({ actif: true, recherche: 'guercif' });
    expect(fixture.componentInstance.marches.length).toBe(1);
    tick();
  }));

  it('émet le marché choisi et referme la liste', () => {
    service.getAllMarches.and.returnValue(page(1, 3, 3));
    const fixture = TestBed.createComponent(SelectMarcheComponent);
    fixture.detectChanges();
    fixture.componentInstance.basculer();
    const emis: (MarcheResponseDTO | null)[] = [];
    fixture.componentInstance.choisi.subscribe(valeur => emis.push(valeur));

    fixture.componentInstance.choisir(fixture.componentInstance.marches[1]);

    expect(emis.length).toBe(1);
    expect(emis[0]?.id).toBe(2);
    expect(fixture.componentInstance.ouvert).toBeFalse();
  });

  it('retrouve le libellé d’un marché déjà choisi auprès du serveur', () => {
    service.getMarcheById.and.returnValue(of(marche(9)));
    const fixture = TestBed.createComponent(SelectMarcheComponent);
    fixture.componentRef.setInput('marcheId', 9);
    fixture.detectChanges();
    expect(service.getMarcheById).toHaveBeenCalledOnceWith(9);
    expect(fixture.componentInstance.selection?.numero).toBe('N9/2026');
  });
});
