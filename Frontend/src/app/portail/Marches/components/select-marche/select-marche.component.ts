import { CommonModule } from '@angular/common';
import { Component, ElementRef, EventEmitter, HostListener, Input, OnChanges, OnDestroy, OnInit, Output, SimpleChanges, ViewChild, inject } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Subject, Subscription, debounceTime, finalize, switchMap } from 'rxjs';
import { MarcheResponseDTO } from '../../dtos/marche-response.dto';
import { MarcheService } from '../../service/marche-service.service';

const TAILLE_PAGE = 20;

/**
 * Sélecteur d'un marché actif : recherche libre (numéro, nom, maître d'ouvrage) et chargement page par page
 * côté serveur au défilement de la liste. Rien n'est chargé tant que la liste n'est pas ouverte.
 */
@Component({
  selector: 'app-select-marche',
  standalone: true,
  imports: [CommonModule, FormsModule],
  templateUrl: './select-marche.component.html',
  styleUrl: './select-marche.component.scss',
})
export class SelectMarcheComponent implements OnInit, OnChanges, OnDestroy {
  private readonly marcheService = inject(MarcheService);
  private readonly hote = inject(ElementRef<HTMLElement>);

  /** Identifiant du marché choisi, ou null. */
  @Input() marcheId: number | null = null;
  @Input() placeholder = 'Sélectionner un marché actif';
  @Output() choisi = new EventEmitter<MarcheResponseDTO | null>();

  @ViewChild('champRecherche') champRecherche?: ElementRef<HTMLInputElement>;
  @ViewChild('declencheur') declencheur?: ElementRef<HTMLButtonElement>;

  /**
   * Position du panneau, calée sous le bouton : le panneau est en position fixe pour sortir des conteneurs qui défilent
   * (barre de filtres d'une liste, carte de formulaire) au lieu d'y être rogné.
   */
  position = { top: 0, left: 0, largeur: 0 };

  ouvert = false;
  recherche = '';
  marches: MarcheResponseDTO[] = [];
  selection: MarcheResponseDTO | null = null;
  total = 0;
  chargement = false;
  actif = -1;

  private page = 0;
  private readonly termes = new Subject<string>();
  private abonnement?: Subscription;
  private abonnementSelection?: Subscription;

  ngOnInit(): void {
    document.addEventListener('scroll', this.surDefilementPage, true);
    this.abonnement = this.termes.pipe(
      debounceTime(300),
      switchMap(terme => {
        this.page = 0;
        this.chargement = true;
        return this.marcheService.getAllMarches({ actif: true, recherche: terme || undefined }, 0, TAILLE_PAGE, 'numero,asc')
          .pipe(finalize(() => this.chargement = false));
      }),
    ).subscribe({
      next: page => {
        this.marches = page.content;
        this.total = page.page.totalElements;
        this.actif = this.marches.length ? 0 : -1;
      },
    });
    this.retrouverSelection();
  }

  ngOnChanges(changes: SimpleChanges): void {
    if (changes['marcheId'] && !changes['marcheId'].firstChange) this.retrouverSelection();
  }

  ngOnDestroy(): void {
    document.removeEventListener('scroll', this.surDefilementPage, true);
    this.abonnement?.unsubscribe();
    this.abonnementSelection?.unsubscribe();
  }

  /** Le libellé du marché déjà choisi (brouillon repris, changement de ligne) vient du serveur, jamais d'une liste complète. */
  private retrouverSelection(): void {
    this.abonnementSelection?.unsubscribe();
    if (this.marcheId === null) {
      this.selection = null;
      return;
    }
    if (this.selection?.id === this.marcheId) return;
    this.abonnementSelection = this.marcheService.getMarcheById(this.marcheId).subscribe({
      next: marche => this.selection = marche,
      error: () => this.selection = null,
    });
  }

  basculer(): void {
    this.ouvert ? this.fermer() : this.ouvrir();
  }

  private ouvrir(): void {
    this.placer();
    this.ouvert = true;
    this.recherche = '';
    this.marches = [];
    this.recharger();
    setTimeout(() => this.champRecherche?.nativeElement.focus());
  }

  private recharger(): void {
    this.page = 0;
    this.chargement = true;
    this.marcheService.getAllMarches({ actif: true, recherche: this.recherche || undefined }, 0, TAILLE_PAGE, 'numero,asc')
      .pipe(finalize(() => this.chargement = false))
      .subscribe(page => {
        this.marches = page.content;
        this.total = page.page.totalElements;
        this.actif = this.marches.length ? 0 : -1;
      });
  }

  fermer(): void {
    this.ouvert = false;
  }

  /** Cale le panneau sous le bouton, au moins aussi large que lui (18 rem au minimum), sans déborder de la fenêtre. */
  private placer(): void {
    const bouton = this.declencheur?.nativeElement.getBoundingClientRect();
    if (!bouton) return;
    const largeur = Math.min(Math.max(bouton.width, 288), window.innerWidth - 16);
    this.position = {
      top: bouton.bottom + 4,
      left: Math.max(8, Math.min(bouton.left, window.innerWidth - largeur - 8)),
      largeur,
    };
  }

  /**
   * La page ou un conteneur défile sous le panneau fixe : il se ferme plutôt que de se détacher de son bouton (le défilement
   * de sa propre liste est permis). Écouté en capture, car l'événement scroll ne remonte pas depuis les conteneurs.
   */
  private readonly surDefilementPage = (event: Event): void => {
    if (this.ouvert && !this.hote.nativeElement.contains(event.target as Node)) this.fermer();
  };

  @HostListener('window:resize')
  surRedimensionnement(): void {
    if (this.ouvert) this.placer();
  }

  rechercher(terme: string): void {
    this.recherche = terme;
    this.termes.next(terme.trim());
  }

  get aEncore(): boolean {
    return this.marches.length < this.total;
  }

  surDefilement(event: Event): void {
    const liste = event.target as HTMLElement;
    if (!this.chargement && this.aEncore && liste.scrollTop + liste.clientHeight >= liste.scrollHeight - 40) {
      this.chargerSuite();
    }
  }

  private chargerSuite(): void {
    this.chargement = true;
    const suivante = this.page + 1;
    this.marcheService.getAllMarches({ actif: true, recherche: this.recherche.trim() || undefined }, suivante, TAILLE_PAGE, 'numero,asc')
      .pipe(finalize(() => this.chargement = false))
      .subscribe(page => {
        this.page = suivante;
        this.marches = [...this.marches, ...page.content];
        this.total = page.page.totalElements;
      });
  }

  choisir(marche: MarcheResponseDTO | null): void {
    this.selection = marche;
    this.fermer();
    this.choisi.emit(marche);
  }

  surTouche(event: KeyboardEvent): void {
    if (event.key === 'Escape') {
      this.fermer();
    } else if (event.key === 'ArrowDown') {
      event.preventDefault();
      this.actif = Math.min(this.actif + 1, this.marches.length - 1);
    } else if (event.key === 'ArrowUp') {
      event.preventDefault();
      this.actif = Math.max(this.actif - 1, 0);
    } else if (event.key === 'Enter' && this.actif >= 0 && this.marches[this.actif]) {
      event.preventDefault();
      this.choisir(this.marches[this.actif]);
    }
  }

  @HostListener('document:click', ['$event'])
  clicExterieur(event: MouseEvent): void {
    if (this.ouvert && !this.hote.nativeElement.contains(event.target as Node)) this.fermer();
  }
}
