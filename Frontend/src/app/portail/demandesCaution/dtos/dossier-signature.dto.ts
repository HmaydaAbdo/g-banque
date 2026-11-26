import { DemandeCautionResponseDto } from './demande-caution-create.dto';

export type StatutDemande = 'A_SIGNER_DT' | 'A_SIGNER_DAF' | 'A_RECUPERER_SECRETARIAT';

export interface ScanDossier {
  nomFichier: string;
  typeContenu: string;
  deposePar: string;
  deposeLe: string;
}

export interface EnvoiEmailBanque {
  id: number;
  demandeId: number;
  banqueId: number;
  banqueNom: string;
  destinataires: string;
  copies: string | null;
  objet: string;
  envoyePar: string;
  envoyeLe: string;
}

/** Document de signature : l'impression regroupant une ou plusieurs demandes, ses scans et ses courriers. */
export interface DossierSignature {
  id: number;
  statut: StatutDemande;
  creePar: string;
  createdAt: string;
  total: number;
  demandes: DemandeCautionResponseDto[];
  scanDt: ScanDossier | null;
  scanSigne: ScanDossier | null;
  envois: EnvoiEmailBanque[];
}

export interface AffectationBanque {
  demandeId: number;
  banqueId: number | null;
}

/** Situation de la ligne de caution consommée par une demande chez la banque choisie. */
export interface DisponibiliteLigne {
  demandeId: number;
  banqueId: number;
  banqueNom: string;
  ligneTrouvee: boolean;
  typeLigne: 'GENERALE' | 'SPECIFIQUE' | null;
  natureLibelle: string;
  plafond: number | null;
  encoursActuel: number | null;
  disponibleAvant: number | null;
  montantDemande: number;
  disponibleApres: number | null;
  depassement: boolean;
  message: string | null;
}

export interface ApercuCourrier {
  demandeId: number;
  banqueId: number;
  banqueNom: string;
  objet: string;
  corpsHtml: string;
  piecesJointes: string[];
  dejaEnvoye: boolean;
  /** Adresses de la fiche de la banque. */
  destinatairesSuggeres: string;
  /** Adresses mises en copie par défaut (paramétrage du serveur). */
  copiesSuggerees: string;
}

/** Libellés des états du circuit, partagés par la liste, le Kanban et le document. */
export const LIBELLES_STATUT: Record<StatutDemande, string> = {
  A_SIGNER_DT: 'À signer DT',
  A_SIGNER_DAF: 'À signer DAF',
  A_RECUPERER_SECRETARIAT: 'À récupérer par secrétariat',
};

export const STATUTS_DU_CIRCUIT: StatutDemande[] = ['A_SIGNER_DT', 'A_SIGNER_DAF', 'A_RECUPERER_SECRETARIAT'];

/** Ce qui reste à faire dans chaque état, partagé par le Kanban et les indicateurs des tableaux de bord. */
export const AIDES_STATUT: Record<StatutDemande, string> = {
  A_SIGNER_DT: 'Demande enregistrée, document à télécharger, imprimer et faire signer par la DT',
  A_SIGNER_DAF: 'Signée par la DT : la DAF choisit la banque et signe',
  A_RECUPERER_SECRETARIAT: 'Signée par la DT et la DAF : le secrétariat remet la demande au coursier',
};
