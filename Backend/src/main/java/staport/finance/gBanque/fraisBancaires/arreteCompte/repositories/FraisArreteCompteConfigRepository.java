package staport.finance.gBanque.fraisBancaires.arreteCompte.repositories;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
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

    /**
     * Même liste, avec verrou en écriture sur les configurations : deux générations simultanées (planificateur et
     * rattrapage manuel, ou deux instances) s'exécutent l'une après l'autre, la seconde voit les frais de la première.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from FraisArreteCompteConfig c join fetch c.banque order by c.banque.nom")
    List<FraisArreteCompteConfig> findAllAvecBanquePourGeneration();
}
