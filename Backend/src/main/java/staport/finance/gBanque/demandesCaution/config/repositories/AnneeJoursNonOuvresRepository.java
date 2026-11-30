package staport.finance.gBanque.demandesCaution.config.repositories;

import org.springframework.data.jpa.repository.JpaRepository;
import staport.finance.gBanque.demandesCaution.config.entities.AnneeJoursNonOuvres;

public interface AnneeJoursNonOuvresRepository extends JpaRepository<AnneeJoursNonOuvres, Integer> {
}
