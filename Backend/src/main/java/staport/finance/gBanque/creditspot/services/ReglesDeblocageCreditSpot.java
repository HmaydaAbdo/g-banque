package staport.finance.gBanque.creditspot.services;

import java.math.BigDecimal;
import java.time.LocalDate;
import org.springframework.stereotype.Component;
import staport.finance.gBanque.creditspot.entities.CreditSpot;
import staport.finance.gBanque.creditspot.enums.StatutCreditSpot;
import staport.finance.gBanque.creditspot.repositories.DeblocageCreditSpotRepository;
import staport.finance.gBanque.exception.customExceptions.ValidationException;
import staport.finance.gBanque.reports.utils.MontantFormatter;

/**
 * Règles métier d'un déblocage de crédit spot, partagées par sa saisie (création, modification) et par la propagation
 * d'une modification de sa transaction (montant, date d'émission) : un seul endroit, jamais deux versions de la règle.
 */
@Component
public class ReglesDeblocageCreditSpot {

    private final DeblocageCreditSpotRepository repository;

    public ReglesDeblocageCreditSpot(DeblocageCreditSpotRepository repository) {
        this.repository = repository;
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
     * Refus net du dépassement du plafond : le total débloqué (prévus et payés) du crédit, avec ce montant, ne dépasse pas
     * son plafond. {@code exclureId} écarte le déblocage lui-même (modification) pour qu'il ne se compte pas deux fois.
     */
    public void verifierPlafond(CreditSpot credit, BigDecimal montant, Long exclureId) {
        BigDecimal dejaDebloque = repository.totalDebloque(credit.getId(), exclureId);
        BigDecimal total = dejaDebloque.add(montant);
        if (total.compareTo(credit.getPlafond()) > 0) {
            throw new ValidationException("Le plafond du crédit spot (" + MontantFormatter.format(credit.getPlafond())
                    + " DH) serait dépassé : " + MontantFormatter.format(dejaDebloque) + " DH déjà débloqués, ce déblocage de "
                    + MontantFormatter.format(montant) + " DH porterait le total à " + MontantFormatter.format(total) + " DH.");
        }
    }
}
