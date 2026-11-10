package staport.finance.gBanque.demandesCaution.repositories;

import org.springframework.data.jpa.repository.JpaRepository;
import staport.finance.gBanque.demandesCaution.entities.ModeleStandardBanqueCaution;

import java.util.Optional;

public interface ModeleStandardBanqueCautionRepository extends JpaRepository<ModeleStandardBanqueCaution, Long> {
    Optional<ModeleStandardBanqueCaution> findByBanqueId(Long banqueId);
}
