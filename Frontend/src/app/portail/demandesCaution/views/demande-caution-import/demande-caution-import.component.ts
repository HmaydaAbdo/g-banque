import { CommonModule } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { Component, HostListener, OnDestroy, OnInit, inject } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { ButtonModule } from 'primeng/button';
import { TagModule } from 'primeng/tag';
import { CompteAReboursComponent } from '../../components/compte-a-rebours/compte-a-rebours.component';
import { FicheDemandeComponent } from '../../components/fiche-demande/fiche-demande.component';
import { TooltipModule } from 'primeng/tooltip';
import { forkJoin } from 'rxjs';
import {
  CompteARebours,
  DateSouhaiteeProposee,
  DemandeCautionCreateDto,
  DemandeCautionResponseDto,
  LIBELLES_MODE_DEPOT,
  ModeDepot,
  OPTIONS_MODE_DEPOT,
} from '../../dtos/demande-caution-create.dto';
import {
  DecisionDoublon,
  DoublonImport,
  LigneBrouillon,
  LigneImport,
  LigneLot,
  ModeleCaution,
  ResultatAnalyseImport,
} from '../../dtos/demande-caution-import.dto';
import { DemandeCautionService } from '../../services/demande-caution.service';
import { CircuitDemandeService } from '../../services/circuit-demande.service';

const CLE_BROUILLON = 'gbanque.import-demandes-caution';
const TAILLE_MAX_FICHIER = 30 * 1024 * 1024;

type Etape = 1 | 2 | 3 | 4;

/** Champ de la ligne concerné par une erreur. */
type ChampLigne = 'reference' | 'nom' | 'budget' | 'ville' | 'maitre' | 'ouverture' | 'montant' | 'souhaitee' | 'modele' | 'depot' | 'exemple';

/** Champs venus du fichier : ils se corrigent dans la fiche de la ligne, pas dans le tableau. */
const CHAMPS_FICHIER: ChampLigne[] = ['reference', 'nom', 'budget', 'ville', 'maitre', 'ouverture', 'montant'];

/** Données d'une ligne : celles que regardent les règles de complétude, et celles que la fiche modifie (sur une copie). */
type DonneesLigne = Pick<LigneBrouillon,
  'referenceContexte' | 'nomMarche' | 'villeExecution' | 'dateOuverture' | 'montantMarche' | 'montantCaution' | 'maitreOuvrage'
  | 'dateSouhaitee' | 'modeleCaution' | 'modeDepot' | 'exemple'>;

/** État d'une ligne à l'étape « Compléter » : la première chose à régler, dans l'ordre des colonnes du tableau. */
export type EtatLigne = 'exclue' | 'anomalie' | 'souhaitee' | 'modele' | 'depot' | 'exemple' | 'complete';

export const LIBELLES_ETAT_LIGNE: Record<EtatLigne, string> = {
  exclue: 'Exclue',
  anomalie: 'Anomalie à corriger',
  souhaitee: 'Date souhaitée à revoir',
  modele: 'Modèle à choisir',
  depot: 'Mode de dépôt à choisir',
  exemple: 'Exemple à joindre',
  complete: 'Complète',
};

interface ErreurLigne {
  champ: ChampLigne;
  message: string;
}

/** Ce qui empêche encore de créer une ligne, à l'issue du contrôle de l'étape 4. */
interface Probleme {
  ligne: LigneBrouillon;
  erreurs: string[];
  doublon: DoublonImport | null;
}

interface Brouillon {
  resultat: ResultatAnalyseImport;
  lignes: LigneBrouillon[];
  etape: Etape;
}

function aujourdhui(): string {
  return new Date().toLocaleDateString('en-CA');
}

/**
 * Assistant d'import Excel des demandes de caution (GBAN-74 : cautions provisoires uniquement). Quatre étapes :
 * importer le fichier, contrôler (anomalies, doublons), compléter les lignes dans un tableau pleine largeur, créer.
 */
@Component({
  selector: 'app-demande-caution-import',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink, ButtonModule, TagModule, TooltipModule, CompteAReboursComponent, FicheDemandeComponent],
  templateUrl: './demande-caution-import.component.html',
  styleUrl: './demande-caution-import.component.scss',
})
export class DemandeCautionImportComponent implements OnInit, OnDestroy {
  private readonly service = inject(DemandeCautionService);
  private readonly circuit = inject(CircuitDemandeService);

  readonly modesDepot = OPTIONS_MODE_DEPOT;
  readonly libellesEtat = LIBELLES_ETAT_LIGNE;

  etape: Etape = 1;
  chargement = false;
  survol = false;
  nomFichier: string | null = null;
  erreurFichier: string | null = null;

  resultat: ResultatAnalyseImport | null = null;
  lignes: LigneBrouillon[] = [];
  /** Étape 2 : n'afficher que les lignes qui demandent l'attention de l'utilisateur. */
  seulementAExaminer = true;
  /** Étape 3 : n'afficher que les lignes qui restent à compléter. */
  seulementACompleter = false;
  /** Étape 3 : date souhaitée proposée par le serveur pour chaque date d'ouverture du fichier. */
  propositions: Record<string, DateSouhaiteeProposee> = {};
  /** Étape 3 : ligne ouverte dans sa fiche, et la copie de ses données en cours de modification. */
  enEdition: LigneBrouillon | null = null;
  ficheEdition: DonneesLigne | null = null;
  /** Étape 4 : problèmes relevés par le contrôle du serveur, et résultat de la création. */
  problemes: Probleme[] = [];
  echecCreation = false;
  creees: DemandeCautionResponseDto[] | null = null;
  brouillonRepris = false;

  get idsCreees(): number[] { return (this.creees ?? []).map(d => d.id); }

  /** Télécharge le document interne (PDF généré par le serveur) de ces demandes, toutes ou une seule ; rien n'est enregistré. */
  telecharger(ids: number[]): void {
    this.circuit.telechargerDocument(ids).subscribe();
  }

  ngOnInit(): void {
    this.reprendreBrouillon();
  }

  ngOnDestroy(): void {
    this.sauvegarder();
  }

  @HostListener('window:beforeunload')
  avantFermeture(): void {
    this.sauvegarder();
  }

  // ── Étape 1 : fichier ────────────────────────────────────────────────────

  choisirFichier(event: Event): void {
    const champ = event.target as HTMLInputElement;
    const fichier = champ.files?.[0];
    champ.value = '';
    if (fichier) this.analyser(fichier);
  }

  deposerFichier(event: DragEvent): void {
    event.preventDefault();
    this.survol = false;
    const fichier = event.dataTransfer?.files?.[0];
    if (fichier) this.analyser(fichier);
  }

  survoler(event: DragEvent, actif: boolean): void {
    event.preventDefault();
    this.survol = actif;
  }

  telechargerModele(): void {
    this.service.telechargerModele().subscribe(blob => {
      const lien = document.createElement('a');
      lien.href = URL.createObjectURL(blob);
      lien.download = 'modele-import-demandes-caution.xlsx';
      lien.click();
      URL.revokeObjectURL(lien.href);
    });
  }

  private analyser(fichier: File): void {
    this.erreurFichier = null;
    if (!fichier.name.toLowerCase().endsWith('.xlsx')) {
      this.erreurFichier = 'Seuls les classeurs Excel au format .xlsx sont acceptés. Enregistrez votre fichier en « Classeur Excel (.xlsx) ».';
      return;
    }
    if (fichier.size > TAILLE_MAX_FICHIER) {
      this.erreurFichier = 'Le fichier dépasse 30 Mo. Supprimez les lignes vides sous les données, puis réessayez.';
      return;
    }
    this.nomFichier = fichier.name;
    this.chargement = true;
    this.service.analyserFichier(fichier).subscribe({
      next: resultat => {
        this.chargement = false;
        if (!resultat.lignes.length) {
          this.erreurFichier = 'Aucune ligne de demande n’a été trouvée dans ce fichier.';
          return;
        }
        this.resultat = resultat;
        this.lignes = resultat.lignes.map(ligne => this.versBrouillon(ligne));
        this.aller(2);
      },
      error: (erreur: HttpErrorResponse) => {
        this.chargement = false;
        this.erreurFichier = this.messageErreurFichier(erreur);
      },
    });
  }

  /** Explique en français simple pourquoi le fichier est refusé : message du serveur quand il y en a un. */
  private messageErreurFichier(erreur: HttpErrorResponse): string {
    if (erreur.status === 413) {
      return 'Le fichier est trop lourd pour être envoyé (30 Mo maximum). Supprimez les lignes vides sous vos données, puis réessayez.';
    }
    if (erreur.status === 0) {
      return 'Le serveur est injoignable. Vérifiez votre connexion puis réessayez.';
    }
    const message = erreur.error?.message;
    if (erreur.status === 400 && typeof message === 'string' && message.trim()) {
      return message;
    }
    return 'Le fichier n’a pas pu être lu. Réessayez ; si le problème continue, contactez l’administrateur.';
  }

  private versBrouillon(ligne: LigneImport): LigneBrouillon {
    return {
      origine: ligne,
      exclue: false,
      decisionDoublon: ligne.doublon ? null : 'garder',
      referenceDecidee: null,
      referenceContexte: ligne.numeroAppelOffres,
      nomMarche: ligne.objet,
      montantMarche: ligne.budget,
      villeExecution: ligne.villeExecution,
      dateOuverture: ligne.dateOuverture,
      maitreOuvrage: ligne.maitreOuvrage,
      montantCaution: ligne.montantDemande,
      dateSouhaitee: ligne.dateSouhaitee,
      modeleCaution: null,
      modeDepot: null,
      exemple: null,
    };
  }

  recommencer(): void {
    this.viderBrouillon();
    this.resultat = null;
    this.lignes = [];
    this.nomFichier = null;
    this.erreurFichier = null;
    this.problemes = [];
    this.echecCreation = false;
    this.brouillonRepris = false;
    this.propositions = {};
    this.fermerFiche();
    this.etape = 1;
  }

  // ── Étape 2 : contrôle ───────────────────────────────────────────────────

  get actives(): LigneBrouillon[] {
    return this.lignes.filter(ligne => !ligne.exclue);
  }

  get nbAnomalies(): number {
    return this.lignes.filter(ligne => ligne.origine.anomalies.length > 0).length;
  }

  get nbDoublons(): number {
    return this.lignes.filter(ligne => ligne.origine.doublon !== null).length;
  }

  get doublonsEnAttente(): number {
    return this.actives.filter(ligne => ligne.origine.doublon !== null && ligne.decisionDoublon === null).length;
  }

  aExaminer(ligne: LigneBrouillon): boolean {
    const origine = ligne.origine;
    return origine.anomalies.length > 0 || origine.doublon !== null;
  }

  get lignesAffichees(): LigneBrouillon[] {
    return this.seulementAExaminer ? this.lignes.filter(ligne => this.aExaminer(ligne)) : this.lignes;
  }

  get nbMasquees(): number {
    return this.lignes.length - this.lignesAffichees.length;
  }

  decider(ligne: LigneBrouillon, decision: DecisionDoublon): void {
    ligne.decisionDoublon = decision;
    ligne.exclue = decision === 'exclure';
    ligne.referenceDecidee = ligne.referenceContexte;
    this.sauvegarder();
  }

  basculerExclusion(ligne: LigneBrouillon): void {
    ligne.exclue = !ligne.exclue;
    if (ligne.origine.doublon) {
      ligne.decisionDoublon = ligne.exclue ? 'exclure' : 'garder';
      ligne.referenceDecidee = ligne.referenceContexte;
    }
    this.sauvegarder();
  }

  /** Après le contrôle du serveur, un doublon est à trancher s'il est nouveau ou si la référence a changé depuis. */
  doublonATrancher(probleme: Probleme): boolean {
    return probleme.doublon !== null
      && (probleme.ligne.decisionDoublon === null || probleme.ligne.referenceDecidee !== probleme.ligne.referenceContexte);
  }

  // ── Étape 3 : compléter ──────────────────────────────────────────────────

  get delai(): number {
    return this.resultat?.delaiJoursOuvres ?? 0;
  }

  get nbIncompletes(): number {
    return this.actives.filter(ligne => this.erreursLigne(ligne).length > 0).length;
  }

  get nbCompletes(): number {
    return this.actives.length - this.nbIncompletes;
  }

  /** Lignes du tableau, triées par date d'ouverture : la plus proche en premier, les lignes sans date à la fin. */
  get lignesTableau(): LigneBrouillon[] {
    const triees = [...this.lignes].sort((a, b) =>
      (a.dateOuverture ?? '9999-12-31').localeCompare(b.dateOuverture ?? '9999-12-31') || a.origine.ligne - b.origine.ligne);
    return this.seulementACompleter ? triees.filter(ligne => !ligne.exclue && this.erreursLigne(ligne).length > 0) : triees;
  }

  /** Mêmes règles que le serveur ; le serveur les revérifie avant toute création. */
  private erreursDetail(ligne: DonneesLigne): ErreurLigne[] {
    const erreurs: ErreurLigne[] = [];
    const ajouter = (champ: ChampLigne, message: string): void => { erreurs.push({ champ, message }); };
    if (!ligne.referenceContexte.trim()) ajouter('reference', 'Le numéro de l’appel d’offres est obligatoire.');
    else if (ligne.referenceContexte.length > 100) ajouter('reference', 'Le numéro de l’appel d’offres dépasse 100 caractères.');
    if (!ligne.nomMarche.trim()) ajouter('nom', 'L’objet de l’appel d’offres est obligatoire.');
    else if (ligne.nomMarche.length > 255) ajouter('nom', 'L’objet dépasse 255 caractères.');
    if (!ligne.montantMarche || ligne.montantMarche <= 0) ajouter('budget', 'Le budget doit être supérieur à zéro.');
    if (!ligne.villeExecution.trim()) ajouter('ville', 'La ville d’exécution est obligatoire.');
    else if (ligne.villeExecution.length > 100) ajouter('ville', 'La ville dépasse 100 caractères.');
    if (!ligne.maitreOuvrage.trim()) ajouter('maitre', 'Le maître d’ouvrage est obligatoire.');
    else if (ligne.maitreOuvrage.length > 255) ajouter('maitre', 'Le maître d’ouvrage dépasse 255 caractères.');
    if (!ligne.dateOuverture) ajouter('ouverture', 'La date d’ouverture est obligatoire pour un appel d’offres.');
    if (!ligne.montantCaution || ligne.montantCaution <= 0) ajouter('montant', 'Le montant de la caution doit être supérieur à zéro.');
    if (!ligne.dateSouhaitee) ajouter('souhaitee', 'La date souhaitée de réception est obligatoire.');
    else if (ligne.dateSouhaitee < aujourdhui()) ajouter('souhaitee', 'La date souhaitée ne peut pas être passée.');
    else if (ligne.dateOuverture && ligne.dateSouhaitee >= ligne.dateOuverture) ajouter('souhaitee', 'La date souhaitée doit être antérieure à la date d’ouverture.');
    if (!ligne.modeDepot) ajouter('depot', 'Choisissez le mode de dépôt (électronique ou physique).');
    if (!ligne.modeleCaution) ajouter('modele', 'Choisissez le modèle de caution.');
    else if (ligne.modeleCaution === 'SPECIFIQUE' && !ligne.exemple) ajouter('exemple', 'Joignez l’exemple du modèle spécifique.');
    return erreurs;
  }

  erreursLigne(ligne: LigneBrouillon): string[] {
    return this.erreursDetail(ligne).map(erreur => erreur.message);
  }

  /** Vrai si ce champ de la ligne reste à renseigner ou à corriger : il est alors signalé dans le tableau. */
  aCompleter(ligne: LigneBrouillon, champ: ChampLigne): boolean {
    return !ligne.exclue && this.erreursDetail(ligne).some(erreur => erreur.champ === champ);
  }

  etat(ligne: LigneBrouillon): EtatLigne {
    if (ligne.exclue) return 'exclue';
    const champs = this.erreursDetail(ligne).map(erreur => erreur.champ);
    if (champs.some(champ => CHAMPS_FICHIER.includes(champ))) return 'anomalie';
    for (const champ of ['souhaitee', 'modele', 'depot', 'exemple'] as const) {
      if (champs.includes(champ)) return champ;
    }
    return 'complete';
  }

  /** Sévérité du badge d'état : vert complète, rouge anomalie, orange choix restant, gris exclue. */
  severiteEtat(ligne: LigneBrouillon): 'success' | 'danger' | 'warning' | 'secondary' {
    const etat = this.etat(ligne);
    return etat === 'complete' ? 'success' : etat === 'anomalie' ? 'danger' : etat === 'exclue' ? 'secondary' : 'warning';
  }

  /** Compte à rebours de la ligne, calculé par le serveur avec la date souhaitée proposée pour son ouverture (GBAN-81). */
  compteARebours(ligne: LigneBrouillon): CompteARebours | null {
    return (ligne.dateOuverture && this.propositions[ligne.dateOuverture]?.compteARebours) || null;
  }

  /**
   * Urgence déduite de la proposition du serveur pour l'ouverture de la ligne (règle GBAN-80) : la date souhaitée
   * est postérieure à « ouverture − N jours ouvrés », ou ce délai n'est déjà plus tenable.
   */
  estUrgente(ligne: LigneBrouillon): boolean {
    const proposition = ligne.dateOuverture ? this.propositions[ligne.dateOuverture] : undefined;
    return !!proposition && !!ligne.dateSouhaitee && (proposition.urgente || ligne.dateSouhaitee > proposition.dateSouhaitee);
  }

  /** Note sous la date souhaitée : d'où vient la date proposée, ou pourquoi la demande est urgente. */
  noteDate(ligne: LigneBrouillon): string {
    const proposition = ligne.dateOuverture ? this.propositions[ligne.dateOuverture] : undefined;
    if (!proposition || !ligne.dateSouhaitee || this.aCompleter(ligne, 'souhaitee')) return '';
    if (proposition.urgente) return `Délai de ${this.delai} jours ouvrés impossible : demande urgente`;
    if (ligne.dateSouhaitee > proposition.dateSouhaitee) return `Moins de ${this.delai} jours ouvrés avant l’ouverture : demande urgente`;
    return ligne.dateSouhaitee === proposition.dateSouhaitee ? `Ouverture − ${this.delai} jours ouvrés` : '';
  }

  /** Demande au serveur la date souhaitée proposée pour chaque date d'ouverture qu'il n'a pas encore donnée. */
  private chargerPropositions(): void {
    const ouvertures = [...new Set(this.lignes.map(ligne => ligne.dateOuverture).filter((date): date is string => !!date))]
      .filter(date => !this.propositions[date]);
    if (!ouvertures.length) return;
    forkJoin(ouvertures.map(date => this.service.proposerDateSouhaitee(date))).subscribe({
      next: propositions => ouvertures.forEach((date, i) => this.propositions[date] = propositions[i]),
      // Sans proposition, le tableau reste utilisable : seules les notes et l'urgence ne s'affichent pas.
      error: () => undefined,
    });
  }

  /** Montant lisible : « 44 512 054,80 ». */
  montantLisible(valeur: number | null): string {
    return valeur && valeur > 0 ? new Intl.NumberFormat('fr-FR', { minimumFractionDigits: 2, maximumFractionDigits: 2 }).format(valeur) : '—';
  }

  modeleChange(ligne: LigneBrouillon): void {
    if (ligne.modeleCaution !== 'SPECIFIQUE') ligne.exemple = null;
    this.sauvegarder();
  }

  choisirExemple(ligne: LigneBrouillon, event: Event): void {
    ligne.exemple = (event.target as HTMLInputElement).files?.[0] ?? null;
  }

  // ── Fiche de la ligne (fenêtre modifiable) ──

  /** Ouvre la fiche de la ligne sur une copie de ses données : rien ne change avant « Appliquer ». */
  ouvrirFiche(ligne: LigneBrouillon): void {
    if (ligne.exclue) return;
    this.enEdition = ligne;
    this.ficheEdition = {
      referenceContexte: ligne.referenceContexte,
      nomMarche: ligne.nomMarche,
      villeExecution: ligne.villeExecution,
      dateOuverture: ligne.dateOuverture,
      montantMarche: ligne.montantMarche,
      montantCaution: ligne.montantCaution,
      maitreOuvrage: ligne.maitreOuvrage,
      dateSouhaitee: ligne.dateSouhaitee,
      modeleCaution: ligne.modeleCaution,
      modeDepot: ligne.modeDepot,
      exemple: ligne.exemple,
    };
  }

  fermerFiche(): void {
    this.enEdition = null;
    this.ficheEdition = null;
  }

  /** Ce qui reste à corriger ou à renseigner dans la copie en cours de modification. */
  get erreursFiche(): string[] {
    return this.ficheEdition ? this.erreursDetail(this.ficheEdition).map(erreur => erreur.message) : [];
  }

  /** Explication de la date souhaitée de la copie (même règle que dans le tableau). */
  get noteFiche(): string {
    return this.enEdition && this.ficheEdition ? this.noteDate({ ...this.enEdition, ...this.ficheEdition }) : '';
  }

  get ficheUrgente(): boolean {
    return !!this.enEdition && !!this.ficheEdition && this.estUrgente({ ...this.enEdition, ...this.ficheEdition });
  }

  /**
   * Reporte la copie sur la ligne. Une nouvelle date d'ouverture fait reproposer la date souhaitée par le serveur,
   * sauf si l'utilisateur a lui-même changé la date souhaitée dans la fiche.
   */
  appliquerFiche(): void {
    const ligne = this.enEdition;
    const fiche = this.ficheEdition;
    if (!ligne || !fiche) return;
    const ouvertureChangee = fiche.dateOuverture !== ligne.dateOuverture;
    const souhaiteeChoisie = fiche.dateSouhaitee !== ligne.dateSouhaitee;
    Object.assign(ligne, fiche);
    this.fermerFiche();
    this.sauvegarder();
    if (ouvertureChangee && !souhaiteeChoisie && ligne.dateOuverture) {
      const ouverture = ligne.dateOuverture;
      this.service.proposerDateSouhaitee(ouverture).subscribe(proposition => {
        this.propositions[ouverture] = proposition;
        if (ligne.dateOuverture === ouverture) {
          ligne.dateSouhaitee = proposition.dateSouhaitee;
          this.sauvegarder();
        }
      });
    } else if (ouvertureChangee) {
      this.chargerPropositions();
    }
  }

  libelleDepot(mode: ModeDepot | null): string {
    return mode ? LIBELLES_MODE_DEPOT[mode] : 'Mode à choisir';
  }

  libelleModele(modele: ModeleCaution | null): string {
    return modele === 'STANDARD' ? 'Modèle standard' : modele === 'SPECIFIQUE' ? 'Modèle spécifique' : 'Modèle à choisir';
  }

  // ── Navigation entre étapes ──────────────────────────────────────────────

  aller(etape: Etape): void {
    if (etape === 3) this.chargerPropositions();
    if (etape === 4) {
      this.problemes = [];
      this.echecCreation = false;
    }
    this.etape = etape;
    this.sauvegarder();
  }

  /** Depuis le récapitulatif : retour au tableau, la ligne ouverte dans sa fiche. */
  corriger(ligne: LigneBrouillon): void {
    this.aller(3);
    this.ouvrirFiche(ligne);
  }

  // ── Étape 4 : récapitulatif et création ──────────────────────────────────

  get montantTotal(): number {
    return this.actives.reduce((total, ligne) => total + (ligne.montantCaution ?? 0), 0);
  }

  get peutCreer(): boolean {
    return this.actives.length > 0 && !this.chargement;
  }

  private versDemande(ligne: LigneBrouillon): DemandeCautionCreateDto {
    return {
      referenceContexte: ligne.referenceContexte.trim(),
      nomMarche: ligne.nomMarche.trim(),
      montantMarche: Number(ligne.montantMarche),
      fournisseur: null,
      typeCaution: 'PROVISOIRE',
      montantCaution: Number(ligne.montantCaution),
      maitreOuvrage: ligne.maitreOuvrage.trim(),
      dateSouhaitee: ligne.dateSouhaitee as string,
      villeExecution: ligne.villeExecution.trim(),
      dateOuverture: ligne.dateOuverture,
      marcheId: null,
      modeleCaution: ligne.modeleCaution as ModeleCaution,
      modeDepot: ligne.modeDepot as ModeDepot,
    };
  }

  /** Contrôle complet par le serveur, puis création en une seule transaction : tout passe, ou rien n'est enregistré. */
  creer(): void {
    if (!this.peutCreer) return;
    this.echecCreation = false;
    const actifs = this.actives;
    const locaux = actifs
      .map(ligne => ({ ligne, erreurs: this.erreursLigne(ligne), doublon: null }))
      .filter(probleme => probleme.erreurs.length > 0);
    if (locaux.length) {
      this.problemes = locaux;
      return;
    }
    this.chargement = true;
    const lot: LigneLot[] = actifs.map(ligne => ({ demande: this.versDemande(ligne), exempleJoint: ligne.exemple !== null && ligne.modeleCaution === 'SPECIFIQUE' }));
    this.service.controlerLot(lot).subscribe({
      next: controles => {
        this.problemes = controles
          .map(controle => ({ ligne: actifs[controle.index], erreurs: controle.erreurs, doublon: controle.doublon }))
          .filter(probleme => probleme.erreurs.length > 0 || this.doublonATrancher(probleme));
        if (this.problemes.length) {
          this.chargement = false;
          return;
        }
        this.enregistrer(actifs);
      },
      error: () => this.chargement = false,
    });
  }

  private enregistrer(actifs: LigneBrouillon[]): void {
    const demandes = actifs.map(ligne => this.versDemande(ligne));
    const exemples = actifs.map(ligne => ligne.modeleCaution === 'SPECIFIQUE' ? ligne.exemple : null);
    this.service.creerLot(demandes, exemples).subscribe({
      next: creees => {
        this.chargement = false;
        this.creees = creees;
        this.viderBrouillon();
      },
      error: () => {
        this.chargement = false;
        this.echecCreation = true;
      },
    });
  }

  // ── Brouillon (session du navigateur ; les fichiers joints ne sont pas conservés) ──

  sauvegarder(): void {
    if (!this.resultat || this.creees) return;
    const brouillon: Brouillon = {
      resultat: this.resultat,
      lignes: this.lignes.map(ligne => ({ ...ligne, exemple: null })),
      etape: this.etape,
    };
    try {
      sessionStorage.setItem(CLE_BROUILLON, JSON.stringify(brouillon));
    } catch {
      // stockage indisponible : l'assistant fonctionne sans brouillon
    }
  }

  private reprendreBrouillon(): void {
    try {
      const brut = sessionStorage.getItem(CLE_BROUILLON);
      if (!brut) return;
      const brouillon = JSON.parse(brut) as Brouillon;
      if (!brouillon.lignes?.length) return;
      this.resultat = brouillon.resultat;
      this.lignes = brouillon.lignes;
      this.etape = brouillon.etape;
      this.brouillonRepris = true;
      if (this.etape === 3) this.chargerPropositions();
    } catch {
      this.viderBrouillon();
    }
  }

  private viderBrouillon(): void {
    try {
      sessionStorage.removeItem(CLE_BROUILLON);
    } catch {
      // rien à nettoyer
    }
  }
}
