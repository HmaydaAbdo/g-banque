package staport.finance.gBanque.demandesCaution.config.services;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import staport.finance.gBanque.audit.AuditOperation;
import staport.finance.gBanque.audit.AuditableAction;
import staport.finance.gBanque.demandesCaution.config.dtos.DelaiOuvertureRequestDto;
import staport.finance.gBanque.demandesCaution.config.dtos.DemandeCautionParametresResponseDto;
import staport.finance.gBanque.demandesCaution.config.entities.DemandeCautionParametres;
import staport.finance.gBanque.demandesCaution.config.repositories.DemandeCautionParametresRepository;

@Service
public class DemandeCautionParametresService implements IDemandeCautionParametresService {

    private static final Logger log = LoggerFactory.getLogger(DemandeCautionParametresService.class);

    /** Ligne unique de paramètres, créée par la migration V104. */
    private static final Long SINGLETON_ID = 1L;

    private final DemandeCautionParametresRepository repository;

    public DemandeCautionParametresService(DemandeCautionParametresRepository repository) {
        this.repository = repository;
    }

    @Override
    @Transactional(readOnly = true)
    public DemandeCautionParametresResponseDto getParametres() {
        return versDto(singleton());
    }

    @Override
    @Transactional
    @AuditableAction(operation = AuditOperation.UPDATE, entity = DemandeCautionParametres.class)
    public DemandeCautionParametresResponseDto modifierDelai(DelaiOuvertureRequestDto dto) {
        DemandeCautionParametres parametres = singleton();
        int ancien = parametres.getDelaiJoursOuvres();
        parametres.setDelaiJoursOuvres(dto.delaiJoursOuvres());
        DemandeCautionParametres enregistres = repository.save(parametres);
        ReglesJoursOuvres.invalider();
        log.info("Délai avant ouverture des demandes de caution modifié : {} → {} jours ouvrés", ancien, dto.delaiJoursOuvres());
        return versDto(enregistres);
    }

    @Override
    @Transactional(readOnly = true)
    public int delaiJoursOuvres() {
        return singleton().getDelaiJoursOuvres();
    }

    private DemandeCautionParametres singleton() {
        return repository.findById(SINGLETON_ID).orElseThrow(() -> new IllegalStateException(
                "Paramètres des demandes de caution absents : la migration V104 n'a pas été appliquée."));
    }

    private static DemandeCautionParametresResponseDto versDto(DemandeCautionParametres parametres) {
        return new DemandeCautionParametresResponseDto(parametres.getDelaiJoursOuvres(), parametres.getDateModification());
    }
}
