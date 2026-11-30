package staport.finance.gBanque.demandesCaution.repositories;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import staport.finance.gBanque.demandesCaution.entities.DemandeCaution;

import java.util.List;

public interface DemandeCautionRepository extends JpaRepository<DemandeCaution, Long>,
        JpaSpecificationExecutor<DemandeCaution> {
    long countByStatut(staport.finance.gBanque.demandesCaution.enums.StatutDemandeCaution statut);

    /** Demandes portant la même référence (sans casse ni espaces de bordure) — contrôle des doublons à l'import. */
    @Query("SELECT d FROM DemandeCaution d WHERE lower(trim(d.referenceContexte)) = lower(trim(:reference)) ORDER BY d.id")
    List<DemandeCaution> findByReference(@Param("reference") String reference);

    /** Demandes d'un état dont l'ouverture est postérieure à une date — recalcul après un changement des jours fériés. */
    List<DemandeCaution> findByStatutAndDateOuvertureAfterOrderByDateOuvertureAscIdAsc(
            staport.finance.gBanque.demandesCaution.enums.StatutDemandeCaution statut, java.time.LocalDate date);
}
