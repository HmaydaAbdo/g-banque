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
import staport.finance.gBanque.creditspot.entities.RemboursementCreditSpot;
import staport.finance.gBanque.creditspot.enums.StatutRemboursementCreditSpot;

@Repository
public interface RemboursementCreditSpotRepository
        extends JpaRepository<RemboursementCreditSpot, Long>, JpaSpecificationExecutor<RemboursementCreditSpot> {

    @Override
    @EntityGraph(attributePaths = {"creditSpot", "creditSpot.banque"})
    Optional<RemboursementCreditSpot> findById(Long id);

    @Override
    @EntityGraph(attributePaths = {"creditSpot", "creditSpot.banque"})
    Page<RemboursementCreditSpot> findAll(Specification<RemboursementCreditSpot> spec, Pageable pageable);

    @Override
    @EntityGraph(attributePaths = {"creditSpot", "creditSpot.banque"})
    List<RemboursementCreditSpot> findAll(Specification<RemboursementCreditSpot> spec, Sort sort);

    boolean existsByCreditSpotId(Long creditSpotId);

    /** Opérations du crédit au statut donné (calcul des agios du crédit). */
    List<RemboursementCreditSpot> findByCreditSpotIdAndStatut(Long creditSpotId, StatutRemboursementCreditSpot statut);

    boolean existsByCreditSpotIdAndStatut(Long creditSpotId, StatutRemboursementCreditSpot statut);

    /** Tous les remboursements des crédits donnés (encours et disponible, GBAN-71). */
    @Query("select r from RemboursementCreditSpot r where r.creditSpot.id in :creditIds")
    List<RemboursementCreditSpot> deCredits(@Param("creditIds") java.util.Collection<Long> creditIds);

    /** Total remboursé sur le crédit, tous statuts confondus, hors le remboursement {@code exclureId} s'il est fourni. */
    @Query("select coalesce(sum(r.montant), 0) from RemboursementCreditSpot r "
            + "where r.creditSpot.id = :creditId and (:exclureId is null or r.id <> :exclureId)")
    BigDecimal totalRembourse(@Param("creditId") Long creditId, @Param("exclureId") Long exclureId);

    /** Total remboursé au statut donné, hors le remboursement {@code exclureId} s'il est fourni. */
    @Query("select coalesce(sum(r.montant), 0) from RemboursementCreditSpot r "
            + "where r.creditSpot.id = :creditId and r.statut = :statut and (:exclureId is null or r.id <> :exclureId)")
    BigDecimal totalRembourseParStatut(@Param("creditId") Long creditId, @Param("statut") StatutRemboursementCreditSpot statut,
                                       @Param("exclureId") Long exclureId);

    /** Premier remboursement du crédit émis avant la date donnée (garde de la modification du crédit, GBAN-84). */
    @Query("select r from RemboursementCreditSpot r where r.creditSpot.id = :creditId and r.dateEmission < :debut "
            + "order by r.dateEmission asc, r.id asc")
    List<RemboursementCreditSpot> emisAvant(@Param("creditId") Long creditId, @Param("debut") LocalDate debut,
                                            Pageable pageable);
}
