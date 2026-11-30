package staport.finance.gBanque.demandesCaution.config.repositories;

import org.springframework.data.jpa.repository.JpaRepository;
import staport.finance.gBanque.demandesCaution.config.entities.FeteFeriee;

public interface FeteFerieeRepository extends JpaRepository<FeteFeriee, Long> {
}
