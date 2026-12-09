import { DatePipe, DecimalPipe } from '@angular/common';
import { Component, EventEmitter, Input, Output } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { DialogModule } from 'primeng/dialog';
import { TagModule } from 'primeng/tag';
import {
  CompteARebours,
  DemandeCautionResponseDto,
  LIBELLES_MODE_DEPOT,
  LIBELLES_TYPE_CAUTION,
  ModeDepot,
  OPTIONS_MODE_DEPOT,
  TypeCautionDemande,
} from '../../dtos/demande-caution-create.dto';
import { LIBELLES_STATUT, SEVERITES_STATUT } from '../../dtos/circuit-demande.dto';
import { CompteAReboursComponent } from '../compte-a-rebours/compte-a-rebours.component';

/**
 * Données affichées (ou modifiées) dans la fiche : celles d'une demande enregistrée, ou celles d'une ligne de
 * l'assistant d'import, qui n'est pas encore une demande.
 */
export interface FicheDemande {
  referenceContexte: string;
  nomMarche: string;
  maitreOuvrage: string;
  villeExecution: string;
  montantMarche: number | null;
  montantCaution: number | null;
  dateOuverture: string | null;
  dateSouhaitee: string | null;
  modeleCaution: 'STANDARD' | 'SPECIFIQUE' | null;
  modeDepot: ModeDepot | null;
  typeCaution?: TypeCautionDemande;
  fournisseur?: string | null;
  /** Exemple du modèle spécifique joint dans l'assistant (pas encore envoyé). */
  exemple?: File | null;
  /** Nom de l'exemple déjà enregistré avec la demande. */
  exempleNomFichier?: string | null;
}

/**
 * Fiche d'une demande de caution, dans une fenêtre : tout son détail en lecture depuis la liste (Tableau ou Kanban),
 * ou ses données modifiables depuis l'assistant d'import, où la demande n'est pas encore créée. En édition, la fiche
 * modifie directement l'objet reçu : le parent lui passe une copie et ne la reporte qu'à « Appliquer ».
 */
@Component({
  selector: 'app-fiche-demande',
  standalone: true,
  imports: [DatePipe, DecimalPipe, FormsModule, DialogModule, TagModule, CompteAReboursComponent],
  templateUrl: './fiche-demande.component.html',
})
export class FicheDemandeComponent {
  @Input() visible = false;
  @Output() visibleChange = new EventEmitter<boolean>();
  @Input() mode: 'lecture' | 'edition' = 'lecture';
  @Input() fiche: FicheDemande | null = null;
  /** Demande enregistrée (lecture) : état, banque et étapes du circuit. */
  @Input() demande: DemandeCautionResponseDto | null = null;
  /** Petit libellé au-dessus du titre (« Demande n° 12 », « Ligne 4 du fichier »). */
  @Input() surtitre = '';
  @Input() compteARebours: CompteARebours | null = null;
  /** Explication de la date souhaitée (règle des jours ouvrés, urgence). */
  @Input() noteDate = '';
  @Input() noteUrgente = false;
  /** Ce qui reste à corriger ou à renseigner (édition). */
  @Input() erreurs: string[] = [];
  /** Lecture : la demande peut encore être modifiée (« À valider DT »). */
  @Input() peutModifier = false;
  @Output() appliquer = new EventEmitter<void>();
  @Output() imprimer = new EventEmitter<void>();
  @Output() modifier = new EventEmitter<void>();
  /** Demande remplie à la main (GBAN-96) : formulaire vierge à imprimer, scan à joindre, remplacer, retirer ou télécharger. */
  @Output() formulaireVierge = new EventEmitter<void>();
  @Output() joindreSignee = new EventEmitter<File>();
  @Output() retirerSignee = new EventEmitter<void>();
  @Output() telechargerSignee = new EventEmitter<void>();

  readonly modesDepot = OPTIONS_MODE_DEPOT;

  get titre(): string { return this.fiche?.referenceContexte?.trim() || 'Sans numéro'; }
  get edition(): boolean { return this.mode === 'edition'; }
  get nature(): string { return this.fiche?.typeCaution ? LIBELLES_TYPE_CAUTION[this.fiche.typeCaution] : 'Provisoire'; }
  get etat(): string { return this.demande ? LIBELLES_STATUT[this.demande.statut] : ''; }
  get severiteEtat(): 'warning' | 'info' | 'success' | 'danger' { return this.demande ? SEVERITES_STATUT[this.demande.statut] : 'info'; }

  libelleDepot(mode: ModeDepot | null): string { return mode ? LIBELLES_MODE_DEPOT[mode] : '—'; }
  libelleModele(modele: FicheDemande['modeleCaution']): string {
    return modele === 'STANDARD' ? 'Standard (modèle de la banque)' : modele === 'SPECIFIQUE' ? 'Spécifique' : '—';
  }

  fermer(): void {
    this.visible = false;
    this.visibleChange.emit(false);
  }

  /** Changer de modèle retire l'exemple d'un modèle spécifique. */
  modeleChange(): void {
    if (this.fiche && this.fiche.modeleCaution !== 'SPECIFIQUE') this.fiche.exemple = null;
  }

  /** Choisit le scan de la demande signée ; le champ est vidé pour pouvoir rechoisir le même fichier. */
  choisirSignee(event: Event): void {
    const champ = event.target as HTMLInputElement;
    const fichier = champ.files?.[0];
    champ.value = '';
    if (fichier) this.joindreSignee.emit(fichier);
  }

  choisirExemple(event: Event): void {
    if (this.fiche) this.fiche.exemple = (event.target as HTMLInputElement).files?.[0] ?? null;
  }
}
