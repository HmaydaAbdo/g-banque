package staport.finance.gBanque.creditspot.entities;

import jakarta.persistence.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.envers.Audited;
import staport.finance.gBanque.Bank.entities.Banque;
import staport.finance.gBanque.creditspot.enums.StatutCreditSpot;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;

/**
 * Crédit spot : ligne de crédit à court terme accordée par une banque (plafond, taux annuel, période de validité).
 * Les déblocages et les remboursements, rattachés à ce crédit, sont ajoutés aux étapes suivantes.
 * {@code banque} est déjà {@code @Audited} — aucune exclusion Envers nécessaire.
 */
@Entity
@Audited
@Table(
        name = "credit_spot",
        indexes = {
                @Index(name = "idx_credit_spot_banque_id", columnList = "banque_id"),
                @Index(name = "idx_credit_spot_statut", columnList = "statut")
        }
)
public class CreditSpot {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "banque_id", nullable = false)
    private Banque banque;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal plafond;

    @Column(name = "taux_annuel", nullable = false, precision = 10, scale = 4)
    private BigDecimal tauxAnnuel;

    @Column(name = "date_debut", nullable = false)
    private LocalDate dateDebut;

    @Column(name = "date_fin", nullable = false)
    private LocalDate dateFin;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StatutCreditSpot statut = StatutCreditSpot.ACTIF;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    public Long getId() { return id; }

    public Banque getBanque() { return banque; }
    public void setBanque(Banque banque) { this.banque = banque; }

    public BigDecimal getPlafond() { return plafond; }
    public void setPlafond(BigDecimal plafond) { this.plafond = plafond; }

    public BigDecimal getTauxAnnuel() { return tauxAnnuel; }
    public void setTauxAnnuel(BigDecimal tauxAnnuel) { this.tauxAnnuel = tauxAnnuel; }

    public LocalDate getDateDebut() { return dateDebut; }
    public void setDateDebut(LocalDate dateDebut) { this.dateDebut = dateDebut; }

    public LocalDate getDateFin() { return dateFin; }
    public void setDateFin(LocalDate dateFin) { this.dateFin = dateFin; }

    public StatutCreditSpot getStatut() { return statut; }
    public void setStatut(StatutCreditSpot statut) { this.statut = statut; }
}
