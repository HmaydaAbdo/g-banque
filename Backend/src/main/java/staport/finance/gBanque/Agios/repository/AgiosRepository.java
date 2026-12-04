package staport.finance.gBanque.Agios.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;
import staport.finance.gBanque.Agios.entities.Agios;
import staport.finance.gBanque.prefinancement.enums.Status;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

@Repository
public interface AgiosRepository extends JpaRepository<Agios, Long>, JpaSpecificationExecutor<Agios> {

    /**
     * Agios principal repris pour une période (type, période, année) d'une banque : il porte lui-même son calculé et son
     * détail journalier. Les compléments (liés à un principal) sont exclus.
     */
    Optional<Agios> findFirstByBanqueIdAndTypeAgiosAndPeriodeNumeroAndAnneeAndAgiosPrincipalIdIsNullOrderByIdAsc(
            Long banqueId, staport.finance.gBanque.Agios.enums.TypeAgios typeAgios, Integer periodeNumero, Integer annee);

    /**
     * Agios principaux (hors compléments) d'une banque pour un type et une période : un par marché pour le préfinancement
     * trimestriel, les droits constatés et le factoring (GBAN-92), ou l'agios sans marché d'une période antérieure à la
     * division par marché.
     */
    List<Agios> findByBanqueIdAndTypeAgiosAndPeriodeNumeroAndAnneeAndAgiosPrincipalIdIsNullOrderByIdAsc(
            Long banqueId, staport.finance.gBanque.Agios.enums.TypeAgios typeAgios, Integer periodeNumero, Integer annee);

    /** Agios principaux (hors compléments) d'une banque pour une périodicité, un numéro de période et une année. */
    List<Agios> findByBanqueIdAndPeriodiciteAndPeriodeNumeroAndAnneeAndAgiosPrincipalIdIsNullOrderByIdAsc(
            Long banqueId, String periodicite, Integer periodeNumero, Integer annee);

    /** Somme des facturés des compléments de chaque agios principal donné : [id du principal, total]. */
    @Query("select a.agiosPrincipalId, sum(a.montantFacture) from Agios a "
            + "where a.agiosPrincipalId in :principalIds and a.montantFacture is not null group by a.agiosPrincipalId")
    List<Object[]> sumFactureComplementsParPrincipal(@Param("principalIds") Collection<Long> principalIds);

    /** Agios de marché fusionnés dans un groupe (GBAN-93), par marché. */
    @Query("select a from Agios a left join a.marche m where a.agiosGroupeId = :groupeId order by m.numero, a.id")
    List<Agios> findMembresDuGroupe(@Param("groupeId") Long groupeId);

    /** Agios de marché du statut donné, ni fusionnés ni compléments : candidats à une fusion, avec banque et marché. */
    @Query("select a from Agios a join fetch a.banque b join fetch a.marche m where a.status = :statut "
            + "and a.groupe = false and a.agiosGroupeId is null and a.agiosPrincipalId is null "
            + "order by b.nom, a.typeAgios, a.annee, a.periodeNumero, m.numero, a.id")
    List<Agios> findAgiosDeMarcheFusionnables(@Param("statut") Status statut);

    /** Agios donnés, verrouillés pour la fusion (GBAN-93). */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from Agios a where a.id in :ids order by a.id")
    List<Agios> findAllByIdForUpdate(@Param("ids") Collection<Long> ids);

    /** Vrai si au moins un complément est rattaché à cet agios principal. */
    boolean existsByAgiosPrincipalId(Long agiosPrincipalId);

    /** Compléments d'un agios principal, du plus ancien au plus récent. */
    List<Agios> findByAgiosPrincipalIdOrderByDateEmissionAscIdAsc(Long agiosPrincipalId);

    Optional<Agios> findByLcnId(Long lcnId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from Agios a where a.lcnId = :lcnId")
    Optional<Agios> findByLcnIdForUpdate(@Param("lcnId") Long lcnId);

    Optional<Agios> findByPrefinancementId(Long prefinancementId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from Agios a where a.prefinancementId = :prefinancementId")
    Optional<Agios> findByPrefinancementIdForUpdate(@Param("prefinancementId") Long prefinancementId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from Agios a where a.remboursementCreditSpotId = :remboursementId")
    Optional<Agios> findByRemboursementCreditSpotIdForUpdate(@Param("remboursementId") Long remboursementId);

    boolean existsByRemboursementCreditSpotId(Long remboursementId);

    /** Agios des remboursements de crédit spot donnés (lecture des listes de remboursements). */
    List<Agios> findByRemboursementCreditSpotIdIn(Collection<Long> remboursementIds);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from Agios a where a.id = :id")
    Optional<Agios> findByIdForUpdate(@Param("id") Long id);

    long countByStatus(Status status);
}
