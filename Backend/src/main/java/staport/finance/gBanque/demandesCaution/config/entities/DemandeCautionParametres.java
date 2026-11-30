package staport.finance.gBanque.demandesCaution.config.entities;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import org.hibernate.envers.Audited;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

/**
 * Paramètres du domaine Caution réglables depuis l'application. Ligne unique ({@code id = 1}) créée par la migration V104.
 */
@Audited
@Entity
@Table(name = "demande_caution_parametres")
public class DemandeCautionParametres {

    @Id
    private Long id;

    /** Délai, en jours ouvrés, entre la date souhaitée de réception et la date d'ouverture (1 à 30). */
    @Column(name = "delai_jours_ouvres", nullable = false)
    private int delaiJoursOuvres;

    /** Taux de TVA des commissions sur cautions, en pourcentage (0 à 100 ; GBAN-83). */
    @Column(name = "taux_tva_commission", nullable = false, precision = 5, scale = 2)
    private BigDecimal tauxTvaCommission;

    @Column(name = "date_modification", nullable = false)
    private OffsetDateTime dateModification;

    public DemandeCautionParametres() {
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public int getDelaiJoursOuvres() { return delaiJoursOuvres; }
    public void setDelaiJoursOuvres(int delaiJoursOuvres) { this.delaiJoursOuvres = delaiJoursOuvres; }

    public BigDecimal getTauxTvaCommission() { return tauxTvaCommission; }
    public void setTauxTvaCommission(BigDecimal tauxTvaCommission) { this.tauxTvaCommission = tauxTvaCommission; }

    public OffsetDateTime getDateModification() { return dateModification; }

    @PrePersist
    @PreUpdate
    protected void touch() {
        this.dateModification = OffsetDateTime.now();
    }
}
