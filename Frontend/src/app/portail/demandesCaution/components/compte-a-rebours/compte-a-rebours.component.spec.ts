import { TestBed } from '@angular/core/testing';
import { CompteAReboursComponent } from './compte-a-rebours.component';
import { CompteARebours } from '../../dtos/demande-caution-create.dto';

describe('CompteAReboursComponent (GBAN-81)', () => {
  const rendre = (valeur: CompteARebours | null) => {
    const fixture = TestBed.createComponent(CompteAReboursComponent);
    fixture.componentInstance.valeur = valeur;
    fixture.detectChanges();
    return fixture.nativeElement as HTMLElement;
  };

  it('affiche J-x en gris dans les délais, « · urgent » en orange, « Dépassée » en rouge', () => {
    expect(rendre({ jours: 12, urgence: 'DANS_LES_DELAIS' }).querySelector('.p-tag-secondary')?.textContent).toContain('J-12');
    expect(rendre({ jours: 4, urgence: 'URGENTE' }).querySelector('.p-tag-warning')?.textContent).toContain('J-4 · urgent');
    expect(rendre({ jours: 0, urgence: 'URGENTE' }).textContent).toContain('Aujourd’hui · urgent');
    expect(rendre({ jours: -3, urgence: 'DEPASSEE' }).querySelector('.p-tag-danger')?.textContent).toContain('Dépassée');
  });

  it('sans date d’ouverture, rien n’est affiché', () => {
    expect(rendre(null).querySelector('.p-tag')).toBeNull();
  });
});
