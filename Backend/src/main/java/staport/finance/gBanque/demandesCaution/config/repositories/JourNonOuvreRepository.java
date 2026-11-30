package staport.finance.gBanque.demandesCaution.config.repositories;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import staport.finance.gBanque.demandesCaution.config.entities.JourNonOuvre;

import java.time.LocalDate;
import java.util.List;

public interface JourNonOuvreRepository extends JpaRepository<JourNonOuvre, Long> {

    List<JourNonOuvre> findByDateBetweenOrderByDateAscIdAsc(LocalDate debut, LocalDate fin);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("DELETE FROM JourNonOuvre j WHERE j.date BETWEEN :debut AND :fin")
    void supprimerEntre(LocalDate debut, LocalDate fin);
}
