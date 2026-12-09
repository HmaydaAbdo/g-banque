package staport.finance.gBanque.Bank.entities;

import jakarta.persistence.*;
import jakarta.persistence.Index;
import org.hibernate.envers.Audited;
import org.hibernate.envers.NotAudited;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;
import staport.finance.gBanque.Bank.enums.Devise;
import staport.finance.gBanque.Bank.enums.ModeAgiosPrefinancement;
import java.time.LocalDate;
import java.util.Objects;

/**
 * Entité sensible (compte bancaire) — auditée via Hibernate Envers (Backend/CLAUDE.md,
 * section "Audit"). {@code logoData} exclu via {@code @NotAudited} : un blob binaire
 * dans chaque révision serait inutile à differ et gonflerait inutilement la table _AUD.
 */
@EntityListeners(AuditingEntityListener.class)
@Entity
@Audited
@Table(
    name = "banque",
    indexes = {
        @Index(name = "idx_banque_numero_compte", columnList = "numero_compte"),
        @Index(name = "idx_banque_nom",           columnList = "nom"),
        @Index(name = "idx_banque_devise",         columnList = "devise")
    }
)
public class Banque {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotAudited
    // bytea sous PostgreSQL (pas de @Lob : il produirait un « large object » oid, à gérer à part)
    @Basic(fetch = FetchType.LAZY)
    @Column(name = "logo_data", nullable = false, columnDefinition = "bytea")
    private byte[] logoData;

    @Column(nullable = false, length = 100)
    private String nom;

    @Column(name = "numero_compte", nullable = false, unique = true, length = 24)
    private String numeroDeCompte;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Devise devise;

    @Column(name = "address", nullable = false, length = 255)
    private String adresse;

    @Column(nullable = false, length = 100)
    private String agence;

    /** Adresses e-mail destinataires des courriers de demande de caution (séparées par une virgule ou un point-virgule). */
    @Column(name = "emails_courrier", length = 500)
    private String emailsCourrier;

    /** Façon dont la banque facture ses agios de préfinancement (réglage métier, pas de règle codée sur le nom). */
    @Enumerated(EnumType.STRING)
    @Column(name = "mode_agios_prefinancement", nullable = false, length = 30)
    private ModeAgiosPrefinancement modeAgiosPrefinancement = ModeAgiosPrefinancement.TRIMESTRIEL;

    /**
     * La banque refuse les demandes de caution préremplies : son formulaire vierge est rempli à la main, signé puis
     * scanné et joint à la demande (réglage métier, pas de règle codée sur le nom).
     */
    @Column(name = "demande_manuscrite", nullable = false)
    private boolean demandeManuscrite;

    @CreatedDate
    @Column(name = "date_creation", nullable = false, updatable = false)
    private LocalDate dateCreation;

    @LastModifiedDate
    @Column(name = "date_modification", nullable = false)
    private LocalDate dateModification;

    // --- Constructors ---
    public Banque() {}

    // --- Getters / Setters ---
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public byte[] getLogoData() { return logoData; }
    public void setLogoData(byte[] logoData) { this.logoData = logoData; }

    public String getNom() { return nom; }
    public void setNom(String nom) { this.nom = nom; }

    public String getNumeroDeCompte() { return numeroDeCompte; }
    public void setNumeroDeCompte(String numeroDeCompte) { this.numeroDeCompte = numeroDeCompte; }

    public Devise getDevise() { return devise; }
    public void setDevise(Devise devise) { this.devise = devise; }

    public String getAdresse() { return adresse; }
    public void setAdresse(String adresse) { this.adresse = adresse; }

    public String getAgence() { return agence; }
    public void setAgence(String agence) { this.agence = agence; }

    public String getEmailsCourrier() { return emailsCourrier; }
    public void setEmailsCourrier(String emailsCourrier) { this.emailsCourrier = emailsCourrier; }

    public ModeAgiosPrefinancement getModeAgiosPrefinancement() { return modeAgiosPrefinancement; }
    public void setModeAgiosPrefinancement(ModeAgiosPrefinancement mode) { this.modeAgiosPrefinancement = mode; }

    public boolean isDemandeManuscrite() { return demandeManuscrite; }
    public void setDemandeManuscrite(boolean demandeManuscrite) { this.demandeManuscrite = demandeManuscrite; }

    public LocalDate getDateCreation() { return dateCreation; }
    public LocalDate getDateModification() { return dateModification; }


    // --- equals / hashCode ---
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Banque banque = (Banque) o;
        return Objects.equals(numeroDeCompte, banque.numeroDeCompte);
    }

    @Override
    public int hashCode() {
        return Objects.hash(numeroDeCompte);
    }

    // --- toString ---

    @Override
    public String toString() {
        return "Banque{" +
                "id=" + id +
                ", nom='" + nom + '\'' +
                ", numeroDeCompte='" + numeroDeCompte + '\'' +
                ", devise=" + devise +
                ", adresse='" + adresse + '\'' +
                ", agence='" + agence + '\'' +
                ", dateModification=" + dateModification +
                '}';
    }
}
