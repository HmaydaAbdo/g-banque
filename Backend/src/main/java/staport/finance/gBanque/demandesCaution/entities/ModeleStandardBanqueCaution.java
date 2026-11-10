package staport.finance.gBanque.demandesCaution.entities;

import jakarta.persistence.Basic;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import org.hibernate.envers.Audited;
import org.hibernate.envers.NotAudited;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;
import jakarta.persistence.EntityListeners;
import staport.finance.gBanque.Bank.entities.Banque;

import java.time.Instant;

/** Modèle standard fourni par Marchés et conservé pour une banque donnée. */
@Entity
@Audited
@EntityListeners(AuditingEntityListener.class)
@Table(name = "modele_standard_caution_banque")
public class ModeleStandardBanqueCaution {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "banque_id", nullable = false, unique = true)
    private Banque banque;

    @Column(name = "nom_fichier", nullable = false, length = 255)
    private String nomFichier;

    @Column(name = "type_contenu", nullable = false, length = 150)
    private String typeContenu;

    @NotAudited
    @Basic(fetch = FetchType.LAZY)
    @Column(name = "contenu", nullable = false, columnDefinition = "bytea")
    private byte[] contenu;

    @Column(name = "cree_par", nullable = false, length = 100)
    private String creePar;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected ModeleStandardBanqueCaution() { }

    public static ModeleStandardBanqueCaution nouveauModele() {
        return new ModeleStandardBanqueCaution();
    }

    public Long getId() { return id; }
    public Banque getBanque() { return banque; }
    public void setBanque(Banque banque) { this.banque = banque; }
    public String getNomFichier() { return nomFichier; }
    public void setNomFichier(String nomFichier) { this.nomFichier = nomFichier; }
    public String getTypeContenu() { return typeContenu; }
    public void setTypeContenu(String typeContenu) { this.typeContenu = typeContenu; }
    public byte[] getContenu() { return contenu; }
    public void setContenu(byte[] contenu) { this.contenu = contenu; }
    public String getCreePar() { return creePar; }
    public void setCreePar(String creePar) { this.creePar = creePar; }
    public Instant getCreatedAt() { return createdAt; }
}
