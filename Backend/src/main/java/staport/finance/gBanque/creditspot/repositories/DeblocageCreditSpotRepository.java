package staport.finance.gBanque.creditspot.repositories;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import staport.finance.gBanque.creditspot.entities.DeblocageCreditSpot;
import staport.finance.gBanque.creditspot.enums.StatutDeblocageCreditSpot;

@Repository
public interface DeblocageCreditSpotRepository
        extends JpaRepository<DeblocageCreditSpot, Long>, JpaSpecificationExecutor<DeblocageCreditSpot> {

    @Override
    @EntityGraph(attributePaths = {"creditSpot", "creditSpot.banque"})
    Optional<DeblocageCreditSpot> findById(Long id);

    @Override
    @EntityGraph(attributePaths = {"creditSpot", "creditSpot.banque"})
    Page<DeblocageCreditSpot> findAll(Specification<DeblocageCreditSpot> spec, Pageable pageable);

    @Override
    @EntityGraph(attributePaths = {"creditSpot", "creditSpot.banque"})
    List<DeblocageCreditSpot> findAll(Specification<DeblocageCreditSpot> spec, Sort sort);

    boolean existsByCreditSpotId(Long creditSpotId);

    /** Opérations du crédit au statut donné (calcul des agios du crédit). */
    List<DeblocageCreditSpot> findByCreditSpotIdAndStatut(Long creditSpotId, StatutDeblocageCreditSpot statut);

    boolean existsByCreditSpotIdAndStatut(Long creditSpotId, StatutDeblocageCreditSpot statut);

    /** Tous les déblocages des crédits donnés (encours et disponible, GBAN-71). */
    @Query("select d from DeblocageCreditSpot d where d.creditSpot.id in :creditIds")
    List<DeblocageCreditSpot> deCredits(@Param("creditIds") java.util.Collection<Long> creditIds);

    /** Total débloqué sur le crédit (prévus et payés), hors le déblocage {@code exclureId} s'il est fourni. */
    @Query("select coalesce(sum(d.montant), 0) from DeblocageCreditSpot d "
            + "where d.creditSpot.id = :creditId and (:exclureId is null or d.id <> :exclureId)")
    BigDecimal totalDebloque(@Param("creditId") Long creditId, @Param("exclureId") Long exclureId);

    /** Total débloqué au statut donné, hors le déblocage {@code exclureId} s'il est fourni. */
    @Query("select coalesce(sum(d.montant), 0) from DeblocageCreditSpot d "
            + "where d.creditSpot.id = :creditId and d.statut = :statut and (:exclureId is null or d.id <> :exclureId)")
    BigDecimal totalDebloqueParStatut(@Param("creditId") Long creditId, @Param("statut") StatutDeblocageCreditSpot statut,
                                      @Param("exclureId") Long exclureId);

    /** Premier déblocage du crédit dont l'émission sort de la période donnée (garde de la modification du crédit). */
    @Query("select d from DeblocageCreditSpot d where d.creditSpot.id = :creditId "
            + "and (d.dateEmission < :debut or d.dateEmission > :fin) order by d.dateEmission asc, d.id asc")
    List<DeblocageCreditSpot> horsPeriode(@Param("creditId") Long creditId, @Param("debut") LocalDate debut,
                                          @Param("fin") LocalDate fin, Pageable pageable);
}
