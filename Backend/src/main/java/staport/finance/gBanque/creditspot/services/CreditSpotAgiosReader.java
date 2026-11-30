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
import staport.finance.gBanque.Agios.service.calculateurs.CreditSpotAgiosCalcul.Operations;
import staport.finance.gBanque.creditspot.entities.CreditSpot;
import staport.finance.gBanque.creditspot.enums.StatutDeblocageCreditSpot;
import staport.finance.gBanque.creditspot.enums.StatutRemboursementCreditSpot;
import staport.finance.gBanque.creditspot.repositories.DeblocageCreditSpotRepository;
import staport.finance.gBanque.creditspot.repositories.RemboursementCreditSpotRepository;
import staport.finance.gBanque.exception.customExceptions.ValidationException;

/**
 * Lecture du calcul des agios d'un crédit spot (GBAN-70, GBAN-87) : les déblocages et remboursements du crédit, payés à
 * leur date de valeur et prévus à leur date d'émission, passés au calcul « premier débloqué, premier remboursé ». Sert à
 * la mise à jour des agios (réels et prévisionnels) et à la fiche de calcul d'un agios.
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

    /** Calcul de chaque remboursement du crédit, payé ou prévu, par identifiant de remboursement. */
    public Map<Long, CreditSpotAgiosCalcul.Resultat> calculer(CreditSpot credit) {
        Long id = credit.getId();
        List<Mouvement> deblocagesPayes = deblocageRepository.findByCreditSpotIdAndStatut(id, StatutDeblocageCreditSpot.PAYE)
                .stream().map(d -> paye(d.getId(), d.getMontant(), d.getDateValeur(), "du déblocage")).toList();
        List<Mouvement> deblocagesPrevus = deblocageRepository.findByCreditSpotIdAndStatut(id, StatutDeblocageCreditSpot.PREVU)
                .stream().map(d -> new Mouvement(d.getId(), d.getMontant(), d.getDateEmission())).toList();
        List<Mouvement> remboursementsPayes = remboursementRepository
                .findByCreditSpotIdAndStatut(id, StatutRemboursementCreditSpot.PAYE)
                .stream().map(r -> paye(r.getId(), r.getMontant(), r.getDateValeur(), "du remboursement")).toList();
        List<Mouvement> remboursementsPrevus = remboursementRepository
                .findByCreditSpotIdAndStatut(id, StatutRemboursementCreditSpot.PREVU)
                .stream().map(r -> new Mouvement(r.getId(), r.getMontant(), r.getDateEmission())).toList();
        return CreditSpotAgiosCalcul.calculer(credit.getTauxAnnuel(),
                new Operations(deblocagesPayes, remboursementsPayes, deblocagesPrevus, remboursementsPrevus));
    }

    /** Fiche de calcul du remboursement donné (payé ou prévu) ; vide s'il n'existe pas. */
    @Transactional(readOnly = true)
    public Optional<Fiche> fiche(Long remboursementId) {
        return remboursementRepository.findById(remboursementId).flatMap(r -> {
            var calcul = calculer(r.getCreditSpot()).get(remboursementId);
            if (calcul == null) {
                return Optional.empty();
            }
            String nature = r.getStatut() == StatutRemboursementCreditSpot.PAYE ? "Remboursement du " : "Remboursement prévu du ";
            String origine = nature + DATE.format(calcul.remboursement().date()) + " – crédit spot n° " + r.getCreditSpot().getId();
            return Optional.of(new Fiche(origine, calcul));
        });
    }

    /**
     * Vrai si le remboursement est payé : l'agios d'un remboursement prévu est prévisionnel et ne se rapproche pas (la
     * banque facture au remboursement, GBAN-87).
     */
    @Transactional(readOnly = true)
    public boolean remboursementPaye(Long remboursementId) {
        return remboursementRepository.findById(remboursementId)
                .map(r -> r.getStatut() == StatutRemboursementCreditSpot.PAYE).orElse(false);
    }

    private static Mouvement paye(Long id, BigDecimal montant, LocalDate dateValeur, String nature) {
        if (dateValeur == null) {
            throw new ValidationException("La date de valeur " + nature + " payé " + id
                    + " est manquante : impossible de calculer les agios du crédit spot.");
        }
        return new Mouvement(id, montant, dateValeur);
    }
}
