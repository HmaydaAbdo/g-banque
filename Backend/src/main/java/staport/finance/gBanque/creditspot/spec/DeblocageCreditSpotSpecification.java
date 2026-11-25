package staport.finance.gBanque.creditspot.spec;

import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Predicate;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.springframework.data.jpa.domain.Specification;
import staport.finance.gBanque.creditspot.dtos.request.DeblocageCreditSpotSearchDto;
import staport.finance.gBanque.creditspot.entities.DeblocageCreditSpot;

public final class DeblocageCreditSpotSpecification {

    private DeblocageCreditSpotSpecification() {
    }

    public static Specification<DeblocageCreditSpot> searchByCriteria(DeblocageCreditSpotSearchDto dto) {
        return (root, query, cb) -> {
            if (dto == null) {
                return cb.conjunction();
            }
            List<Predicate> predicats = new ArrayList<>();
            if (dto.banqueId() != null) {
                predicats.add(cb.equal(root.get("creditSpot").get("banque").get("id"), dto.banqueId()));
            }
            if (dto.creditSpotId() != null) {
                predicats.add(cb.equal(root.get("creditSpot").get("id"), dto.creditSpotId()));
            }
            if (dto.libelle() != null && !dto.libelle().isBlank()) {
                predicats.add(cb.like(cb.lower(root.get("libelle")), "%" + dto.libelle().trim().toLowerCase() + "%"));
            }
            if (dto.observation() != null && !dto.observation().isBlank()) {
                predicats.add(cb.like(cb.lower(root.get("observation")), "%" + dto.observation().trim().toLowerCase() + "%"));
            }
            if (dto.statut() != null) {
                predicats.add(cb.equal(root.get("statut"), dto.statut()));
            }
            if (dto.montantMin() != null) {
                predicats.add(cb.greaterThanOrEqualTo(root.get("montant"), dto.montantMin()));
            }
            if (dto.montantMax() != null) {
                predicats.add(cb.lessThanOrEqualTo(root.get("montant"), dto.montantMax()));
            }
            periode(predicats, cb, root.get("dateEmission"), dto.dateEmissionDebut(), dto.dateEmissionFin());
            periode(predicats, cb, root.get("dateEcheance"), dto.dateEcheanceDebut(), dto.dateEcheanceFin());
            periode(predicats, cb, root.get("dateOperation"), dto.dateOperationDebut(), dto.dateOperationFin());
            periode(predicats, cb, root.get("dateValeur"), dto.dateValeurDebut(), dto.dateValeurFin());
            return cb.and(predicats.toArray(new Predicate[0]));
        };
    }

    private static void periode(List<Predicate> predicats, CriteriaBuilder cb, Path<LocalDate> champ,
                                LocalDate debut, LocalDate fin) {
        if (debut != null) {
            predicats.add(cb.greaterThanOrEqualTo(champ, debut));
        }
        if (fin != null) {
            predicats.add(cb.lessThanOrEqualTo(champ, fin));
        }
    }
}
