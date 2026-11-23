package staport.finance.gBanque.demandesCaution.entities;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import staport.finance.gBanque.Bank.entities.Banque;

import java.time.Instant;

/** Trace du courrier envoyé à une banque pour une caution (demande) d'un dossier de signature. */
@Entity
@Table(name = "envoi_email_banque")
public class EnvoiEmailBanque {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "dossier_id", nullable = false)
    private DossierSignature dossier;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "demande_id", nullable = false)
    private DemandeCaution demande;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "banque_id", nullable = false)
    private Banque banque;

    @Column(nullable = false, length = 1000)
    private String destinataires;

    @Column(length = 1000)
    private String copies;

    @Column(nullable = false, length = 255)
    private String objet;

    @Column(name = "envoye_par", nullable = false, length = 100)
    private String envoyePar;

    @Column(name = "envoye_le", nullable = false)
    private Instant envoyeLe;

    protected EnvoiEmailBanque() {
    }

    public static EnvoiEmailBanque trace(DossierSignature dossier, DemandeCaution demande, Banque banque, String destinataires, String copies,
                                         String objet, String envoyePar) {
        EnvoiEmailBanque envoi = new EnvoiEmailBanque();
        envoi.dossier = dossier;
        envoi.demande = demande;
        envoi.banque = banque;
        envoi.destinataires = destinataires;
        envoi.copies = copies;
        envoi.objet = objet;
        envoi.envoyePar = envoyePar;
        envoi.envoyeLe = Instant.now();
        return envoi;
    }

    public Long getId() { return id; }
    public DossierSignature getDossier() { return dossier; }
    public DemandeCaution getDemande() { return demande; }
    public Banque getBanque() { return banque; }
    public String getDestinataires() { return destinataires; }
    public String getCopies() { return copies; }
    public String getObjet() { return objet; }
    public String getEnvoyePar() { return envoyePar; }
    public Instant getEnvoyeLe() { return envoyeLe; }
}
