package staport.finance.gBanque.demandesCaution.config.services;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import staport.finance.gBanque.audit.AuditOperation;
import staport.finance.gBanque.audit.AuditableAction;
import staport.finance.gBanque.demandesCaution.config.dtos.CourrierCautionConfigRequestDto;
import staport.finance.gBanque.demandesCaution.config.dtos.CourrierCautionConfigResponseDto;
import staport.finance.gBanque.demandesCaution.config.entities.CourrierCautionConfig;
import staport.finance.gBanque.demandesCaution.config.repositories.CourrierCautionConfigRepository;

@Service
public class CourrierCautionConfigService implements ICourrierCautionConfigService {

    private static final Logger log = LoggerFactory.getLogger(CourrierCautionConfigService.class);

    /** Ligne unique de configuration, créée par la migration V96. */
    private static final Long SINGLETON_ID = 1L;

    private final CourrierCautionConfigRepository repository;

    public CourrierCautionConfigService(CourrierCautionConfigRepository repository) {
        this.repository = repository;
    }

    @Override
    @Transactional(readOnly = true)
    public CourrierCautionConfigResponseDto getConfig() {
        return versDto(singleton());
    }

    @Override
    @Transactional
    @AuditableAction(operation = AuditOperation.UPDATE, entity = CourrierCautionConfig.class)
    public CourrierCautionConfigResponseDto update(CourrierCautionConfigRequestDto dto) {
        CourrierCautionConfig config = singleton();
        config.setCopies(dto.copies() == null || dto.copies().isBlank() ? null : dto.copies().trim());
        CourrierCautionConfig enregistree = repository.save(config);
        log.info("Configuration du courrier de demande de caution mise à jour");
        return versDto(enregistree);
    }

    @Override
    @Transactional(readOnly = true)
    public String getCopies() {
        String copies = singleton().getCopies();
        return copies == null ? "" : copies;
    }

    private CourrierCautionConfig singleton() {
        return repository.findById(SINGLETON_ID).orElseThrow(() -> new IllegalStateException(
                "Configuration du courrier de caution absente : la migration V96 n'a pas été appliquée."));
    }

    private static CourrierCautionConfigResponseDto versDto(CourrierCautionConfig config) {
        return new CourrierCautionConfigResponseDto(config.getCopies() == null ? "" : config.getCopies(), config.getDateModification());
    }
}
