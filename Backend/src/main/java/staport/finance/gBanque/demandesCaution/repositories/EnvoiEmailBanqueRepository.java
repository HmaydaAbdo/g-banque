package staport.finance.gBanque.demandesCaution.repositories;

import org.springframework.data.jpa.repository.JpaRepository;
import staport.finance.gBanque.demandesCaution.entities.EnvoiEmailBanque;

import java.util.List;

public interface EnvoiEmailBanqueRepository extends JpaRepository<EnvoiEmailBanque, Long> {
    List<EnvoiEmailBanque> findByDossierIdOrderByEnvoyeLeDesc(Long dossierId);

    boolean existsByDossierIdAndBanqueId(Long dossierId, Long banqueId);
}
