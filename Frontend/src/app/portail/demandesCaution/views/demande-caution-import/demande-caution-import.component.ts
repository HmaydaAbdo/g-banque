import { CommonModule } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { Component, HostListener, OnDestroy, OnInit, inject } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { ButtonModule } from 'primeng/button';
import { DemandeCautionCreateDto, DemandeCautionResponseDto, LIBELLES_MODE_DEPOT, ModeDepot, OPTIONS_MODE_DEPOT } from '../../dtos/demande-caution-create.dto';
import {
  DecisionDoublon,
  DoublonImport,
  LigneBrouillon,
  LigneImport,
  LigneLot,
  ModeleCaution,
  ResultatAnalyseImport,
  TypeCaution,
} from '../../dtos/demande-caution-import.dto';
import { DemandeCautionService } from '../../services/demande-caution.service';
import { DossierSignatureService } from '../../services/dossier-signature.service';
import { MarcheResponseDTO } from '../../../Marches/dtos/marche-response.dto';
import { SelectMarcheComponent } from '../../../Marches/components/select-marche/select-marche.component';

const CLE_BROUILLON = 'gbanque.import-demandes-caution';
const TAILLE_MAX_FICHIER = 30 * 1024 * 1024;

type Etape = 1 | 2 | 3 | 4;

/** Ce qui empêche encore de créer une ligne, à l'issue du contrôle de l'étape 4. */
/** Champ de la ligne concerné par une erreur (sert à surligner le champ à renseigner). */
type ChampLigne = 'nature' | 'marche' | 'reference' | 'nom' | 'budget' | 'ville' | 'maitre' | 'ouverture' | 'montant' | 'souhaitee' | 'modele' | 'depot' | 'exemple';

interface ErreurLigne {
  champ: ChampLigne;
  message: string;
}

interface Probleme {
  ligne: LigneBrouillon;
  erreurs: string[];
  doublon: DoublonImport | null;
}

interface Brouillon {
  resultat: ResultatAnalyseImport;
  lignes: LigneBrouillon[];
  etape: Etape;
  index: number;
}

function aujourdhui(): string {
  return new Date().toLocaleDateString('en-CA');
}

@Component({
  selector: 'app-demande-caution-import',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink, ButtonModule, SelectMarcheComponent],
  templateUrl: './demande-caution-import.component.html',
  styleUrl: './demande-caution-import.component.scss',
})
export class DemandeCautionImportComponent implements OnInit, OnDestroy {
  private readonly service = inject(DemandeCautionService);
  private readonly dossiers = inject(DossierSignatureService);
  private readonly router = inject(Router);

  readonly natures: { label: string; value: TypeCaution }[] = [
    { label: 'Caution provisoire', value: 'PROVISOIRE' },
    { label: 'Caution définitive', value: 'DEFINITIVE' },
    { label: 'Caution de restitution d’avance', value: 'AVANCE' },
    { label: 'Retenue de garantie', value: 'RETENUE_GARANTIE' },
  ];

  etape: Etape = 1;
  chargement = false;
  survol = false;
  nomFichier: string | null = null;
  erreurFichier: string | null = null;

  resultat: ResultatAnalyseImport | null = null;
  lignes: LigneBrouillon[] = [];
  /** Étape 2 : n'afficher que les lignes qui demandent l'attention de l'utilisateur. */
  seulementAExaminer = true;
  /** Étape 3 : ligne en cours d'édition (indice dans `lignes`). */
  index = 0;
  /** Étape 4 : problèmes relevés par le contrôle du serveur, et résultat de la création. */
  problemes: Probleme[] = [];
  echecCreation = false;
  creees: DemandeCautionResponseDto[] | null = null;
  brouillonRepris = false;

  get idsCreees(): number[] { return (this.creees ?? []).map(d => d.id); }

  /** Ouvre le document de signature de ces demandes (toutes, ou une seule) et télécharge son PDF généré par le serveur. */
  telecharger(ids: number[]): void {
    this.dossiers.ouvrirEtTelecharger(ids).subscribe(dossier => this.router.navigate(['/portail/demandes-caution/dossier', dossier.id]));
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
      typeCaution: null,
      marcheId: null,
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
    this.etape = 1;
    this.index = 0;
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

  get courante(): LigneBrouillon {
    return this.lignes[this.index];
  }

  get estAppelOffres(): boolean {
    return this.courante.typeCaution === 'PROVISOIRE';
  }

  get libelles(): { reference: string; nom: string; montant: string } {
    return this.estAppelOffres || this.courante.typeCaution === null
      ? { reference: 'N° de l’appel d’offres', nom: 'Objet de l’appel d’offres', montant: 'Budget (MAD)' }
      : { reference: 'Numéro du marché', nom: 'Nom du marché', montant: 'Montant du marché (MAD)' };
  }

  get nbIncompletes(): number {
    return this.actives.filter(ligne => this.erreursLigne(ligne).length > 0).length;
  }

  get nbCompletes(): number {
    return this.actives.length - this.nbIncompletes;
  }

  /** Mêmes règles que le serveur ; le serveur les revérifie avant toute création. */
  private erreursDetail(ligne: LigneBrouillon): ErreurLigne[] {
    const erreurs: ErreurLigne[] = [];
    const ajouter = (champ: ChampLigne, message: string): void => { erreurs.push({ champ, message }); };
    if (!ligne.typeCaution) ajouter('nature', 'Choisissez la nature de la caution.');
    const appelOffres = ligne.typeCaution === 'PROVISOIRE';
    if (ligne.typeCaution && !appelOffres && ligne.marcheId === null) ajouter('marche', 'Sélectionnez le marché G-Banque.');
    if (!ligne.referenceContexte.trim()) ajouter('reference', appelOffres ? 'Le numéro de l’appel d’offres est obligatoire.' : 'La référence est obligatoire.');
    else if (ligne.referenceContexte.length > 100) ajouter('reference', 'La référence dépasse 100 caractères.');
    if (!ligne.nomMarche.trim()) ajouter('nom', 'L’objet ou le nom du marché est obligatoire.');
    else if (ligne.nomMarche.length > 255) ajouter('nom', 'L’objet dépasse 255 caractères.');
    if (!ligne.montantMarche || ligne.montantMarche <= 0) ajouter('budget', 'Le budget ou montant du marché doit être supérieur à zéro.');
    if (!ligne.villeExecution.trim()) ajouter('ville', 'La ville d’exécution est obligatoire.');
    else if (ligne.villeExecution.length > 100) ajouter('ville', 'La ville dépasse 100 caractères.');
    if (!ligne.maitreOuvrage.trim()) ajouter('maitre', 'Le maître d’ouvrage est obligatoire.');
    else if (ligne.maitreOuvrage.length > 255) ajouter('maitre', 'Le maître d’ouvrage dépasse 255 caractères.');
    if (appelOffres && !ligne.dateOuverture) ajouter('ouverture', 'La date d’ouverture est obligatoire pour un appel d’offres.');
    if (!ligne.montantCaution || ligne.montantCaution <= 0) ajouter('montant', 'Le montant demandé doit être supérieur à zéro.');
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

  /** Vrai si le champ de la ligne en cours reste à renseigner ou à corriger : il est alors surligné. */
  aCompleter(champ: ChampLigne): boolean {
    return this.erreursDetail(this.courante).some(erreur => erreur.champ === champ);
  }

  /** Montant lisible (« 44 512 054,80 MAD ») affiché sous un champ numérique. */
  montantLisible(valeur: number | null): string | null {
    return valeur && valeur > 0 ? `${new Intl.NumberFormat('fr-FR', { minimumFractionDigits: 2, maximumFractionDigits: 2 }).format(valeur)} MAD` : null;
  }

  ouvrirLigne(i: number): void {
    this.index = i;
    this.sauvegarder();
  }

  deplacer(sens: 1 | -1): void {
    for (let i = this.index + sens; i >= 0 && i < this.lignes.length; i += sens) {
      if (!this.lignes[i].exclue) {
        this.ouvrirLigne(i);
        return;
      }
    }
  }

  get aPrecedente(): boolean {
    return this.lignes.some((ligne, i) => i < this.index && !ligne.exclue);
  }

  get aSuivante(): boolean {
    return this.lignes.some((ligne, i) => i > this.index && !ligne.exclue);
  }

  allerProchaineIncomplete(): void {
    const i = this.lignes.findIndex((ligne, position) => position !== this.index && !ligne.exclue && this.erreursLigne(ligne).length > 0);
    if (i >= 0) this.ouvrirLigne(i);
  }

  /** Changer de nature change de contexte : appel d'offres (données du fichier) ou marché acquis (marché G-Banque). */
  natureChange(ligne: LigneBrouillon): void {
    if (ligne.typeCaution === 'PROVISOIRE') {
      const origine = ligne.origine;
      ligne.marcheId = null;
      ligne.referenceContexte = origine.numeroAppelOffres;
      ligne.nomMarche = origine.objet;
      ligne.montantMarche = origine.budget;
      ligne.maitreOuvrage = origine.maitreOuvrage;
      ligne.dateOuverture = origine.dateOuverture;
    } else {
      ligne.dateOuverture = null;
    }
    this.sauvegarder();
  }

  /** Marché choisi : ses données remplissent les champs, que l'utilisateur peut garder ou modifier. */
  marcheChange(ligne: LigneBrouillon, marche: MarcheResponseDTO | null): void {
    ligne.marcheId = marche?.id ?? null;
    if (marche) {
      ligne.referenceContexte = marche.numero;
      ligne.nomMarche = marche.nom;
      ligne.montantMarche = marche.montant;
      ligne.maitreOuvrage = marche.maitreDouvrage;
    }
    this.sauvegarder();
  }

  modeleChange(ligne: LigneBrouillon): void {
    if (ligne.modeleCaution !== 'SPECIFIQUE') ligne.exemple = null;
  }

  choisirExemple(ligne: LigneBrouillon, event: Event): void {
    ligne.exemple = (event.target as HTMLInputElement).files?.[0] ?? null;
  }

  libelleNature(type: TypeCaution | null): string {
    return this.natures.find(nature => nature.value === type)?.label ?? 'Nature à choisir';
  }

  readonly modesDepot = OPTIONS_MODE_DEPOT;

  libelleDepot(mode: ModeDepot | null): string {
    return mode ? LIBELLES_MODE_DEPOT[mode] : 'Mode à choisir';
  }

  libelleModele(modele: ModeleCaution | null): string {
    return modele === 'STANDARD' ? 'Modèle standard' : modele === 'SPECIFIQUE' ? 'Modèle spécifique' : 'Modèle à choisir';
  }

  // ── Navigation entre étapes ──────────────────────────────────────────────

  aller(etape: Etape): void {
    if (etape === 3) {
      const premiere = this.lignes.findIndex(ligne => !ligne.exclue && this.erreursLigne(ligne).length > 0);
      const courante = this.lignes[this.index];
      if (!courante || courante.exclue) {
        this.index = premiere >= 0 ? premiere : Math.max(0, this.lignes.findIndex(ligne => !ligne.exclue));
      }
    }
    if (etape === 4) {
      this.problemes = [];
      this.echecCreation = false;
    }
    this.etape = etape;
    this.sauvegarder();
  }

  corriger(ligne: LigneBrouillon): void {
    this.index = this.lignes.indexOf(ligne);
    this.aller(3);
  }

  // ── Étape 4 : récapitulatif et création ──────────────────────────────────

  get montantTotal(): number {
    return this.actives.reduce((total, ligne) => total + (ligne.montantCaution ?? 0), 0);
  }

  get peutCreer(): boolean {
    return this.actives.length > 0 && !this.chargement;
  }

  private versDemande(ligne: LigneBrouillon): DemandeCautionCreateDto {
    const appelOffres = ligne.typeCaution === 'PROVISOIRE';
    return {
      referenceContexte: ligne.referenceContexte.trim(),
      nomMarche: ligne.nomMarche.trim(),
      montantMarche: Number(ligne.montantMarche),
      typeCaution: ligne.typeCaution as TypeCaution,
      montantCaution: Number(ligne.montantCaution),
      maitreOuvrage: ligne.maitreOuvrage.trim(),
      dateSouhaitee: ligne.dateSouhaitee as string,
      villeExecution: ligne.villeExecution.trim(),
      dateOuverture: appelOffres ? ligne.dateOuverture : null,
      marcheId: appelOffres ? null : ligne.marcheId,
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

  private sauvegarder(): void {
    if (!this.resultat || this.creees) return;
    const brouillon: Brouillon = {
      resultat: this.resultat,
      lignes: this.lignes.map(ligne => ({ ...ligne, exemple: null })),
      etape: this.etape,
      index: this.index,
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
      this.index = Math.min(brouillon.index, brouillon.lignes.length - 1);
      this.brouillonRepris = true;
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
