package staport.finance.gBanque.demandesCaution.config.entities;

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

import java.time.LocalDate;

/** Date annoncée d'une fête religieuse pour une année de l'hégire : elle remplace l'estimation de cette année-là. */
@Audited
@Entity
@Table(name = "fete_feriee_confirmation")
public class FeteFerieeConfirmation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "fete_id", nullable = false)
    private FeteFeriee fete;

    @Column(name = "annee_hegire", nullable = false)
    private int anneeHegire;

    @Column(name = "premier_jour", nullable = false)
    private LocalDate premierJour;

    public FeteFerieeConfirmation() {
    }

    public FeteFerieeConfirmation(FeteFeriee fete, int anneeHegire, LocalDate premierJour) {
        this.fete = fete;
        this.anneeHegire = anneeHegire;
        this.premierJour = premierJour;
    }

    public Long getId() { return id; }
    public FeteFeriee getFete() { return fete; }
    public int getAnneeHegire() { return anneeHegire; }
    public LocalDate getPremierJour() { return premierJour; }
    public void setPremierJour(LocalDate premierJour) { this.premierJour = premierJour; }
}
