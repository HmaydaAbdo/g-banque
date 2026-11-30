package staport.finance.gBanque.demandesCaution.config.repositories;

import org.springframework.data.jpa.repository.JpaRepository;
import staport.finance.gBanque.demandesCaution.config.entities.JourFeriePonctuel;

import java.time.LocalDate;

public interface JourFeriePonctuelRepository extends JpaRepository<JourFeriePonctuel, Long> {

    boolean existsByDate(LocalDate date);
}
