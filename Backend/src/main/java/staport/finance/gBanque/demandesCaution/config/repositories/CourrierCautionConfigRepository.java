package staport.finance.gBanque.demandesCaution.config.repositories;

import org.springframework.data.jpa.repository.JpaRepository;
import staport.finance.gBanque.demandesCaution.config.entities.CourrierCautionConfig;

public interface CourrierCautionConfigRepository extends JpaRepository<CourrierCautionConfig, Long> {
}
