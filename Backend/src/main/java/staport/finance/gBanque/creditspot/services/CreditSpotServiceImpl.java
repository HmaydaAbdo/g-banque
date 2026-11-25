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
import staport.finance.gBanque.creditspot.entities.DeblocageCreditSpot;
import staport.finance.gBanque.creditspot.enums.StatutDeblocageCreditSpot;
import staport.finance.gBanque.creditspot.enums.StatutRemboursementCreditSpot;
import staport.finance.gBanque.creditspot.mappers.CreditSpotMapper;
import staport.finance.gBanque.creditspot.repositories.CreditSpotRepository;
import staport.finance.gBanque.creditspot.repositories.DeblocageCreditSpotRepository;
import staport.finance.gBanque.creditspot.repositories.RemboursementCreditSpotRepository;
import staport.finance.gBanque.creditspot.spec.CreditSpotSpecification;
import staport.finance.gBanque.exception.customExceptions.ResourceNotFoundException;
import staport.finance.gBanque.exception.customExceptions.ValidationException;
import staport.finance.gBanque.reports.utils.MontantFormatter;

import java.math.BigDecimal;
import java.time.format.DateTimeFormatter;
import java.util.List;
import org.springframework.data.domain.PageRequest;

/**
 * Crédit spot : la ligne de crédit. La banque est résolue par {@link IBanqueService} (encapsulation des domaines).
 * Un crédit qui a reçu un déblocage ou un remboursement ne se supprime pas, et ne s'archive pas tant qu'un déblocage ou
 * un remboursement reste prévu (GBAN-67, GBAN-68). Sa modification ne peut pas trahir ses mouvements (GBAN-69) : banque
 * figée dès le premier mouvement, plafond au moins égal à l'engagé, période contenant l'émission de chaque déblocage.
 */
@Service
public class CreditSpotServiceImpl implements ICreditSpotService {

    private static final Logger log = LoggerFactory.getLogger(CreditSpotServiceImpl.class);
    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final CreditSpotRepository repository;
    private final IBanqueService banqueService;
    private final CreditSpotMapper mapper;
    private final CreditSpotExportService exportService;
    private final DeblocageCreditSpotRepository deblocageRepository;
    private final RemboursementCreditSpotRepository remboursementRepository;
    private final ReglesDeblocageCreditSpot reglesDeblocage;
    private final AgiosCreditSpotSynchronisation agios;

    public CreditSpotServiceImpl(CreditSpotRepository repository, IBanqueService banqueService,
                                 CreditSpotMapper mapper, CreditSpotExportService exportService,
                                 DeblocageCreditSpotRepository deblocageRepository,
                                 RemboursementCreditSpotRepository remboursementRepository,
                                 ReglesDeblocageCreditSpot reglesDeblocage,
                                 AgiosCreditSpotSynchronisation agios) {
        this.repository = repository;
        this.banqueService = banqueService;
        this.mapper = mapper;
        this.exportService = exportService;
        this.deblocageRepository = deblocageRepository;
        this.remboursementRepository = remboursementRepository;
        this.reglesDeblocage = reglesDeblocage;
        this.agios = agios;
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
        verifierMouvements(credit, dto);
        boolean tauxModifie = credit.getTauxAnnuel().compareTo(dto.tauxAnnuel()) != 0;
        appliquer(credit, dto);
        CreditSpot enregistre = repository.save(credit);
        if (tauxModifie) {
            // Les agios non rapprochés suivent le nouveau taux ; les rapprochés restent figés (GBAN-70).
            agios.recalculer(enregistre);
        }
        return mapper.toResponseDto(enregistre);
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
        if (remboursementRepository.existsByCreditSpotIdAndStatut(id, StatutRemboursementCreditSpot.PREVU)) {
            throw new ValidationException("Le crédit spot " + id + " ne peut pas être archivé : au moins un remboursement est encore prévu.");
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
        if (remboursementRepository.existsByCreditSpotId(id)) {
            throw new ValidationException("Le crédit spot " + id + " ne peut pas être supprimé : des remboursements lui sont rattachés.");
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

    /**
     * Garde de la modification d'un crédit qui a des mouvements : la banque ne change plus, le plafond couvre l'engagé
     * (déblocages prévus et payés moins remboursements payés) et la période contient l'émission de chaque déblocage. Le taux
     * reste libre.
     */
    private void verifierMouvements(CreditSpot credit, CreditSpotRequestDto dto) {
        Long id = credit.getId();
        boolean mouvemente = deblocageRepository.existsByCreditSpotId(id) || remboursementRepository.existsByCreditSpotId(id);
        if (!mouvemente) {
            return;
        }
        if (!credit.getBanque().getId().equals(dto.banqueId())) {
            throw new ValidationException("La banque du crédit spot " + id
                    + " ne peut plus changer : des déblocages ou des remboursements lui sont rattachés.");
        }
        BigDecimal engage = reglesDeblocage.engage(id, null);
        if (dto.plafond().compareTo(engage) < 0) {
            throw new ValidationException("Le plafond ne peut pas descendre sous l'engagé du crédit spot ("
                    + MontantFormatter.format(engage) + " DH : déblocages moins remboursements payés).");
        }
        List<DeblocageCreditSpot> horsPeriode = deblocageRepository.horsPeriode(id, dto.dateDebut(), dto.dateFin(),
                PageRequest.of(0, 1));
        if (!horsPeriode.isEmpty()) {
            DeblocageCreditSpot premier = horsPeriode.get(0);
            throw new ValidationException("La période doit contenir la date d'émission de chaque déblocage : le déblocage « "
                    + premier.getLibelle() + " » est émis le " + premier.getDateEmission().format(DATE_FMT) + ".");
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
