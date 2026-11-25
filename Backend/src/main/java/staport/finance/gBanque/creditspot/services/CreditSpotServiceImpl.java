package staport.finance.gBanque.creditspot.services;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import staport.finance.gBanque.Bank.entities.Banque;
import staport.finance.gBanque.Bank.services.IBanqueService;
import staport.finance.gBanque.audit.AuditOperation;
import staport.finance.gBanque.audit.AuditableAction;
import staport.finance.gBanque.creditspot.dtos.request.CreditSpotRequestDto;
import staport.finance.gBanque.creditspot.dtos.request.CreditSpotSearchDto;
import staport.finance.gBanque.creditspot.dtos.response.CreditSpotResponseDto;
import staport.finance.gBanque.creditspot.entities.CreditSpot;
import staport.finance.gBanque.creditspot.enums.StatutCreditSpot;
import staport.finance.gBanque.creditspot.enums.StatutDeblocageCreditSpot;
import staport.finance.gBanque.creditspot.mappers.CreditSpotMapper;
import staport.finance.gBanque.creditspot.repositories.CreditSpotRepository;
import staport.finance.gBanque.creditspot.repositories.DeblocageCreditSpotRepository;
import staport.finance.gBanque.creditspot.spec.CreditSpotSpecification;
import staport.finance.gBanque.exception.customExceptions.ResourceNotFoundException;
import staport.finance.gBanque.exception.customExceptions.ValidationException;

import java.util.List;

/**
 * Crédit spot : la ligne de crédit. La banque est résolue par {@link IBanqueService} (encapsulation des domaines).
 * Un crédit qui a reçu un déblocage ne se supprime pas, et ne s'archive pas tant qu'un déblocage reste prévu (GBAN-67).
 */
@Service
public class CreditSpotServiceImpl implements ICreditSpotService {

    private static final Logger log = LoggerFactory.getLogger(CreditSpotServiceImpl.class);

    private final CreditSpotRepository repository;
    private final IBanqueService banqueService;
    private final CreditSpotMapper mapper;
    private final CreditSpotExportService exportService;
    private final DeblocageCreditSpotRepository deblocageRepository;

    public CreditSpotServiceImpl(CreditSpotRepository repository, IBanqueService banqueService,
                                 CreditSpotMapper mapper, CreditSpotExportService exportService,
                                 DeblocageCreditSpotRepository deblocageRepository) {
        this.repository = repository;
        this.banqueService = banqueService;
        this.mapper = mapper;
        this.exportService = exportService;
        this.deblocageRepository = deblocageRepository;
    }

    @Override
    @Transactional
    @AuditableAction(operation = AuditOperation.CREATE, entity = CreditSpot.class)
    public CreditSpotResponseDto creer(CreditSpotRequestDto dto) {
        log.info("Création d'un crédit spot — banque {}, plafond {}", dto.banqueId(), dto.plafond());
        CreditSpot credit = new CreditSpot();
        appliquer(credit, dto);
        return mapper.toResponseDto(repository.save(credit));
    }

    @Override
    @Transactional(readOnly = true)
    public CreditSpotResponseDto getById(Long id) {
        return mapper.toResponseDto(trouver(id));
    }

    @Override
    @Transactional(readOnly = true)
    public Page<CreditSpotResponseDto> rechercher(CreditSpotSearchDto criteres, Pageable pageable) {
        return repository.findAll(CreditSpotSpecification.searchByCriteria(criteres), pageable)
                .map(mapper::toResponseDto);
    }

    @Override
    @Transactional
    @AuditableAction(operation = AuditOperation.UPDATE, entity = CreditSpot.class)
    public CreditSpotResponseDto modifier(Long id, CreditSpotRequestDto dto) {
        log.info("Modification du crédit spot {}", id);
        CreditSpot credit = trouver(id);
        exigerActif(credit, "modifié");
        appliquer(credit, dto);
        return mapper.toResponseDto(repository.save(credit));
    }

    @Override
    @Transactional
    @AuditableAction(operation = AuditOperation.UPDATE, entity = CreditSpot.class)
    public CreditSpotResponseDto archiver(Long id) {
        log.info("Archivage du crédit spot {}", id);
        CreditSpot credit = trouver(id);
        exigerActif(credit, "archivé");
        if (deblocageRepository.existsByCreditSpotIdAndStatut(id, StatutDeblocageCreditSpot.PREVU)) {
            throw new ValidationException("Le crédit spot " + id + " ne peut pas être archivé : au moins un déblocage est encore prévu.");
        }
        credit.setStatut(StatutCreditSpot.ARCHIVE);
        return mapper.toResponseDto(repository.save(credit));
    }

    @Override
    @Transactional
    @AuditableAction(operation = AuditOperation.DELETE, entity = CreditSpot.class)
    public void supprimer(Long id) {
        log.info("Suppression du crédit spot {}", id);
        CreditSpot credit = trouver(id);
        if (deblocageRepository.existsByCreditSpotId(id)) {
            throw new ValidationException("Le crédit spot " + id + " ne peut pas être supprimé : des déblocages lui sont rattachés.");
        }
        repository.delete(credit);
    }

    @Override
    @Transactional(readOnly = true)
    public byte[] exporterPdf(CreditSpotSearchDto criteres) {
        return exportService.pdf(chargerPourExport(criteres));
    }

    @Override
    @Transactional(readOnly = true)
    public byte[] exporterExcel(CreditSpotSearchDto criteres) {
        return exportService.excel(chargerPourExport(criteres));
    }

    private List<CreditSpotResponseDto> chargerPourExport(CreditSpotSearchDto criteres) {
        return repository.findAll(CreditSpotSpecification.searchByCriteria(criteres), Sort.by(Sort.Direction.DESC, "id"))
                .stream().map(mapper::toResponseDto).toList();
    }

    private CreditSpot trouver(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Crédit spot introuvable avec l'ID: " + id));
    }

    private static void exigerActif(CreditSpot credit, String action) {
        if (credit.getStatut() == StatutCreditSpot.ARCHIVE) {
            throw new ValidationException("Le crédit spot " + credit.getId() + " est archivé et ne peut plus être " + action + ".");
        }
    }

    private void appliquer(CreditSpot credit, CreditSpotRequestDto dto) {
        if (dto.dateFin().isBefore(dto.dateDebut())) {
            throw new ValidationException("La date de fin ne peut pas précéder la date de début.");
        }
        Banque banque = banqueService.findOrThrow(dto.banqueId());
        credit.setBanque(banque);
        credit.setPlafond(dto.plafond());
        credit.setTauxAnnuel(dto.tauxAnnuel());
        credit.setDateDebut(dto.dateDebut());
        credit.setDateFin(dto.dateFin());
    }
}
