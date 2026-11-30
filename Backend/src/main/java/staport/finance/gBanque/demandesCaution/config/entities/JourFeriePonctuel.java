package staport.finance.gBanque.demandesCaution.config.entities;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.envers.Audited;

import java.time.LocalDate;

/** Jour férié ponctuel ajouté par l'administrateur système (jour chômé exceptionnel, par exemple). */
@Audited
@Entity
@Table(name = "jour_ferie_ponctuel")
public class JourFeriePonctuel {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private LocalDate date;

    @Column(nullable = false, length = 120)
    private String libelle;

    public JourFeriePonctuel() {
    }

    public JourFeriePonctuel(LocalDate date, String libelle) {
        this.date = date;
        this.libelle = libelle;
    }

    public Long getId() { return id; }
    public LocalDate getDate() { return date; }
    public String getLibelle() { return libelle; }
}
