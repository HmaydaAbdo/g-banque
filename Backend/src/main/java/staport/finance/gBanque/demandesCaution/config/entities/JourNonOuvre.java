package staport.finance.gBanque.demandesCaution.config.entities;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import staport.finance.gBanque.demandesCaution.enums.NatureJourNonOuvre;
import staport.finance.gBanque.demandesCaution.enums.StatutJourFerie;
import staport.finance.gBanque.demandesCaution.enums.TypeFeteFeriee;

import java.time.LocalDate;

/**
 * Jour non ouvré enregistré pour une année (GBAN-89) : un week-end ou un jour férié. Donnée dérivée du calendrier des
 * jours fériés (lui-même audité) : réécrite à chaque modification du calendrier, donc non auditée. Pour un jour
 * férié, les champs de la fête ou du jour ajouté permettent de le confirmer, de le corriger ou de le retirer.
 */
@Entity
@Table(name = "jour_non_ouvre")
public class JourNonOuvre {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private LocalDate date;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private NatureJourNonOuvre nature;

    @Column(nullable = false, length = 120)
    private String libelle;

    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private StatutJourFerie statut;

    @Enumerated(EnumType.STRING)
    @Column(name = "type_fete", length = 20)
    private TypeFeteFeriee typeFete;

    @Column(name = "fete_id")
    private Long feteId;

    @Column(name = "annee_hegire")
    private Integer anneeHegire;

    @Column(name = "premier_jour")
    private LocalDate premierJour;

    @Column(name = "premier_jour_estime")
    private LocalDate premierJourEstime;

    @Column(name = "nombre_jours", nullable = false)
    private int nombreJours;

    @Column(name = "ponctuel_id")
    private Long ponctuelId;

    protected JourNonOuvre() {
    }

    public static JourNonOuvre weekEnd(LocalDate date) {
        JourNonOuvre jour = new JourNonOuvre();
        jour.date = date;
        jour.nature = NatureJourNonOuvre.WEEK_END;
        jour.libelle = "Week-end";
        jour.nombreJours = 1;
        return jour;
    }

    public static JourNonOuvre ferie(LocalDate date, String libelle, TypeFeteFeriee typeFete, StatutJourFerie statut,
                                     Long feteId, Integer anneeHegire, LocalDate premierJour,
                                     LocalDate premierJourEstime, int nombreJours, Long ponctuelId) {
        JourNonOuvre jour = new JourNonOuvre();
        jour.date = date;
        jour.nature = NatureJourNonOuvre.JOUR_FERIE;
        jour.libelle = libelle;
        jour.typeFete = typeFete;
        jour.statut = statut;
        jour.feteId = feteId;
        jour.anneeHegire = anneeHegire;
        jour.premierJour = premierJour;
        jour.premierJourEstime = premierJourEstime;
        jour.nombreJours = nombreJours;
        jour.ponctuelId = ponctuelId;
        return jour;
    }

    public Long getId() { return id; }
    public LocalDate getDate() { return date; }
    public NatureJourNonOuvre getNature() { return nature; }
    public String getLibelle() { return libelle; }
    public StatutJourFerie getStatut() { return statut; }
    public TypeFeteFeriee getTypeFete() { return typeFete; }
    public Long getFeteId() { return feteId; }
    public Integer getAnneeHegire() { return anneeHegire; }
    public LocalDate getPremierJour() { return premierJour; }
    public LocalDate getPremierJourEstime() { return premierJourEstime; }
    public int getNombreJours() { return nombreJours; }
    public Long getPonctuelId() { return ponctuelId; }
}
