package staport.finance.gBanque.fraisBancaires.arreteCompte.repositories;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import staport.finance.gBanque.fraisBancaires.arreteCompte.entities.FraisArreteCompteConfig;

import java.util.List;

@Repository
public interface FraisArreteCompteConfigRepository extends JpaRepository<FraisArreteCompteConfig, Long> {

    boolean existsByBanque_Id(Long banqueId);

    boolean existsByBanque_IdAndIdNot(Long banqueId, Long id);

    @Query("select c from FraisArreteCompteConfig c join fetch c.banque order by c.banque.nom")
    List<FraisArreteCompteConfig> findAllAvecBanque();
}
