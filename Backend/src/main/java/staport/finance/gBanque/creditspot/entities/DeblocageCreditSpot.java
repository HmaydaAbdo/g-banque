package staport.finance.gBanque.creditspot.entities;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.envers.Audited;
import staport.finance.gBanque.creditspot.enums.StatutDeblocageCreditSpot;

/**
 * Déblocage de crédit spot : somme tirée par Staport sur un {@link CreditSpot}, un encaissement. La banque est celle du
 * crédit. Tant qu'il est PREVU il se modifie librement ; une fois PAYE (validé en rapprochement) sa transaction fait foi
 * pour le montant, les dates d'opération et de valeur (GBAN-66).
 */
@Entity
@Audited
@Table(
        name = "deblocage_credit_spot",
        indexes = {
                @Index(name = "idx_deblocage_credit_spot_credit_id", columnList = "credit_spot_id"),
                @Index(name = "idx_deblocage_credit_spot_statut", columnList = "statut")
        }
)
public class DeblocageCreditSpot {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "credit_spot_id", nullable = false)
    private CreditSpot creditSpot;

    @Column(nullable = false)
    private String libelle;

    @Column(nullable = false)
    private String observation;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal montant;

    @Column(name = "date_emission", nullable = false)
    private LocalDate dateEmission;

    @Column(name = "date_echeance", nullable = false)
    private LocalDate dateEcheance;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StatutDeblocageCreditSpot statut = StatutDeblocageCreditSpot.PREVU;

    @Column(name = "date_operation")
    private LocalDate dateOperation;

    @Column(name = "date_valeur")
    private LocalDate dateValeur;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    public Long getId() { return id; }

    public CreditSpot getCreditSpot() { return creditSpot; }
    public void setCreditSpot(CreditSpot creditSpot) { this.creditSpot = creditSpot; }

    public String getLibelle() { return libelle; }
    public void setLibelle(String libelle) { this.libelle = libelle; }

    public String getObservation() { return observation; }
    public void setObservation(String observation) { this.observation = observation; }

    public BigDecimal getMontant() { return montant; }
    public void setMontant(BigDecimal montant) { this.montant = montant; }

    public LocalDate getDateEmission() { return dateEmission; }
    public void setDateEmission(LocalDate dateEmission) { this.dateEmission = dateEmission; }

    public LocalDate getDateEcheance() { return dateEcheance; }
    public void setDateEcheance(LocalDate dateEcheance) { this.dateEcheance = dateEcheance; }

    public StatutDeblocageCreditSpot getStatut() { return statut; }
    public void setStatut(StatutDeblocageCreditSpot statut) { this.statut = statut; }

    public LocalDate getDateOperation() { return dateOperation; }
    public void setDateOperation(LocalDate dateOperation) { this.dateOperation = dateOperation; }

    public LocalDate getDateValeur() { return dateValeur; }
    public void setDateValeur(LocalDate dateValeur) { this.dateValeur = dateValeur; }
}
