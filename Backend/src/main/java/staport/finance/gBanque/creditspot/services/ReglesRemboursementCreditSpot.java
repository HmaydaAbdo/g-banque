package staport.finance.gBanque.creditspot.services;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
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
 * Règles métier d'un remboursement de crédit spot (GBAN-68), partagées par sa saisie, sa validation et la propagation d'une
 * modification de sa transaction. Le total des remboursements d'un crédit ne dépasse jamais le total de ses déblocages :
 * à la saisie, prévus et payés des deux côtés ; au paiement, payés contre payés. Refus net, sans confirmation.
 */
@Component
public class ReglesRemboursementCreditSpot {

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final RemboursementCreditSpotRepository repository;
    private final DeblocageCreditSpotRepository deblocageRepository;

    public ReglesRemboursementCreditSpot(RemboursementCreditSpotRepository repository,
                                         DeblocageCreditSpotRepository deblocageRepository) {
        this.repository = repository;
        this.deblocageRepository = deblocageRepository;
    }

    /** Le crédit doit être actif pour recevoir ou conserver un remboursement prévu. */
    public void exigerCreditActif(CreditSpot credit) {
        if (credit.getStatut() == StatutCreditSpot.ARCHIVE) {
            throw new ValidationException("Le crédit spot " + credit.getId() + " est archivé : il ne reçoit plus de remboursement.");
        }
    }

    /**
     * La date d'émission d'un remboursement ne précède pas la date de début du crédit (GBAN-84) ; après sa date de fin,
     * elle reste permise.
     */
    public void verifierDateEmission(CreditSpot credit, LocalDate dateEmission) {
        if (dateEmission.isBefore(credit.getDateDebut())) {
            throw new ValidationException("La date d'émission du remboursement (" + dateEmission.format(DATE_FMT)
                    + ") ne peut pas précéder la date de début du crédit spot (" + credit.getDateDebut().format(DATE_FMT) + ").");
        }
    }

    /**
     * Saisie : les remboursements du crédit (prévus et payés, hors {@code exclureId}), avec ce montant, ne dépassent pas
     * ses déblocages (prévus et payés).
     */
    public void verifierSaisie(CreditSpot credit, BigDecimal montant, Long exclureId) {
        BigDecimal deblocages = deblocageRepository.totalDebloque(credit.getId(), null);
        BigDecimal total = repository.totalRembourse(credit.getId(), exclureId).add(montant);
        if (total.compareTo(deblocages) > 0) {
            throw depassement(total, deblocages, "");
        }
    }

    /**
     * Paiement : les remboursements payés du crédit (hors {@code exclureId}), avec ce montant, ne dépassent pas ses
     * déblocages payés.
     */
    public void verifierPaiement(CreditSpot credit, BigDecimal montant, Long exclureId) {
        BigDecimal deblocagesPayes = deblocageRepository.totalDebloqueParStatut(credit.getId(), StatutDeblocageCreditSpot.PAYE, null);
        BigDecimal total = repository.totalRembourseParStatut(credit.getId(), StatutRemboursementCreditSpot.PAYE, exclureId)
                .add(montant);
        if (total.compareTo(deblocagesPayes) > 0) {
            throw depassement(total, deblocagesPayes, " payés");
        }
    }

    private static ValidationException depassement(BigDecimal remboursements, BigDecimal deblocages, String qualificatif) {
        return new ValidationException("Les remboursements" + qualificatif + " du crédit spot atteindraient "
                + MontantFormatter.format(remboursements) + " DH, au-delà de ses déblocages" + qualificatif + " ("
                + MontantFormatter.format(deblocages) + " DH).");
    }
}
