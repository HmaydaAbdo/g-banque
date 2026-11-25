package staport.finance.gBanque.creditspot.services;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.springframework.stereotype.Component;
import staport.finance.gBanque.creditspot.dtos.response.MouvementEncoursCreditSpotDto;
import staport.finance.gBanque.creditspot.entities.DeblocageCreditSpot;
import staport.finance.gBanque.creditspot.entities.RemboursementCreditSpot;
import staport.finance.gBanque.creditspot.enums.StatutDeblocageCreditSpot;
import staport.finance.gBanque.creditspot.enums.StatutRemboursementCreditSpot;
import staport.finance.gBanque.creditspot.repositories.DeblocageCreditSpotRepository;
import staport.finance.gBanque.creditspot.repositories.RemboursementCreditSpotRepository;
import staport.finance.gBanque.exception.customExceptions.ValidationException;

/**
 * Encours et disponible d'un crédit spot à une date D (GBAN-71), sur le modèle des lignes fonctionnelles de préfinancement :
 * encours = déblocages − remboursements comptés à D ; disponible = plafond − encours. Un mouvement payé compte à partir de
 * sa date de valeur (incluse), un mouvement prévu à partir de sa date d'émission ; en vue « payé uniquement », les prévus ne
 * comptent pas. Rien n'est stocké : tout est calculé à l'affichage, en un seul endroit.
 */
@Component
public class EncoursCreditSpotCalculateur {

    public static final String DEBLOCAGE = "DEBLOCAGE";
    public static final String REMBOURSEMENT = "REMBOURSEMENT";

    private final DeblocageCreditSpotRepository deblocageRepository;
    private final RemboursementCreditSpotRepository remboursementRepository;

    public EncoursCreditSpotCalculateur(DeblocageCreditSpotRepository deblocageRepository,
                                        RemboursementCreditSpotRepository remboursementRepository) {
        this.deblocageRepository = deblocageRepository;
        this.remboursementRepository = remboursementRepository;
    }

    /** Date de consultation : aujourd'hui par défaut, jamais dans le futur. */
    public LocalDate resoudreDate(LocalDate dateReference) {
        LocalDate aujourdhui = LocalDate.now();
        if (dateReference == null) {
            return aujourdhui;
        }
        if (dateReference.isAfter(aujourdhui)) {
            throw new ValidationException("La date de consultation (" + dateReference
                    + ") ne peut pas être postérieure à aujourd'hui. Choisissez la date du jour ou une date passée.");
        }
        return dateReference;
    }

    /** Encours de chacun des crédits donnés à la date D (zéro pour un crédit sans mouvement compté). */
    public Map<Long, BigDecimal> encours(Collection<Long> creditIds, LocalDate date, boolean payeSeulement) {
        Map<Long, BigDecimal> encours = new HashMap<>();
        if (creditIds.isEmpty()) {
            return encours;
        }
        creditIds.forEach(id -> encours.put(id, BigDecimal.ZERO));
        mouvements(creditIds)
                .filter(m -> m.compteAu(date, payeSeulement))
                .forEach(m -> encours.merge(m.creditId(), m.signe(), BigDecimal::add));
        return encours;
    }

    /** Mouvements d'un crédit comptés à la date D, dans l'ordre de leur prise en compte : leur solde est l'encours. */
    public List<MouvementEncoursCreditSpotDto> mouvementsComptes(Long creditId, LocalDate date, boolean payeSeulement) {
        return mouvements(List.of(creditId))
                .filter(m -> m.compteAu(date, payeSeulement))
                .sorted(Comparator.comparing(Mouvement::dateComptee)
                        .thenComparing(m -> REMBOURSEMENT.equals(m.nature()))
                        .thenComparing(Mouvement::id))
                .map(Mouvement::versDto)
                .toList();
    }

    private Stream<Mouvement> mouvements(Collection<Long> creditIds) {
        Stream<Mouvement> deblocages = deblocageRepository.deCredits(creditIds).stream().map(EncoursCreditSpotCalculateur::de);
        Stream<Mouvement> remboursements = remboursementRepository.deCredits(creditIds).stream().map(EncoursCreditSpotCalculateur::de);
        return Stream.concat(deblocages, remboursements);
    }

    private static Mouvement de(DeblocageCreditSpot d) {
        return new Mouvement(DEBLOCAGE, d.getCreditSpot().getId(), d.getId(), d.getLibelle(), d.getMontant(),
                d.getStatut() == StatutDeblocageCreditSpot.PAYE, d.getDateEmission(), d.getDateValeur());
    }

    private static Mouvement de(RemboursementCreditSpot r) {
        return new Mouvement(REMBOURSEMENT, r.getCreditSpot().getId(), r.getId(), r.getLibelle(), r.getMontant(),
                r.getStatut() == StatutRemboursementCreditSpot.PAYE, r.getDateEmission(), r.getDateValeur());
    }

    /** Un déblocage ou un remboursement, avec la règle qui dit à partir de quand il compte. */
    private record Mouvement(String nature, Long creditId, Long id, String libelle, BigDecimal montant, boolean paye,
                             LocalDate dateEmission, LocalDate dateValeur) {

        LocalDate dateComptee() {
            return paye && dateValeur != null ? dateValeur : dateEmission;
        }

        boolean compteAu(LocalDate date, boolean payeSeulement) {
            return (paye || !payeSeulement) && !dateComptee().isAfter(date);
        }

        BigDecimal signe() {
            return DEBLOCAGE.equals(nature) ? montant : montant.negate();
        }

        MouvementEncoursCreditSpotDto versDto() {
            return new MouvementEncoursCreditSpotDto(nature, id, libelle, montant, paye ? "PAYE" : "PREVU",
                    dateEmission, dateValeur, dateComptee());
        }
    }
}
