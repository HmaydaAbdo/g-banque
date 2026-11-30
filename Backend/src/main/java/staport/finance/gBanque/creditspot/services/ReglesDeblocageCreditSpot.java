package staport.finance.gBanque.creditspot.services;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import org.springframework.stereotype.Component;
import staport.finance.gBanque.creditspot.entities.CreditSpot;
import staport.finance.gBanque.creditspot.enums.StatutCreditSpot;
import staport.finance.gBanque.creditspot.enums.StatutDeblocageCreditSpot;
import staport.finance.gBanque.creditspot.enums.StatutRemboursementCreditSpot;
import staport.finance.gBanque.creditspot.repositories.DeblocageCreditSpotRepository;
import staport.finance.gBanque.creditspot.repositories.RemboursementCreditSpotRepository;
import staport.finance.gBanque.creditspot.services.EncoursCreditSpotCalculateur.Mouvement;
import staport.finance.gBanque.exception.customExceptions.ValidationException;
import staport.finance.gBanque.reports.utils.MontantFormatter;

/**
 * Règles métier d'un déblocage de crédit spot, partagées par sa saisie (création, modification) et par la propagation
 * d'une modification de sa transaction (montant, date d'émission) : un seul endroit, jamais deux versions de la règle.
 * Le plafond se contrôle daté (GBAN-84), sur l'encours prévisionnel du calculateur d'encours.
 */
@Component
public class ReglesDeblocageCreditSpot {

    private static final String DEFINITION_ENCOURS =
            "déblocages moins remboursements à cette date : payés à leur date de valeur, prévus à leur date d'émission";
    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final DeblocageCreditSpotRepository repository;
    private final RemboursementCreditSpotRepository remboursementRepository;
    private final EncoursCreditSpotCalculateur calculateur;

    public ReglesDeblocageCreditSpot(DeblocageCreditSpotRepository repository,
                                     RemboursementCreditSpotRepository remboursementRepository,
                                     EncoursCreditSpotCalculateur calculateur) {
        this.repository = repository;
        this.remboursementRepository = remboursementRepository;
        this.calculateur = calculateur;
    }

    /** Le crédit doit être actif pour recevoir ou conserver un déblocage prévu. */
    public void exigerCreditActif(CreditSpot credit) {
        if (credit.getStatut() == StatutCreditSpot.ARCHIVE) {
            throw new ValidationException("Le crédit spot " + credit.getId() + " est archivé : il ne reçoit plus de déblocage.");
        }
    }

    /** L'échéance suit l'émission, et l'émission tombe dans la période de validité du crédit. */
    public void verifierDates(CreditSpot credit, LocalDate dateEmission, LocalDate dateEcheance) {
        if (!dateEcheance.isAfter(dateEmission)) {
            throw new ValidationException("La date d'échéance doit être postérieure à la date d'émission.");
        }
        if (dateEmission.isBefore(credit.getDateDebut()) || dateEmission.isAfter(credit.getDateFin())) {
            throw new ValidationException("La date d'émission doit être comprise dans la période du crédit spot ("
                    + credit.getDateDebut().format(DATE_FMT) + " au " + credit.getDateFin().format(DATE_FMT) + ").");
        }
    }

    /**
     * Encours daté d'un nouveau déblocage (GBAN-84, GBAN-87) : avec lui et le remboursement créé automatiquement à son
     * échéance, l'encours prévisionnel du crédit ne dépasse son plafond à aucune date et ne devient jamais négatif.
     */
    public void verifierEncoursNouveauDeblocage(CreditSpot credit, BigDecimal montant, LocalDate dateEmission,
                                                LocalDate dateEcheance) {
        verifierEncoursDeblocage(credit, null, List.of(Mouvement.deblocage(montant, false, dateEmission, null),
                Mouvement.remboursement(montant, false, dateEcheance, null)));
    }

    /**
     * Encours daté d'un déblocage existant modifié (saisie, ou montant / date d'émission de sa transaction) : tel qu'il
     * sera après l'opération, il ne porte l'encours prévisionnel du crédit ni au-delà du plafond, ni sous zéro, à aucune
     * date.
     */
    public void verifierEncoursDeblocage(CreditSpot credit, Long deblocageId, BigDecimal montant, boolean paye,
                                         LocalDate dateEmission, LocalDate dateValeur) {
        verifierEncoursDeblocage(credit, deblocageId, List.of(Mouvement.deblocage(montant, paye, dateEmission, dateValeur)));
    }

    /**
     * Un déblocage qui quitte son crédit (suppression, changement de crédit) ne laisse aucun remboursement à découvert à
     * une date quelconque (GBAN-87).
     */
    public void verifierRetraitDeblocage(CreditSpot credit, Long deblocageId) {
        verifierEncoursDeblocage(credit, deblocageId, List.of());
    }

    private void verifierEncoursDeblocage(CreditSpot credit, Long deblocageId, List<Mouvement> apres) {
        calculateur.premierDepassement(credit.getId(), credit.getPlafond(), EncoursCreditSpotCalculateur.DEBLOCAGE,
                deblocageId, apres).ifPresent(pointe -> {
            throw new ValidationException("Le plafond du crédit spot (" + MontantFormatter.format(credit.getPlafond())
                    + " DH) serait dépassé le " + pointe.date().format(DATE_FMT) + " : l'encours prévisionnel atteindrait "
                    + MontantFormatter.format(pointe.encours()) + " DH à cette date (" + DEFINITION_ENCOURS + ").");
        });
        verifierDecouvert(credit, EncoursCreditSpotCalculateur.DEBLOCAGE, deblocageId, apres);
    }

    /**
     * Encours daté d'un remboursement saisi, modifié, déplacé ou supprimé (GBAN-84, GBAN-87) : l'encours prévisionnel de
     * son crédit ne dépasse le plafond à aucune date (un remboursement réduit ou reporté le fait remonter) et ne devient
     * jamais négatif (un remboursement ne précède pas les déblocages qui le couvrent). {@code apres} est le remboursement
     * tel qu'il sera sur ce crédit après l'opération ({@code null} s'il le quitte) ; {@code remboursementId} est nul pour
     * une création.
     */
    public void verifierEncoursRemboursement(CreditSpot credit, Long remboursementId, Mouvement apres) {
        List<Mouvement> ajouts = apres != null ? List.of(apres) : List.of();
        calculateur.premierDepassement(credit.getId(), credit.getPlafond(), EncoursCreditSpotCalculateur.REMBOURSEMENT,
                remboursementId, ajouts).ifPresent(pointe -> {
            throw new ValidationException("Opération impossible : l'encours prévisionnel du crédit spot atteindrait "
                    + MontantFormatter.format(pointe.encours()) + " DH le " + pointe.date().format(DATE_FMT)
                    + ", au-delà de son plafond de " + MontantFormatter.format(credit.getPlafond()) + " DH ("
                    + DEFINITION_ENCOURS + "). Réduisez ou supprimez d'abord un déblocage prévu.");
        });
        verifierDecouvert(credit, EncoursCreditSpotCalculateur.REMBOURSEMENT, remboursementId, ajouts);
    }

    private void verifierDecouvert(CreditSpot credit, String natureRetiree, Long idRetire, List<Mouvement> ajouts) {
        calculateur.premierDecouvert(credit.getId(), natureRetiree, idRetire, ajouts).ifPresent(pointe -> {
            throw new ValidationException("Opération impossible : le " + pointe.date().format(DATE_FMT)
                    + ", les remboursements du crédit spot dépasseraient ses déblocages de "
                    + MontantFormatter.format(pointe.encours().negate()) + " DH (" + DEFINITION_ENCOURS
                    + "). Un remboursement ne peut pas précéder les déblocages qui le couvrent.");
        });
    }

    /**
     * Le plafond d'un crédit ne descend pas sous le plus haut encours prévisionnel qu'il atteint (GBAN-84) : contrôlé
     * seulement quand le plafond baisse.
     */
    public void verifierBaissePlafond(CreditSpot credit, BigDecimal nouveauPlafond) {
        if (nouveauPlafond.compareTo(credit.getPlafond()) >= 0) {
            return;
        }
        calculateur.pointe(credit.getId())
                .filter(pointe -> pointe.encours().compareTo(nouveauPlafond) > 0)
                .ifPresent(pointe -> {
                    throw new ValidationException("Le plafond ne peut pas descendre sous l'encours prévisionnel du crédit spot, qui atteint "
                            + MontantFormatter.format(pointe.encours()) + " DH le " + pointe.date().format(DATE_FMT)
                            + " (" + DEFINITION_ENCOURS + ").");
                });
    }

    /**
     * Au paiement, et à la modification de la transaction, la date de valeur d'un déblocage ou d'un remboursement ne
     * précède pas sa date d'émission (GBAN-84).
     */
    public static void exigerValeurApresEmission(LocalDate dateValeur, LocalDate dateEmission) {
        if (dateValeur != null && dateEmission != null && dateValeur.isBefore(dateEmission)) {
            throw new ValidationException("La date de valeur (" + dateValeur.format(DATE_FMT)
                    + ") ne peut pas précéder la date d'émission de l'opération (" + dateEmission.format(DATE_FMT) + ").");
        }
    }

    /**
     * Les remboursements d'un crédit ne dépassent jamais ses déblocages, tous statuts confondus et payés contre payés. Ce
     * contrôle protège la baisse, la suppression, le changement de crédit et le retour à « prévu » d'un déblocage :
     * {@code nouveauMontant} est le montant du déblocage {@code deblocageId} après l'opération ({@code null} s'il quitte le
     * crédit), {@code payeApres} indique s'il sera alors payé.
     */
    public void verifierCouvertureRemboursements(Long creditId, Long deblocageId, BigDecimal nouveauMontant, boolean payeApres) {
        BigDecimal apport = nouveauMontant != null ? nouveauMontant : BigDecimal.ZERO;
        BigDecimal deblocages = repository.totalDebloque(creditId, deblocageId).add(apport);
        BigDecimal remboursements = remboursementRepository.totalRembourse(creditId, null);
        if (remboursements.compareTo(deblocages) > 0) {
            throw depassement(remboursements, deblocages, "", "Réduisez ou supprimez d'abord un remboursement prévu.");
        }
        BigDecimal deblocagesPayes = repository.totalDebloqueParStatut(creditId, StatutDeblocageCreditSpot.PAYE, deblocageId)
                .add(payeApres ? apport : BigDecimal.ZERO);
        BigDecimal remboursementsPayes =
                remboursementRepository.totalRembourseParStatut(creditId, StatutRemboursementCreditSpot.PAYE, null);
        if (remboursementsPayes.compareTo(deblocagesPayes) > 0) {
            throw depassement(remboursementsPayes, deblocagesPayes, " payés",
                    "Annulez d'abord la transaction d'un remboursement payé.");
        }
    }

    private static ValidationException depassement(BigDecimal remboursements, BigDecimal deblocages, String qualificatif,
                                                   String remede) {
        return new ValidationException("Opération impossible : les remboursements" + qualificatif + " du crédit spot ("
                + MontantFormatter.format(remboursements) + " DH) dépasseraient ses déblocages" + qualificatif + " ("
                + MontantFormatter.format(deblocages) + " DH). " + remede);
    }
}
