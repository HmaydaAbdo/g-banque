package staport.finance.gBanque.demandesCaution.entities;

import jakarta.persistence.Basic;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.envers.Audited;
import org.hibernate.envers.NotAudited;
import staport.finance.gBanque.demandesCaution.enums.StatutDemandeCaution;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Dossier de signature : le document imprimé et signé qui regroupe une ou plusieurs demandes de caution.
 * Les demandes du dossier avancent ensemble ; le dossier porte le scan signé par la DT puis celui signé par la DT et la DAF.
 */
@Entity
@Audited
@Table(name = "dossier_signature", indexes = @Index(name = "idx_dossier_signature_statut", columnList = "statut"))
public class DossierSignature {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private StatutDemandeCaution statut;

    @Column(name = "cree_par", nullable = false, length = 100, updatable = false)
    private String creePar;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "scan_dt_nom", length = 255)
    private String scanDtNom;
    @Column(name = "scan_dt_type", length = 150)
    private String scanDtType;
    @NotAudited
    @Basic(fetch = FetchType.LAZY)
    @Column(name = "scan_dt_contenu", columnDefinition = "bytea")
    private byte[] scanDtContenu;
    @Column(name = "scan_dt_depose_par", length = 100)
    private String scanDtDeposePar;
    @Column(name = "scan_dt_depose_le")
    private Instant scanDtDeposeLe;

    @Column(name = "scan_signe_nom", length = 255)
    private String scanSigneNom;
    @Column(name = "scan_signe_type", length = 150)
    private String scanSigneType;
    @NotAudited
    @Basic(fetch = FetchType.LAZY)
    @Column(name = "scan_signe_contenu", columnDefinition = "bytea")
    private byte[] scanSigneContenu;
    @Column(name = "scan_signe_depose_par", length = 100)
    private String scanSigneDeposePar;
    @Column(name = "scan_signe_depose_le")
    private Instant scanSigneDeposeLe;

    @NotAudited
    @OneToMany(mappedBy = "dossier", fetch = FetchType.LAZY)
    private List<DemandeCaution> demandes = new ArrayList<>();

    protected DossierSignature() {
    }

    public static DossierSignature nouveau(String creePar) {
        DossierSignature dossier = new DossierSignature();
        dossier.statut = StatutDemandeCaution.A_SIGNER_DT;
        dossier.creePar = creePar;
        return dossier;
    }

    public Long getId() { return id; }
    public StatutDemandeCaution getStatut() { return statut; }
    public void setStatut(StatutDemandeCaution statut) { this.statut = statut; }
    public String getCreePar() { return creePar; }
    public Instant getCreatedAt() { return createdAt; }
    public List<DemandeCaution> getDemandes() { return demandes; }

    public String getScanDtNom() { return scanDtNom; }
    public String getScanDtType() { return scanDtType; }
    public byte[] getScanDtContenu() { return scanDtContenu; }
    public String getScanDtDeposePar() { return scanDtDeposePar; }
    public Instant getScanDtDeposeLe() { return scanDtDeposeLe; }

    public String getScanSigneNom() { return scanSigneNom; }
    public String getScanSigneType() { return scanSigneType; }
    public byte[] getScanSigneContenu() { return scanSigneContenu; }
    public String getScanSigneDeposePar() { return scanSigneDeposePar; }
    public Instant getScanSigneDeposeLe() { return scanSigneDeposeLe; }

    public void deposerScanDt(String nom, String type, byte[] contenu, String par) {
        this.scanDtNom = nom;
        this.scanDtType = type;
        this.scanDtContenu = contenu;
        this.scanDtDeposePar = par;
        this.scanDtDeposeLe = Instant.now();
    }

    public void deposerScanSigne(String nom, String type, byte[] contenu, String par) {
        this.scanSigneNom = nom;
        this.scanSigneType = type;
        this.scanSigneContenu = contenu;
        this.scanSigneDeposePar = par;
        this.scanSigneDeposeLe = Instant.now();
    }
}
