package staport.finance.gBanque.demandesCaution.repositories;

import org.springframework.data.jpa.repository.JpaRepository;
import staport.finance.gBanque.demandesCaution.entities.DossierSignature;

public interface DossierSignatureRepository extends JpaRepository<DossierSignature, Long> {
}
