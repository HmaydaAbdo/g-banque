package staport.finance.gBanque.demandesCaution.config.entities;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

/** Année dont les jours non ouvrés sont enregistrés, avec la date du dernier enregistrement (GBAN-89). */
@Entity
@Table(name = "annee_jours_non_ouvres")
public class AnneeJoursNonOuvres {

    @Id
    private Integer annee;

    @Column(name = "enregistree_le", nullable = false)
    private LocalDateTime enregistreeLe;

    protected AnneeJoursNonOuvres() {
    }

    public AnneeJoursNonOuvres(int annee, LocalDateTime enregistreeLe) {
        this.annee = annee;
        this.enregistreeLe = enregistreeLe;
    }

    public Integer getAnnee() { return annee; }
    public LocalDateTime getEnregistreeLe() { return enregistreeLe; }
    public void setEnregistreeLe(LocalDateTime enregistreeLe) { this.enregistreeLe = enregistreeLe; }
}
