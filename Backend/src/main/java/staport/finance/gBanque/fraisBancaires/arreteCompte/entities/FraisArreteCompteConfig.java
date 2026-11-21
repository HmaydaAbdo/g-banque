package staport.finance.gBanque.fraisBancaires.arreteCompte.entities;

import jakarta.persistence.*;
import org.hibernate.envers.Audited;
import staport.finance.gBanque.Bank.entities.Banque;

import java.math.BigDecimal;
import java.util.Objects;

/**
 * Montant du frais d'arrêté de compte d'une banque, administrable via l'UI (une seule ligne par banque).
 *
 * <p>À chaque fin de trimestre, un frais bancaire de ce montant est généré pour chaque type d'agios trimestriel
 * existant de la banque (voir {@code GenerationFraisArreteCompteService}). {@code @Audited} : modifier le montant
 * change toutes les générations suivantes sans toucher aux frais déjà émis.
 */
@Entity
@Audited
@Table(name = "frais_arrete_compte_config")
public class FraisArreteCompteConfig {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "banque_id", nullable = false, unique = true)
    private Banque banque;

    /** Montant du frais par type d'agios, en MAD. */
    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal montant;

    public FraisArreteCompteConfig() {}

    public Long getId() { return id; }

    public Banque getBanque() { return banque; }
    public void setBanque(Banque banque) { this.banque = banque; }

    public BigDecimal getMontant() { return montant; }
    public void setMontant(BigDecimal montant) { this.montant = montant; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof FraisArreteCompteConfig that)) return false;
        return Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() { return Objects.hash(id); }

    @Override
    public String toString() {
        return "FraisArreteCompteConfig{id=" + id + ", banque=" + (banque != null ? banque.getNom() : "null")
                + ", montant=" + montant + '}';
    }
}
