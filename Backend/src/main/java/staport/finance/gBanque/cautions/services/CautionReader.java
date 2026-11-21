package staport.finance.gBanque.cautions.services;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import staport.finance.gBanque.cautions.entities.Caution;
import staport.finance.gBanque.cautions.repository.CautionRepository;

import java.time.LocalDate;
import java.util.List;

/**
 * Façade de lecture cross-domaine pour les cautions.
 *
 * <p>Le calcul d'encours des lignes fonctionnelles de caution a besoin de lire les cautions sans jamais injecter
 * {@link CautionRepository} hors du module (même principe que {@code LcnReader}).
 */
@Component
public class CautionReader {

    private final CautionRepository cautionRepository;

    public CautionReader(CautionRepository cautionRepository) {
        this.cautionRepository = cautionRepository;
    }

    /**
     * Cautions d'une banque qui mobilisent le plafond à la date donnée : prise à cette date ou avant, main levée
     * absente ou postérieure à cette date (la main levée libère le plafond le jour même).
     */
    @Transactional(readOnly = true)
    public List<Caution> findMobilisantesALaDate(Long banqueId, LocalDate date) {
        return cautionRepository.findMobilisantesALaDate(banqueId, date);
    }
}
