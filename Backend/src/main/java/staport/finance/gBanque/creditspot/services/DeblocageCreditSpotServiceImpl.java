package staport.finance.gBanque.creditspot.services;

import java.util.List;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import staport.finance.gBanque.audit.AuditOperation;
import staport.finance.gBanque.audit.AuditableAction;
import staport.finance.gBanque.creditspot.dtos.request.DeblocageCreditSpotRequestDto;
import staport.finance.gBanque.creditspot.dtos.request.DeblocageCreditSpotSearchDto;
import staport.finance.gBanque.creditspot.dtos.response.DeblocageCreditSpotResponseDto;
import staport.finance.gBanque.creditspot.entities.CreditSpot;
import staport.finance.gBanque.creditspot.entities.DeblocageCreditSpot;
import staport.finance.gBanque.creditspot.enums.StatutDeblocageCreditSpot;
import staport.finance.gBanque.creditspot.mappers.DeblocageCreditSpotMapper;
import staport.finance.gBanque.creditspot.repositories.CreditSpotRepository;
import staport.finance.gBanque.creditspot.repositories.DeblocageCreditSpotRepository;
import staport.finance.gBanque.creditspot.spec.DeblocageCreditSpotSpecification;
import staport.finance.gBanque.exception.customExceptions.ResourceNotFoundException;
import staport.finance.gBanque.exception.customExceptions.ValidationException;
import staport.finance.gBanque.transactions.enums.TransactionSource;
import staport.finance.gBanque.transactions.service.GardeLienTransactionService;
import staport.finance.gBanque.validation.services.ReverseTransactionService;

/**
 * Crédit spot, étape 2b : les déblocages. Le crédit est résolu par son repository (même domaine). Un déblocage est un
 * encaissement ; sa validation en rapprochement (statut PAYE) passe par {@code DeblocageCreditSpotValidationService}.
 */
@Service
public class DeblocageCreditSpotServiceImpl implements IDeblocageCreditSpotService {

    private static final Logger log = LoggerFactory.getLogger(DeblocageCreditSpotServiceImpl.class);

    private final DeblocageCreditSpotRepository repository;
    private final CreditSpotRepository creditRepository;
    private final DeblocageCreditSpotMapper mapper;
    private final ReglesDeblocageCreditSpot regles;
    private final GardeLienTransactionService gardeLienTransaction;
    private final ReverseTransactionService reverseTransactionService;
    private final DeblocageCreditSpotExportService exportService;

    public DeblocageCreditSpotServiceImpl(DeblocageCreditSpotRepository repository, CreditSpotRepository creditRepository,
                                          DeblocageCreditSpotMapper mapper, ReglesDeblocageCreditSpot regles,
                                          GardeLienTransactionService gardeLienTransaction,
                                          ReverseTransactionService reverseTransactionService,
                                          DeblocageCreditSpotExportService exportService) {
        this.repository = repository;
        this.creditRepository = creditRepository;
        this.mapper = mapper;
        this.regles = regles;
        this.gardeLienTransaction = gardeLienTransaction;
        this.reverseTransactionService = reverseTransactionService;
        this.exportService = exportService;
    }

    @Override
    @Transactional
    @AuditableAction(operation = AuditOperation.CREATE, entity = DeblocageCreditSpot.class)
    public DeblocageCreditSpotResponseDto creer(DeblocageCreditSpotRequestDto dto) {
        log.info("Création d'un déblocage — crédit spot {}, montant {}", dto.creditSpotId(), dto.montant());
        DeblocageCreditSpot deblocage = new DeblocageCreditSpot();
        appliquer(deblocage, dto, null);
        return mapper.toResponseDto(repository.save(deblocage));
    }

    @Override
    @Transactional(readOnly = true)
    public DeblocageCreditSpotResponseDto getById(Long id) {
        return mapper.toResponseDto(trouver(id));
    }

    @Override
    @Transactional(readOnly = true)
    public Page<DeblocageCreditSpotResponseDto> rechercher(DeblocageCreditSpotSearchDto criteres, Pageable pageable) {
        Pageable tri = pageable.getSort().isSorted() ? pageable
                : org.springframework.data.domain.PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(),
                        Sort.by(Sort.Direction.DESC, "id"));
        return repository.findAll(DeblocageCreditSpotSpecification.searchByCriteria(criteres), tri)
                .map(mapper::toResponseDto);
    }

    @Override
    @Transactional
    @AuditableAction(operation = AuditOperation.UPDATE, entity = DeblocageCreditSpot.class)
    public DeblocageCreditSpotResponseDto modifier(Long id, DeblocageCreditSpotRequestDto dto) {
        log.info("Modification du déblocage {}", id);
        DeblocageCreditSpot deblocage = trouver(id);
        if (deblocage.getStatut() != StatutDeblocageCreditSpot.PREVU) {
            throw new ValidationException("Le déblocage " + id + " est payé : modifiez sa transaction depuis le rapprochement.");
        }
        appliquer(deblocage, dto, id);
        return mapper.toResponseDto(repository.save(deblocage));
    }

    @Override
    @Transactional
    @AuditableAction(operation = AuditOperation.DELETE, entity = DeblocageCreditSpot.class)
    public void supprimer(Long id) {
        log.info("Suppression du déblocage {}", id);
        DeblocageCreditSpot deblocage = trouver(id);
        if (deblocage.getStatut() != StatutDeblocageCreditSpot.PREVU) {
            throw new ValidationException("Le déblocage " + id + " est payé et ne peut plus être supprimé.");
        }
        gardeLienTransaction.exigerSansTransaction(Set.of(TransactionSource.CREDIT_SPOT_DEBLOCAGE), id);
        repository.delete(deblocage);
    }

    @Override
    @Transactional
    @AuditableAction(operation = AuditOperation.UPDATE, entity = DeblocageCreditSpot.class)
    public DeblocageCreditSpotResponseDto remettrePrevu(Long id) {
        log.info("Retour à « prévu » du déblocage {}", id);
        DeblocageCreditSpot deblocage = trouver(id);
        if (deblocage.getStatut() != StatutDeblocageCreditSpot.PAYE) {
            throw new ValidationException("Le déblocage " + id + " est déjà prévu.");
        }
        regles.exigerCreditActif(deblocage.getCreditSpot());
        // Une transaction liée est annulée comme depuis le rapprochement ; sans transaction, la bascule est une correction manuelle.
        if (reverseTransactionService.annulerSiRapproche(Set.of(TransactionSource.CREDIT_SPOT_DEBLOCAGE), id).effectuee()) {
            return mapper.toResponseDto(trouver(id));
        }
        deblocage.setStatut(StatutDeblocageCreditSpot.PREVU);
        deblocage.setDateOperation(null);
        deblocage.setDateValeur(null);
        return mapper.toResponseDto(repository.save(deblocage));
    }

    @Override
    @Transactional(readOnly = true)
    public byte[] exporterPdf(DeblocageCreditSpotSearchDto criteres) {
        return exportService.pdf(chargerPourExport(criteres));
    }

    @Override
    @Transactional(readOnly = true)
    public byte[] exporterExcel(DeblocageCreditSpotSearchDto criteres) {
        return exportService.excel(chargerPourExport(criteres));
    }

    private List<DeblocageCreditSpotResponseDto> chargerPourExport(DeblocageCreditSpotSearchDto criteres) {
        return repository.findAll(DeblocageCreditSpotSpecification.searchByCriteria(criteres), Sort.by(Sort.Direction.DESC, "id"))
                .stream().map(mapper::toResponseDto).toList();
    }

    private DeblocageCreditSpot trouver(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Déblocage de crédit spot introuvable avec l'ID: " + id));
    }

    /** Applique la saisie : les contrôles portent sur le crédit choisi, y compris quand il change à la modification. */
    private void appliquer(DeblocageCreditSpot deblocage, DeblocageCreditSpotRequestDto dto, Long exclureId) {
        CreditSpot credit = creditRepository.findById(dto.creditSpotId())
                .orElseThrow(() -> new ResourceNotFoundException("Crédit spot introuvable avec l'ID: " + dto.creditSpotId()));
        regles.exigerCreditActif(credit);
        regles.verifierDates(credit, dto.dateEmission(), dto.dateEcheance());
        regles.verifierPlafond(credit, dto.montant(), exclureId);
        deblocage.setCreditSpot(credit);
        deblocage.setLibelle(dto.libelle().trim());
        deblocage.setObservation(dto.observation().trim());
        deblocage.setMontant(dto.montant());
        deblocage.setDateEmission(dto.dateEmission());
        deblocage.setDateEcheance(dto.dateEcheance());
    }
}
