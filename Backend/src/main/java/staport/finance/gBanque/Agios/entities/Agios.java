package staport.finance.gBanque.Agios.entities;

import jakarta.persistence.*;
import org.hibernate.envers.Audited;
import staport.finance.gBanque.Bank.entities.Banque;
import staport.finance.gBanque.prefinancement.enums.Status;
import staport.finance.gBanque.Agios.enums.TypeAgios;
import staport.finance.gBanque.marches.entities.Marche;

import java.math.BigDecimal;
import java.time.LocalDate;

@Audited
@Entity
@Table(
        name = "agios",
        indexes = {
                @Index(name = "idx_agios_banque_id",    columnList = "banque_id"),
                @Index(name = "idx_agios_status",       columnList = "status"),
                @Index(name = "idx_agios_date_emission",columnList = "date_emission")
        }
)
public class Agios {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(name = "type_agios", length = 50)
    private TypeAgios typeAgios;

    /** Periodicité de la ligne calculée : TRIMESTRIEL ou MENSUEL (factoring). */
    @Column(name = "periodicite", length = 20)
    private String periodicite;

    @Column(name = "periode_numero")
    private Integer periodeNumero;

    @Column(name = "annee")
    private Integer annee;

    /** Montant TTC facturé par la banque, saisi au rapprochement (ou à la saisie manuelle). Jamais écrasé par le calcul. */
    @Column(name = "montant_facture", precision = 19, scale = 4)
    private BigDecimal montantFacture;

    /** Montant TTC calculé : alimente les prévisions et reste figé une fois l'agios rapproché. */
    @Column(name = "montant_calcule", precision = 19, scale = 4)
    private BigDecimal montantCalcule;

    @Column(name = "lcn_id")
    private Long lcnId;

    /** Remboursement de préfinancement à l'origine de cet agios (mode « par remboursement »). */
    @Column(name = "prefinancement_id")
    private Long prefinancementId;

    /** Remboursement de crédit spot à l'origine de cet agios. */
    @Column(name = "remboursement_credit_spot_id")
    private Long remboursementCreditSpotId;

    /**
     * Agios principal dont cette ligne est un complément : débit supplémentaire de la banque pour le même type et la
     * même période (revérification de son calcul). Le complément a sa propre transaction ; seul le principal porte le calculé.
     */
    @Column(name = "agios_principal_id")
    private Long agiosPrincipalId;

    /** Taux annuel utilisé pour le calcul de l'agios individuel (escompte LCN ou remboursement de préfinancement). */
    @Column(name = "taux_annuel", precision = 10, scale = 4)
    private BigDecimal tauxAnnuel;

    @Column(name = "taux_tva_calcul", precision = 10, scale = 4)
    private BigDecimal tauxTvaCalcul;

    @Column(name = "montant_calcule_ht", precision = 19, scale = 4)
    private BigDecimal montantCalculeHt;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "banque_id", nullable = false)
    private Banque banque;

    /**
     * Marché de l'agios (GBAN-92) : renseigné pour le préfinancement trimestriel, les droits constatés et le factoring,
     * calculés un agios par banque, marché et période. Absent pour les autres types et pour les agios payés avant la
     * division par marché.
     */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "marche_id")
    private Marche marche;

    /**
     * Agios « groupe » (GBAN-93) : fusion d'agios de marché de la même banque, du même type et de la même période, payés
     * ensemble par une seule transaction. Sans marché ; son calculé est la somme de ses membres.
     */
    @Column(name = "groupe", nullable = false)
    private boolean groupe;

    /** Groupe auquel cet agios de marché a été fusionné (GBAN-93) ; null s'il n'est pas fusionné. */
    @Column(name = "agios_groupe_id")
    private Long agiosGroupeId;

    @Column(name = "date_emission")
    private LocalDate dateEmission;

    @Column(name = "date_valeur")
    private LocalDate dateValeur;

    @Column(name = "date_operation")
    private LocalDate dateOperation;

    @Column(length = 150, nullable = false)
    private String libelle;

    @Column(length = 500, nullable = false)
    private String observation;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 50)
    private Status status = Status.PREVU;

    public Agios() {}

    public Long getId() {
        return id;
    }

    public TypeAgios getTypeAgios() { return typeAgios; }
    public void setTypeAgios(TypeAgios typeAgios) { this.typeAgios = typeAgios; }
    public String getPeriodicite() { return periodicite; }
    public void setPeriodicite(String periodicite) { this.periodicite = periodicite; }
    public Integer getPeriodeNumero() { return periodeNumero; }
    public void setPeriodeNumero(Integer periodeNumero) { this.periodeNumero = periodeNumero; }
    public Integer getAnnee() { return annee; }
    public void setAnnee(Integer annee) { this.annee = annee; }
    public BigDecimal getMontantFacture() { return montantFacture; }
    public void setMontantFacture(BigDecimal montantFacture) { this.montantFacture = montantFacture; }
    public BigDecimal getMontantCalcule() { return montantCalcule; }
    public void setMontantCalcule(BigDecimal montantCalcule) { this.montantCalcule = montantCalcule; }
    public Long getLcnId() { return lcnId; }
    public void setLcnId(Long lcnId) { this.lcnId = lcnId; }
    public Long getPrefinancementId() { return prefinancementId; }
    public void setPrefinancementId(Long prefinancementId) { this.prefinancementId = prefinancementId; }
    public Long getRemboursementCreditSpotId() { return remboursementCreditSpotId; }
    public void setRemboursementCreditSpotId(Long remboursementCreditSpotId) { this.remboursementCreditSpotId = remboursementCreditSpotId; }
    public Long getAgiosPrincipalId() { return agiosPrincipalId; }
    public void setAgiosPrincipalId(Long agiosPrincipalId) { this.agiosPrincipalId = agiosPrincipalId; }
    public boolean estComplement() { return agiosPrincipalId != null; }
    public BigDecimal getTauxAnnuel() { return tauxAnnuel; }
    public void setTauxAnnuel(BigDecimal tauxAnnuel) { this.tauxAnnuel = tauxAnnuel; }

    /**
     * Agios individuel : créé et calculé pour une opération précise (LCN escomptée, remboursement de préfinancement ou
     * remboursement de crédit spot).
     */
    public boolean estIndividuel() { return lcnId != null || prefinancementId != null || remboursementCreditSpotId != null; }
    public BigDecimal getTauxTvaCalcul() { return tauxTvaCalcul; }
    public void setTauxTvaCalcul(BigDecimal tauxTvaCalcul) { this.tauxTvaCalcul = tauxTvaCalcul; }
    public BigDecimal getMontantCalculeHt() { return montantCalculeHt; }
    public void setMontantCalculeHt(BigDecimal montantCalculeHt) { this.montantCalculeHt = montantCalculeHt; }

    public boolean isGroupe() { return groupe; }
    public void setGroupe(boolean groupe) { this.groupe = groupe; }
    public Long getAgiosGroupeId() { return agiosGroupeId; }
    public void setAgiosGroupeId(Long agiosGroupeId) { this.agiosGroupeId = agiosGroupeId; }
    public boolean estMembreDUnGroupe() { return agiosGroupeId != null; }
    public Marche getMarche() { return marche; }
    public void setMarche(Marche marche) { this.marche = marche; }

    public Banque getBanque() {
        return banque;
    }

    public void setBanque(Banque banque) {
        this.banque = banque;
    }

    public LocalDate getDateEmission() {
        return dateEmission;
    }

    public void setDateEmission(LocalDate dateEmission) {
        this.dateEmission = dateEmission;
    }

    public LocalDate getDateValeur() {
        return dateValeur;
    }

    public void setDateValeur(LocalDate dateValeur) {
        this.dateValeur = dateValeur;
    }

    public LocalDate getDateOperation() {
        return dateOperation;
    }

    public void setDateOperation(LocalDate dateOperation) {
        this.dateOperation = dateOperation;
    }

    public String getLibelle() {
        return libelle;
    }

    public void setLibelle(String libelle) {
        this.libelle = libelle;
    }

    public String getObservation() {
        return observation;
    }

    public void setObservation(String observation) {
        this.observation = observation;
    }

    public Status getStatus() {
        return status;
    }

    public void setStatus(Status status) {
        this.status = status;
    }
}
