package staport.finance.gBanque.demandesCaution.config.repositories;

import org.springframework.data.jpa.repository.JpaRepository;
import staport.finance.gBanque.demandesCaution.config.entities.DemandeCautionParametres;

public interface DemandeCautionParametresRepository extends JpaRepository<DemandeCautionParametres, Long> {
}
