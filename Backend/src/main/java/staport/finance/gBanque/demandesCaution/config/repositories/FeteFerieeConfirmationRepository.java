package staport.finance.gBanque.demandesCaution.config.repositories;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import staport.finance.gBanque.demandesCaution.config.entities.FeteFerieeConfirmation;

import java.util.List;
import java.util.Optional;

public interface FeteFerieeConfirmationRepository extends JpaRepository<FeteFerieeConfirmation, Long> {

    /** Toutes les dates confirmées, avec leur fête chargée dans la même requête. */
    @Query("select c from FeteFerieeConfirmation c join fetch c.fete")
    List<FeteFerieeConfirmation> findAllAvecFete();

    Optional<FeteFerieeConfirmation> findByFete_IdAndAnneeHegire(Long feteId, int anneeHegire);
}
