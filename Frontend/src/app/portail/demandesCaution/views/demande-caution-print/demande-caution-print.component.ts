import { Component, OnInit, inject } from '@angular/core';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { DemandeCautionResponseDto } from '../../dtos/demande-caution-create.dto';
import { DemandeCautionService } from '../../services/demande-caution.service';
import { DemandeCautionDocumentComponent } from '../demande-caution-document/demande-caution-document.component';

@Component({
  selector: 'app-demande-caution-print', standalone: true, imports: [RouterLink, DemandeCautionDocumentComponent],
  template: `@if (demande; as d) {<main class="print-page"><div class="toolbar"><a routerLink="/portail/demandes-caution">← Retour aux demandes</a><button type="button" (click)="imprimer()">Imprimer le formulaire</button></div><app-demande-caution-document [demande]="d"></app-demande-caution-document></main>}`,
  styles: [`:host{display:block;height:100%;overflow:auto;background:var(--surface-ground);color:var(--text-color)}.print-page{max-width:920px;margin:auto;padding:1.5rem}.toolbar{display:flex;justify-content:space-between;margin-bottom:1rem}.toolbar button{border:0;border-radius:var(--border-radius);background:var(--primary-color);color:var(--primary-color-text);padding:.7rem 1rem;font-weight:700;cursor:pointer}.toolbar a{color:var(--primary-color)}@media print{.print-page{padding:0;max-width:none}.toolbar{display:none}}@media(max-width:650px){.print-page{padding:.75rem}}`],
})
export class DemandeCautionPrintComponent implements OnInit {
  private readonly route = inject(ActivatedRoute);
  private readonly service = inject(DemandeCautionService);
  demande: DemandeCautionResponseDto | null = null;
  ngOnInit(): void { const id = Number(this.route.snapshot.paramMap.get('id')); if (Number.isInteger(id) && id > 0) this.service.consulter(id).subscribe(d => this.demande = d); }
  imprimer(): void { window.print(); }
}
