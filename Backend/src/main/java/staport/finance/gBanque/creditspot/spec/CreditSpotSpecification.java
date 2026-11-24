package staport.finance.gBanque.creditspot.spec;

import org.springframework.data.jpa.domain.Specification;
import staport.finance.gBanque.creditspot.dtos.request.CreditSpotSearchDto;
import staport.finance.gBanque.creditspot.entities.CreditSpot;

public final class CreditSpotSpecification {

    private CreditSpotSpecification() {
    }

    public static Specification<CreditSpot> searchByCriteria(CreditSpotSearchDto dto) {
        return (root, query, cb) -> {
            var predicate = cb.conjunction();
            if (dto == null) {
                return predicate;
            }
            if (dto.banqueId() != null) {
                predicate = cb.and(predicate, cb.equal(root.get("banque").get("id"), dto.banqueId()));
            }
            if (dto.statut() != null) {
                predicate = cb.and(predicate, cb.equal(root.get("statut"), dto.statut()));
            }
            return predicate;
        };
    }
}
