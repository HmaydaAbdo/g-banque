package staport.finance.gBanque.demandesCaution.config.entities;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import org.hibernate.envers.Audited;

import java.time.OffsetDateTime;

/**
 * Configuration administrable du courrier de demande de caution : adresses mises en copie de chaque courrier envoyé
 * à une banque (secrétariat, agent Finance, agent Marchés). Ligne unique ({@code id = 1}).
 */
@Audited
@Entity
@Table(name = "courrier_caution_config")
public class CourrierCautionConfig {

    @Id
    private Long id;

    /** Adresses séparées par une virgule ou un point-virgule ; null si aucune copie systématique. */
    @Column(length = 1000)
    private String copies;

    @Column(name = "date_modification", nullable = false)
    private OffsetDateTime dateModification;

    public CourrierCautionConfig() {
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getCopies() { return copies; }
    public void setCopies(String copies) { this.copies = copies; }

    public OffsetDateTime getDateModification() { return dateModification; }

    @PrePersist
    @PreUpdate
    protected void touch() {
        this.dateModification = OffsetDateTime.now();
    }
}
