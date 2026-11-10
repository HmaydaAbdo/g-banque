package staport.finance.gBanque.demandesCaution.repositories;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import staport.finance.gBanque.demandesCaution.entities.DemandeCaution;

public interface DemandeCautionRepository extends JpaRepository<DemandeCaution, Long>,
        JpaSpecificationExecutor<DemandeCaution> {
    long countByStatut(staport.finance.gBanque.demandesCaution.enums.StatutDemandeCaution statut);
}
