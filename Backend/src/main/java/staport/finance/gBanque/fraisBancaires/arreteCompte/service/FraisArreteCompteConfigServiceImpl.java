package staport.finance.gBanque.fraisBancaires.arreteCompte.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import staport.finance.gBanque.Bank.entities.Banque;
import staport.finance.gBanque.Bank.services.IBanqueService;
import staport.finance.gBanque.audit.AuditOperation;
import staport.finance.gBanque.audit.AuditableAction;
import staport.finance.gBanque.exception.customExceptions.DuplicateEntryException;
import staport.finance.gBanque.exception.customExceptions.ResourceNotFoundException;
import staport.finance.gBanque.fraisBancaires.arreteCompte.dtos.FraisArreteCompteConfigRequestDto;
import staport.finance.gBanque.fraisBancaires.arreteCompte.dtos.FraisArreteCompteConfigResponseDto;
import staport.finance.gBanque.fraisBancaires.arreteCompte.entities.FraisArreteCompteConfig;
import staport.finance.gBanque.fraisBancaires.arreteCompte.mapper.FraisArreteCompteConfigMapper;
import staport.finance.gBanque.fraisBancaires.arreteCompte.repositories.FraisArreteCompteConfigRepository;

import java.util.List;

@Service
@Transactional(readOnly = true)
public class FraisArreteCompteConfigServiceImpl implements IFraisArreteCompteConfigService {

    private static final Logger log = LoggerFactory.getLogger(FraisArreteCompteConfigServiceImpl.class);
    private static final String DEJA_CONFIGUREE = "Un frais d'arrêté de compte est déjà configuré pour cette banque.";

    private final FraisArreteCompteConfigRepository repository;
    private final FraisArreteCompteConfigMapper mapper;
    private final IBanqueService banqueService;

    public FraisArreteCompteConfigServiceImpl(FraisArreteCompteConfigRepository repository,
                                              FraisArreteCompteConfigMapper mapper,
                                              IBanqueService banqueService) {
        this.repository = repository;
        this.mapper = mapper;
        this.banqueService = banqueService;
    }

    @Override
    public List<FraisArreteCompteConfigResponseDto> findAll() {
        return repository.findAllAvecBanque().stream().map(mapper::toResponseDto).toList();
    }

    @Override
    @Transactional
    @AuditableAction(operation = AuditOperation.CREATE, entity = FraisArreteCompteConfig.class)
    public FraisArreteCompteConfigResponseDto create(FraisArreteCompteConfigRequestDto dto) {
        if (repository.existsByBanque_Id(dto.banqueId())) {
            throw new DuplicateEntryException(DEJA_CONFIGUREE);
        }
        Banque banque = banqueService.findOrThrow(dto.banqueId());
        log.info("Création config frais d'arrêté de compte — banque='{}', montant={}", banque.getNom(), dto.montant());
        FraisArreteCompteConfig entity = mapper.toEntity(dto);
        entity.setBanque(banque);
        return mapper.toResponseDto(repository.save(entity));
    }

    @Override
    @Transactional
    @AuditableAction(operation = AuditOperation.UPDATE, entity = FraisArreteCompteConfig.class)
    public FraisArreteCompteConfigResponseDto update(Long id, FraisArreteCompteConfigRequestDto dto) {
        FraisArreteCompteConfig entity = trouver(id);
        if (repository.existsByBanque_IdAndIdNot(dto.banqueId(), id)) {
            throw new DuplicateEntryException(DEJA_CONFIGUREE);
        }
        Banque banque = banqueService.findOrThrow(dto.banqueId());
        log.info("Mise à jour config frais d'arrêté de compte id={}, banque='{}', montant={}", id, banque.getNom(), dto.montant());
        mapper.updateEntity(dto, entity);
        entity.setBanque(banque);
        return mapper.toResponseDto(repository.save(entity));
    }

    @Override
    @Transactional
    @AuditableAction(operation = AuditOperation.DELETE, entity = FraisArreteCompteConfig.class)
    public void delete(Long id) {
        FraisArreteCompteConfig entity = trouver(id);
        log.info("Suppression config frais d'arrêté de compte id={}, banque='{}'", id, entity.getBanque().getNom());
        repository.delete(entity);
    }

    private FraisArreteCompteConfig trouver(Long id) {
        return repository.findById(id).orElseThrow(() ->
                new ResourceNotFoundException("Configuration de frais d'arrêté de compte introuvable — id=" + id));
    }
}
