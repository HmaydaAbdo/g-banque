package staport.finance.gBanque.Agios.repository;


import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import staport.finance.gBanque.Agios.entities.AgiosJournalier;
import staport.finance.gBanque.Agios.enums.TypeAgios;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface AgiosJournalierRepository extends JpaRepository<AgiosJournalier, Long> {

    // ── FC et types sans marché (marche IS NULL) ─────────────────────────────

    Optional<AgiosJournalier> findByDateValeurAndBanqueIdAndTypeAgiosAndMarcheIsNull(
            LocalDate dateValeur, Long banqueId, TypeAgios typeAgios);

    // ── Préfinancement et types avec marché (marche IS NOT NULL) ─────────────

    Optional<AgiosJournalier> findByDateValeurAndBanqueIdAndTypeAgiosAndMarcheId(
            LocalDate dateValeur, Long banqueId, TypeAgios typeAgios, Long marcheId);

    // ── Consultation ──────────────────────────────────────────────────────────

    List<AgiosJournalier> findByBanqueIdAndTypeAgiosAndDateValeurBetweenOrderByDateValeurAsc(
            Long banqueId, TypeAgios typeAgios, LocalDate debut, LocalDate fin);

    List<AgiosJournalier> findByAgiosId(Long agiosId);

    /** Détail journalier porté par un agios, par date puis par numéro de marché (marché absent en tête). */
    @Query("""
        SELECT j FROM AgiosJournalier j
        JOIN FETCH j.banque
        LEFT JOIN FETCH j.marche m
        WHERE j.agios.id = :agiosId
        ORDER BY j.dateValeur, m.numero
    """)
    List<AgiosJournalier> findDetailByAgiosId(@Param("agiosId") Long agiosId);

    /** Détail journalier des agios de marché d'un groupe (GBAN-93), par date puis par numéro de marché. */
    @Query("""
        SELECT j FROM AgiosJournalier j
        JOIN FETCH j.banque
        LEFT JOIN FETCH j.marche m
        WHERE j.agios.agiosGroupeId = :groupeId
        ORDER BY j.dateValeur, m.numero
    """)
    List<AgiosJournalier> findDetailDuGroupe(@Param("groupeId") Long groupeId);

    /** Vrai si l'agios porte son propre détail journalier (période reprise et calculée au sein de l'agios). */
    boolean existsByAgiosId(Long agiosId);
}
