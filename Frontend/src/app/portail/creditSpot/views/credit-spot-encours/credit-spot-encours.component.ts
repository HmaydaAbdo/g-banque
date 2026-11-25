import { DatePipe, DecimalPipe } from '@angular/common';
import { Component, inject, OnInit } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { MenuItem, PrimeTemplate } from 'primeng/api';
import { BreadcrumbModule } from 'primeng/breadcrumb';
import { ButtonModule } from 'primeng/button';
import { CalendarModule } from 'primeng/calendar';
import { DropdownModule } from 'primeng/dropdown';
import { RippleModule } from 'primeng/ripple';
import { TableModule } from 'primeng/table';
import { TagModule } from 'primeng/tag';
import { TooltipModule } from 'primeng/tooltip';

import { toLocalDateString } from '../../../global/types/date.utils';
import { ENCOURS_DATE_MINIMALE } from '../../../global/utils/encours-date-minimale';
import { CreditSpotEncoursResponseDto, MouvementEncoursCreditSpotDto } from '../../dtos/credit-spot.dtos';
import { CreditSpotService } from '../../service/credit-spot.service';

/**
 * Détail de l'encours d'un crédit spot : les déblocages et remboursements comptés à la date choisie
 * (aujourd'hui par défaut, jamais dans le futur), dans la vue choisie. La date et la vue de la liste sont reprises.
 */
@Component({
  selector: 'app-credit-spot-encours',
  standalone: true,
  imports: [
    TableModule, ButtonModule, RippleModule, BreadcrumbModule, CalendarModule, DropdownModule, TagModule, TooltipModule, FormsModule,
    PrimeTemplate, RouterLink, DatePipe, DecimalPipe,
  ],
  templateUrl: './credit-spot-encours.component.html',
  styles: [`
    /* Disponible négatif (plafond dépassé) et erreur de chargement. */
    .encours-depassement { color: var(--color-danger); }

    /* Ligne « Total = encours » : suit le thème (clair ou sombre) comme le reste du tableau. */
    :host ::ng-deep .p-datatable-tfoot > tr > td {
      background: var(--color-surface-2); color: var(--color-text-primary); border-color: var(--color-border);
    }
  `],
})
export class CreditSpotEncoursComponent implements OnInit {
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);
  private readonly service = inject(CreditSpotService);

  readonly today = new Date();
  readonly dateMinimale = ENCOURS_DATE_MINIMALE;
  readonly vueOptions: { label: string; value: boolean }[] = [
    { label: 'Prévisionnel (Payé + Prévu)', value: false },
    { label: 'Payé uniquement', value: true },
  ];
  readonly items: MenuItem[] = [
    { icon: 'pi pi-home', route: '/portail/accueil', label: 'Accueil' },
    { icon: 'pi pi-money-bill', route: '/portail/credits-spot', label: 'Crédit spot' },
    { label: 'Encours du crédit' },
  ];

  private id = 0;
  detail?: CreditSpotEncoursResponseDto;
  dateReference: Date | null = null;
  payeSeulement = false;
  loading = true;
  erreur = false;

  ngOnInit(): void {
    this.id = Number(this.route.snapshot.paramMap.get('id'));
    const query = this.route.snapshot.queryParamMap;
    this.dateReference = CreditSpotEncoursComponent.parseDate(query.get('dateReference'));
    this.payeSeulement = query.get('payeSeulement') === 'true';
    this.charger();
  }

  private static parseDate(iso: string | null): Date | null {
    const m = iso ? /^(\d{4})-(\d{2})-(\d{2})$/.exec(iso) : null;
    return m ? new Date(Number(m[1]), Number(m[2]) - 1, Number(m[3])) : null;
  }

  charger(): void {
    this.loading = true;
    this.erreur = false;
    this.service.encours(this.id, {
      dateReference: toLocalDateString(this.dateReference) ?? null, payeSeulement: this.payeSeulement,
    }).subscribe({
      next: detail => {
        this.detail = detail;
        this.loading = false;
      },
      error: () => {
        this.detail = undefined;
        this.erreur = true;
        this.loading = false;
      },
    });
  }

  /** Recharge et garde la date et la vue dans l'adresse, pour qu'un rafraîchissement les conserve. */
  onConsultationChange(): void {
    this.router.navigate([], {
      relativeTo: this.route,
      queryParams: {
        dateReference: toLocalDateString(this.dateReference) ?? null,
        payeSeulement: this.payeSeulement || null,
      },
      queryParamsHandling: 'merge',
      replaceUrl: true,
    });
    this.charger();
  }

  retour(): void {
    this.router.navigate(['/portail/credits-spot']);
  }

  /** Montant signé : un déblocage augmente l'encours, un remboursement le diminue. */
  montantSigne(m: MouvementEncoursCreditSpotDto): number {
    return m.nature === 'DEBLOCAGE' ? m.montant : -m.montant;
  }

  /** Vrai lorsque la date consultée est antérieure à aujourd'hui. */
  get aUneDatePassee(): boolean {
    return !!this.dateReference
      && this.dateReference < new Date(this.today.getFullYear(), this.today.getMonth(), this.today.getDate());
  }
}
