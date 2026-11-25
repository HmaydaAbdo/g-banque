package staport.finance.gBanque.creditspot.services;

import java.math.BigDecimal;
import java.time.LocalDate;
import org.springframework.stereotype.Component;
import staport.finance.gBanque.creditspot.entities.CreditSpot;
import staport.finance.gBanque.creditspot.enums.StatutCreditSpot;
import staport.finance.gBanque.creditspot.enums.StatutDeblocageCreditSpot;
import staport.finance.gBanque.creditspot.enums.StatutRemboursementCreditSpot;
import staport.finance.gBanque.creditspot.repositories.DeblocageCreditSpotRepository;
import staport.finance.gBanque.creditspot.repositories.RemboursementCreditSpotRepository;
import staport.finance.gBanque.exception.customExceptions.ValidationException;
import staport.finance.gBanque.reports.utils.MontantFormatter;

/**
 * Règles métier d'un déblocage de crédit spot, partagées par sa saisie (création, modification) et par la propagation
 * d'une modification de sa transaction (montant, date d'émission) : un seul endroit, jamais deux versions de la règle.
 */
@Component
public class ReglesDeblocageCreditSpot {

    private final DeblocageCreditSpotRepository repository;
    private final RemboursementCreditSpotRepository remboursementRepository;

    public ReglesDeblocageCreditSpot(DeblocageCreditSpotRepository repository,
                                     RemboursementCreditSpotRepository remboursementRepository) {
        this.repository = repository;
        this.remboursementRepository = remboursementRepository;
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
                    + credit.getDateDebut() + " au " + credit.getDateFin() + ").");
        }
    }

    /**
     * Refus net du dépassement du plafond (contrôle B, GBAN-68) : l'engagé du crédit (déblocages prévus et payés moins
     * remboursements payés), avec ce montant, ne dépasse pas son plafond. {@code exclureId} écarte le déblocage lui-même
     * (modification) pour qu'il ne se compte pas deux fois.
     */
    public void verifierPlafond(CreditSpot credit, BigDecimal montant, Long exclureId) {
        BigDecimal engage = engage(credit.getId(), exclureId);
        BigDecimal total = engage.add(montant);
        if (total.compareTo(credit.getPlafond()) > 0) {
            throw new ValidationException("Le plafond du crédit spot (" + MontantFormatter.format(credit.getPlafond())
                    + " DH) serait dépassé : " + MontantFormatter.format(engage) + " DH déjà engagés (déblocages moins "
                    + "remboursements payés), ce déblocage de " + MontantFormatter.format(montant) + " DH porterait le total à "
                    + MontantFormatter.format(total) + " DH.");
        }
    }

    /** Engagé du crédit : déblocages prévus et payés (hors {@code exclureId}) moins remboursements payés. */
    public BigDecimal engage(Long creditId, Long exclureId) {
        return repository.totalDebloque(creditId, exclureId)
                .subtract(remboursementRepository.totalRembourseParStatut(creditId, StatutRemboursementCreditSpot.PAYE, null));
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
