package staport.finance.gBanque.demandesCaution.entities;

import jakarta.persistence.Column;
import jakarta.persistence.Basic;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import jakarta.persistence.Index;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.envers.Audited;
import org.hibernate.envers.NotAudited;
import staport.finance.gBanque.Bank.entities.Banque;
import staport.finance.gBanque.marches.entities.Marche;
import staport.finance.gBanque.demandesCaution.enums.ContexteDemandeCaution;
import staport.finance.gBanque.demandesCaution.enums.StatutDemandeCaution;
import staport.finance.gBanque.demandesCaution.enums.TypeCautionDemande;
import staport.finance.gBanque.demandesCaution.enums.ModeDepotCaution;
import staport.finance.gBanque.demandesCaution.enums.ModeleCautionDemande;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

/** Demande interne enregistrée par un membre du département Marchés. */
@Entity
@Audited
@Table(name = "demande_caution", indexes = {
        @Index(name = "idx_demande_caution_statut", columnList = "statut"),
        @Index(name = "idx_demande_caution_created_at", columnList = "created_at")
})
public class DemandeCaution {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private ContexteDemandeCaution contexte;

    @Column(name = "reference_contexte", nullable = false, length = 100)
    private String referenceContexte;

    @Column(name = "nom_marche", nullable = false, length = 255)
    private String nomMarche;

    /** Montant du marché ou budget de l'appel d'offres ; absent pour une caution diverse (fournisseur). */
    @Column(name = "montant_marche", precision = 19, scale = 2)
    private BigDecimal montantMarche;

    /** Fournisseur d'une caution diverse, saisi en texte libre ; absent pour toute autre caution. */
    @Column(length = 255)
    private String fournisseur;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "marche_id")
    private Marche marche;

    @Enumerated(EnumType.STRING)
    @Column(name = "type_caution", nullable = false, length = 40)
    private TypeCautionDemande typeCaution;

    @Column(name = "montant_caution", nullable = false, precision = 19, scale = 2)
    private BigDecimal montantCaution;

    @Column(name = "maitre_ouvrage", nullable = false, length = 255)
    private String maitreOuvrage;

    @Column(name = "date_souhaitee", nullable = false)
    private LocalDate dateSouhaitee;

    @Column(name = "ville_execution", nullable = false, length = 100)
    private String villeExecution;

    /** Date d'ouverture de l'appel d'offres (limite des candidatures) — renseignée pour un appel d'offres uniquement. */
    @Column(name = "date_ouverture")
    private LocalDate dateOuverture;

    @Enumerated(EnumType.STRING)
    @Column(name = "modele_caution", nullable = false, length = 20)
    private ModeleCautionDemande modeleCaution;

    @Column(name = "exemple_nom_fichier", length = 255)
    private String exempleNomFichier;

    @Column(name = "exemple_type_contenu", length = 150)
    private String exempleTypeContenu;

    @NotAudited
    @Basic(fetch = FetchType.LAZY)
    @Column(name = "exemple_contenu", columnDefinition = "bytea")
    private byte[] exempleContenu;

    /**
     * Demande de la banque remplie à la main, signée puis scannée (GBAN-96) : seulement pour une banque qui refuse les
     * demandes préremplies et une demande à modèle standard. Jointe par Marchés ou Finance, modifiable jusqu'à l'envoi
     * du courrier.
     */
    @Column(name = "demande_signee_nom_fichier", length = 255)
    private String demandeSigneeNomFichier;

    @Column(name = "demande_signee_type_contenu", length = 150)
    private String demandeSigneeTypeContenu;

    @NotAudited
    @Basic(fetch = FetchType.LAZY)
    @Column(name = "demande_signee_contenu", columnDefinition = "bytea")
    private byte[] demandeSigneeContenu;

    @Column(name = "demande_signee_par", length = 100)
    private String demandeSigneePar;

    @Column(name = "demande_signee_departement", length = 50)
    private String demandeSigneeDepartement;

    @Column(name = "demande_signee_le")
    private Instant demandeSigneeLe;

    /** Mode de dépôt à la banque, choisi pour chaque demande. */
    @Enumerated(EnumType.STRING)
    @Column(name = "mode_depot", nullable = false, length = 50)
    private ModeDepotCaution modeDepot;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private StatutDemandeCaution statut;

    /** Banque choisie par la Direction financière au moment de sa validation. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "banque_id")
    private Banque banque;

    @Column(name = "cree_par", nullable = false, length = 100, updatable = false)
    private String creePar;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "validation_dt_par", length = 100)
    private String validationDtPar;

    @Column(name = "validation_dt_le")
    private Instant validationDtLe;

    @Column(name = "validation_daf_par", length = 100)
    private String validationDafPar;

    @Column(name = "validation_daf_le")
    private Instant validationDafLe;

    @Column(name = "refus_par", length = 100)
    private String refusPar;

    @Column(name = "refus_le")
    private Instant refusLe;

    @Column(name = "motif_refus", length = 500)
    private String motifRefus;

    protected DemandeCaution() {
    }

    /** Factory used by the module mapper while keeping the JPA constructor protected. */
    public static DemandeCaution nouvelleDemande() {
        return new DemandeCaution();
    }

    public Long getId() { return id; }
    public ContexteDemandeCaution getContexte() { return contexte; }
    public void setContexte(ContexteDemandeCaution contexte) { this.contexte = contexte; }
    public String getReferenceContexte() { return referenceContexte; }
    public void setReferenceContexte(String referenceContexte) { this.referenceContexte = referenceContexte; }
    public String getNomMarche() { return nomMarche; }
    public void setNomMarche(String nomMarche) { this.nomMarche = nomMarche; }
    public BigDecimal getMontantMarche() { return montantMarche; }
    public void setMontantMarche(BigDecimal montantMarche) { this.montantMarche = montantMarche; }
    public Marche getMarche() { return marche; }
    public void setMarche(Marche marche) { this.marche = marche; }
    public TypeCautionDemande getTypeCaution() { return typeCaution; }
    public void setTypeCaution(TypeCautionDemande typeCaution) { this.typeCaution = typeCaution; }
    public BigDecimal getMontantCaution() { return montantCaution; }
    public void setMontantCaution(BigDecimal montantCaution) { this.montantCaution = montantCaution; }
    public String getMaitreOuvrage() { return maitreOuvrage; }
    public void setMaitreOuvrage(String maitreOuvrage) { this.maitreOuvrage = maitreOuvrage; }
    public LocalDate getDateSouhaitee() { return dateSouhaitee; }
    public void setDateSouhaitee(LocalDate dateSouhaitee) { this.dateSouhaitee = dateSouhaitee; }
    public String getVilleExecution() { return villeExecution; }
    public void setVilleExecution(String villeExecution) { this.villeExecution = villeExecution; }
    public LocalDate getDateOuverture() { return dateOuverture; }
    public void setDateOuverture(LocalDate dateOuverture) { this.dateOuverture = dateOuverture; }
    public ModeleCautionDemande getModeleCaution() { return modeleCaution; }
    public void setModeleCaution(ModeleCautionDemande modeleCaution) { this.modeleCaution = modeleCaution; }
    public String getExempleNomFichier() { return exempleNomFichier; }
    public void setExempleNomFichier(String exempleNomFichier) { this.exempleNomFichier = exempleNomFichier; }
    public String getExempleTypeContenu() { return exempleTypeContenu; }
    public void setExempleTypeContenu(String exempleTypeContenu) { this.exempleTypeContenu = exempleTypeContenu; }
    public byte[] getExempleContenu() { return exempleContenu; }
    public void setExempleContenu(byte[] exempleContenu) { this.exempleContenu = exempleContenu; }
    public ModeDepotCaution getModeDepot() { return modeDepot; }
    public void setModeDepot(ModeDepotCaution modeDepot) { this.modeDepot = modeDepot; }
    public StatutDemandeCaution getStatut() { return statut; }
    public void setStatut(StatutDemandeCaution statut) { this.statut = statut; }
    public Banque getBanque() { return banque; }
    public void setBanque(Banque banque) { this.banque = banque; }
    public String getCreePar() { return creePar; }
    public void setCreePar(String creePar) { this.creePar = creePar; }
    public Instant getCreatedAt() { return createdAt; }
    public String getFournisseur() { return fournisseur; }
    public void setFournisseur(String fournisseur) { this.fournisseur = fournisseur; }
    public String getValidationDtPar() { return validationDtPar; }
    public Instant getValidationDtLe() { return validationDtLe; }
    public String getValidationDafPar() { return validationDafPar; }
    public Instant getValidationDafLe() { return validationDafLe; }
    public String getRefusPar() { return refusPar; }
    public Instant getRefusLe() { return refusLe; }
    public String getMotifRefus() { return motifRefus; }

    public String getDemandeSigneeNomFichier() { return demandeSigneeNomFichier; }
    public String getDemandeSigneeTypeContenu() { return demandeSigneeTypeContenu; }
    public byte[] getDemandeSigneeContenu() { return demandeSigneeContenu; }
    public String getDemandeSigneePar() { return demandeSigneePar; }
    public String getDemandeSigneeDepartement() { return demandeSigneeDepartement; }
    public Instant getDemandeSigneeLe() { return demandeSigneeLe; }

    /** Vrai si la demande porte déjà son scan signé. */
    public boolean aDemandeSignee() { return demandeSigneeNomFichier != null; }

    /**
     * Vrai si la banque choisie exige une demande remplie à la main et si la demande est à modèle standard : dans ce cas,
     * le courrier à la banque envoie le scan signé à la place du modèle vierge (GBAN-96).
     */
    public boolean exigeDemandeSignee() {
        return banque != null && banque.isDemandeManuscrite() && modeleCaution == ModeleCautionDemande.STANDARD;
    }

    /** Joint (ou remplace) le scan de la demande signée, avec son auteur et son département. */
    public void joindreDemandeSignee(String nomFichier, String typeContenu, byte[] contenu, String par, String departement) {
        this.demandeSigneeNomFichier = nomFichier;
        this.demandeSigneeTypeContenu = typeContenu;
        this.demandeSigneeContenu = contenu;
        this.demandeSigneePar = par;
        this.demandeSigneeDepartement = departement;
        this.demandeSigneeLe = Instant.now();
    }

    /** Retire le scan de la demande signée. */
    public void retirerDemandeSignee() {
        this.demandeSigneeNomFichier = null;
        this.demandeSigneeTypeContenu = null;
        this.demandeSigneeContenu = null;
        this.demandeSigneePar = null;
        this.demandeSigneeDepartement = null;
        this.demandeSigneeLe = null;
    }

    /** Validation de la Direction technique : la demande passe à la Direction financière. */
    public void validerParDt(String par) {
        this.validationDtPar = par;
        this.validationDtLe = Instant.now();
        this.statut = StatutDemandeCaution.A_VALIDER_DAF;
    }

    /**
     * Validation de la Direction financière, avec la banque qu'elle a choisie : la demande part au secrétariat (dépôt
     * physique) ou attend son dépôt sur le portail des marchés publics (dépôt électronique).
     */
    public void validerParDaf(Banque banqueChoisie, String par) {
        this.banque = banqueChoisie;
        this.validationDafPar = par;
        this.validationDafLe = Instant.now();
        this.statut = modeDepot == ModeDepotCaution.ELECTRONIQUE
                ? StatutDemandeCaution.A_DEPOSER_PORTAIL : StatutDemandeCaution.A_RECUPERER_SECRETARIAT;
    }

    /** Refus de la DT ou de la DAF : état définitif, motif obligatoire. */
    public void refuser(String motif, String par) {
        this.motifRefus = motif;
        this.refusPar = par;
        this.refusLe = Instant.now();
        this.statut = StatutDemandeCaution.REFUSEE;
    }
}
