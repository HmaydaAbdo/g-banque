package staport.finance.gBanque.Agios.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;
import staport.finance.gBanque.Agios.entities.Agios;
import staport.finance.gBanque.prefinancement.enums.Status;

import java.time.LocalDate;
import java.util.Optional;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

@Repository
public interface AgiosRepository extends JpaRepository<Agios, Long>, JpaSpecificationExecutor<Agios> {

    /** Agios repris pour une période (type, période, année) d'une banque : porte lui-même son calculé et son détail journalier. */
    Optional<Agios> findFirstByBanqueIdAndTypeAgiosAndPeriodeNumeroAndAnneeOrderByIdAsc(
            Long banqueId, staport.finance.gBanque.Agios.enums.TypeAgios typeAgios, Integer periodeNumero, Integer annee);

    Optional<Agios> findByLcnId(Long lcnId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from Agios a where a.lcnId = :lcnId")
    Optional<Agios> findByLcnIdForUpdate(@Param("lcnId") Long lcnId);

    Optional<Agios> findByPrefinancementId(Long prefinancementId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from Agios a where a.prefinancementId = :prefinancementId")
    Optional<Agios> findByPrefinancementIdForUpdate(@Param("prefinancementId") Long prefinancementId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from Agios a where a.id = :id")
    Optional<Agios> findByIdForUpdate(@Param("id") Long id);

    boolean existsByBanqueIdAndLibelleAndDateEmissionBetween(
            Long banqueId, String libelle, LocalDate start, LocalDate end);

    long countByStatus(Status status);
}
