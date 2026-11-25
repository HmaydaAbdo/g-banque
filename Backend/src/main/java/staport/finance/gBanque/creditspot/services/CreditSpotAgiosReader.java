package staport.finance.gBanque.creditspot.services;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import staport.finance.gBanque.Agios.service.calculateurs.CreditSpotAgiosCalcul;
import staport.finance.gBanque.Agios.service.calculateurs.CreditSpotAgiosCalcul.Mouvement;
import staport.finance.gBanque.creditspot.entities.CreditSpot;
import staport.finance.gBanque.creditspot.enums.StatutDeblocageCreditSpot;
import staport.finance.gBanque.creditspot.enums.StatutRemboursementCreditSpot;
import staport.finance.gBanque.creditspot.repositories.DeblocageCreditSpotRepository;
import staport.finance.gBanque.creditspot.repositories.RemboursementCreditSpotRepository;
import staport.finance.gBanque.exception.customExceptions.ValidationException;

/**
 * Lecture du calcul des agios d'un crédit spot (GBAN-70) : les déblocages et remboursements payés du crédit, passés au
 * calcul « premier débloqué, premier remboursé ». Sert à leur mise à jour et à la fiche de calcul d'un agios.
 */
@Component
public class CreditSpotAgiosReader {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    /** Calcul d'un remboursement et l'opération qui l'origine, pour la fiche de calcul de son agios. */
    public record Fiche(String origine, CreditSpotAgiosCalcul.Resultat calcul) { }

    private final DeblocageCreditSpotRepository deblocageRepository;
    private final RemboursementCreditSpotRepository remboursementRepository;

    public CreditSpotAgiosReader(DeblocageCreditSpotRepository deblocageRepository,
                                 RemboursementCreditSpotRepository remboursementRepository) {
        this.deblocageRepository = deblocageRepository;
        this.remboursementRepository = remboursementRepository;
    }

    /** Calcul de chaque remboursement payé du crédit, par identifiant de remboursement. */
    public Map<Long, CreditSpotAgiosCalcul.Resultat> calculer(CreditSpot credit) {
        List<Mouvement> deblocages = deblocageRepository.findByCreditSpotIdAndStatut(credit.getId(), StatutDeblocageCreditSpot.PAYE)
                .stream().map(d -> mouvement(d.getId(), d.getMontant(), d.getDateValeur(), "du déblocage")).toList();
        List<Mouvement> remboursements = remboursementRepository
                .findByCreditSpotIdAndStatut(credit.getId(), StatutRemboursementCreditSpot.PAYE)
                .stream().map(r -> mouvement(r.getId(), r.getMontant(), r.getDateValeur(), "du remboursement")).toList();
        return CreditSpotAgiosCalcul.calculer(credit.getTauxAnnuel(), deblocages, remboursements);
    }

    /** Fiche de calcul du remboursement payé donné ; vide s'il n'existe pas ou n'est pas payé. */
    @Transactional(readOnly = true)
    public Optional<Fiche> fiche(Long remboursementId) {
        return remboursementRepository.findById(remboursementId).flatMap(r -> {
            var calcul = calculer(r.getCreditSpot()).get(remboursementId);
            if (calcul == null) {
                return Optional.empty();
            }
            String origine = "Remboursement du " + DATE.format(r.getDateValeur()) + " – crédit spot n° " + r.getCreditSpot().getId();
            return Optional.of(new Fiche(origine, calcul));
        });
    }

    private static Mouvement mouvement(Long id, BigDecimal montant, LocalDate dateValeur, String nature) {
        if (dateValeur == null) {
            throw new ValidationException("La date de valeur " + nature + " payé " + id
                    + " est manquante : impossible de calculer les agios du crédit spot.");
        }
        return new Mouvement(id, montant, dateValeur);
    }
}
