package staport.finance.gBanque.demandesCaution.config.entities;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.envers.Audited;
import staport.finance.gBanque.demandesCaution.enums.TypeFeteFeriee;

/**
 * Fête fériée appliquée chaque année (GBAN-82). Les 15 fêtes sont créées par la migration V106 ; l'administrateur
 * règle seulement leur application et, pour une fête religieuse, son nombre de jours.
 */
@Audited
@Entity
@Table(name = "fete_feriee")
public class FeteFeriee {

    @Id
    private Long id;

    @Column(nullable = false, unique = true, length = 40)
    private String code;

    @Column(nullable = false, length = 120)
    private String libelle;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TypeFeteFeriee type;

    /** Mois grégorien (civile) ou hégirien (religieuse), de 1 à 12. */
    @Column(nullable = false)
    private int mois;

    /** Jour du mois, dans le même calendrier que {@link #mois}. */
    @Column(nullable = false)
    private int jour;

    @Column(name = "nombre_jours", nullable = false)
    private int nombreJours;

    @Column(nullable = false)
    private boolean active;

    @Column(nullable = false)
    private int ordre;

    public FeteFeriee() {
    }

    public FeteFeriee(Long id, String code, String libelle, TypeFeteFeriee type, int mois, int jour, int nombreJours,
                      boolean active, int ordre) {
        this.id = id;
        this.code = code;
        this.libelle = libelle;
        this.type = type;
        this.mois = mois;
        this.jour = jour;
        this.nombreJours = nombreJours;
        this.active = active;
        this.ordre = ordre;
    }

    public Long getId() { return id; }
    public String getCode() { return code; }
    public String getLibelle() { return libelle; }
    public TypeFeteFeriee getType() { return type; }
    public int getMois() { return mois; }
    public int getJour() { return jour; }
    public int getNombreJours() { return nombreJours; }
    public void setNombreJours(int nombreJours) { this.nombreJours = nombreJours; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
    public int getOrdre() { return ordre; }
}
