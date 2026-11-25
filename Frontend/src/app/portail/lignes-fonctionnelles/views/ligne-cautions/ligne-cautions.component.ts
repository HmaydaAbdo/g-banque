import { Component, inject, OnInit } from '@angular/core';
import { DatePipe, DecimalPipe } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { TableModule } from 'primeng/table';
import { ButtonModule } from 'primeng/button';
import { RippleModule } from 'primeng/ripple';
import { BreadcrumbModule } from 'primeng/breadcrumb';
import { CalendarModule } from 'primeng/calendar';
import { MenuItem, PrimeTemplate } from 'primeng/api';

import { LigneFonctionnelleService } from '../../services/LigneFonctionnelleService';
import { SpecificFunctionalLigneService } from '../../../specific-Functional-Lignes/service/SpecificFunctionalLigneService';
import { LigneCautionsResponse } from '../../dtos/LigneCautionsResponse';
import { toLocalDateString } from '../../../global/types/date.utils';
import { ENCOURS_DATE_MINIMALE } from '../../../global/utils/encours-date-minimale';

/**
 * Détail d'une ligne de caution (générale ou spécifique) : les cautions qui composent l'encours à la date
 * choisie (aujourd'hui par défaut, jamais dans le futur). La date de la liste d'où l'on vient est reprise.
 */
@Component({
  selector: 'app-ligne-cautions',
  standalone: true,
  imports: [
    TableModule, ButtonModule, RippleModule, BreadcrumbModule, CalendarModule, FormsModule,
    PrimeTemplate, RouterLink, DatePipe, DecimalPipe,
  ],
  templateUrl: './ligne-cautions.component.html',
  styles: [`
    /* Ligne « Total = encours » : suit le thème (clair ou sombre) comme le reste du tableau. */
    :host ::ng-deep .p-datatable-tfoot > tr > td {
      background: var(--color-surface-2); color: var(--color-text-primary); border-color: var(--color-border);
    }
  `],
})
export class LigneCautionsComponent implements OnInit {

  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);
  private readonly ligneService = inject(LigneFonctionnelleService);
  private readonly specifiqueService = inject(SpecificFunctionalLigneService);

  readonly today = new Date();
  readonly dateMinimale = ENCOURS_DATE_MINIMALE;
  private id = 0;
  specifique = false;

  detail?: LigneCautionsResponse;
  dateReference: Date | null = null;
  loading = true;
  items: MenuItem[] = [];

  ngOnInit(): void {
    this.id = Number(this.route.snapshot.paramMap.get('lineId'));
    const query = this.route.snapshot.queryParamMap;
    this.specifique = query.get('type') === 'specific';
    this.dateReference = this.parseDate(query.get('dateReference'));
    this.items = [
      { icon: 'pi pi-home', route: '/portail/accueil', label: 'Accueil' },
      { icon: 'pi pi-list', route: this.routeListe, label: this.specifique ? 'Lignes spécifiques' : 'Lignes fonctionnelles' },
      { label: 'Cautions de la ligne' },
    ];
    this.charger();
  }

  private get routeListe(): string {
    return this.specifique ? '/portail/lignes-fonctionnelles-specifiques-encours' : '/portail/lignes-fonctionnelles-encours';
  }

  private parseDate(iso: string | null): Date | null {
    const m = iso ? /^(\d{4})-(\d{2})-(\d{2})$/.exec(iso) : null;
    return m ? new Date(Number(m[1]), Number(m[2]) - 1, Number(m[3])) : null;
  }

  charger(): void {
    this.loading = true;
    const date = toLocalDateString(this.dateReference) ?? null;
    const appel = this.specifique
      ? this.specifiqueService.getCautionsDeLaLigne(this.id, date)
      : this.ligneService.getCautionsDeLaLigne(this.id, date);
    appel.subscribe({
      next: detail => {
        this.detail = detail;
        this.loading = false;
      },
      error: () => (this.loading = false),
    });
  }

  /** Recharge à la nouvelle date et la garde dans l'adresse, pour qu'un rafraîchissement reste à la même date. */
  onDateChange(): void {
    this.router.navigate([], {
      relativeTo: this.route,
      queryParams: { dateReference: toLocalDateString(this.dateReference) ?? null },
      queryParamsHandling: 'merge',
      replaceUrl: true,
    });
    this.charger();
  }

  retour(): void {
    this.router.navigate([this.routeListe]);
  }

  /** Vrai lorsque la date consultée est antérieure à aujourd'hui. */
  get aUneDatePassee(): boolean {
    return !!this.dateReference && this.dateReference < new Date(this.today.getFullYear(), this.today.getMonth(), this.today.getDate());
  }
}
