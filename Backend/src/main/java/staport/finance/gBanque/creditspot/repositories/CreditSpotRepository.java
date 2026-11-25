package staport.finance.gBanque.creditspot.repositories;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;
import staport.finance.gBanque.creditspot.entities.CreditSpot;
import staport.finance.gBanque.creditspot.enums.StatutCreditSpot;

import java.util.List;
import java.util.Optional;

@Repository
public interface CreditSpotRepository extends JpaRepository<CreditSpot, Long>, JpaSpecificationExecutor<CreditSpot> {

    @Override
    @EntityGraph(attributePaths = "banque")
    Optional<CreditSpot> findById(Long id);

    @Override
    @EntityGraph(attributePaths = "banque")
    Page<CreditSpot> findAll(Specification<CreditSpot> spec, Pageable pageable);

    @Override
    @EntityGraph(attributePaths = "banque")
    List<CreditSpot> findAll(Specification<CreditSpot> spec, Sort sort);

    long countByStatut(StatutCreditSpot statut);

    /** Crédits au statut donné, les plus proches de leur fin d'abord (surveillance de l'expiration, GBAN-71). */
    @EntityGraph(attributePaths = "banque")
    List<CreditSpot> findByStatutOrderByDateFinAsc(StatutCreditSpot statut);
}
