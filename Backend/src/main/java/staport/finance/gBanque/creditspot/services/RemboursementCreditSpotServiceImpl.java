package staport.finance.gBanque.creditspot.services;

import java.util.List;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import staport.finance.gBanque.audit.AuditOperation;
import staport.finance.gBanque.audit.AuditableAction;
import staport.finance.gBanque.creditspot.dtos.request.RemboursementCreditSpotRequestDto;
import staport.finance.gBanque.creditspot.dtos.request.RemboursementCreditSpotSearchDto;
import staport.finance.gBanque.creditspot.dtos.response.RemboursementCreditSpotResponseDto;
import staport.finance.gBanque.creditspot.entities.CreditSpot;
import staport.finance.gBanque.creditspot.entities.RemboursementCreditSpot;
import staport.finance.gBanque.creditspot.enums.StatutRemboursementCreditSpot;
import staport.finance.gBanque.creditspot.mappers.RemboursementCreditSpotMapper;
import staport.finance.gBanque.creditspot.repositories.CreditSpotRepository;
import staport.finance.gBanque.creditspot.repositories.RemboursementCreditSpotRepository;
import staport.finance.gBanque.creditspot.spec.RemboursementCreditSpotSpecification;
import staport.finance.gBanque.exception.customExceptions.ResourceNotFoundException;
import staport.finance.gBanque.exception.customExceptions.ValidationException;
import staport.finance.gBanque.transactions.enums.TransactionSource;
import staport.finance.gBanque.transactions.service.GardeLienTransactionService;
import staport.finance.gBanque.validation.services.ReverseTransactionService;

/**
 * Crédit spot, étape 3 : les remboursements. Un remboursement est un décaissement rattaché au crédit seulement ; sa
 * validation en rapprochement (statut PAYE) passe par {@code RemboursementCreditSpotValidationService}.
 */
@Service
public class RemboursementCreditSpotServiceImpl implements IRemboursementCreditSpotService {

    private static final Logger log = LoggerFactory.getLogger(RemboursementCreditSpotServiceImpl.class);

    private final RemboursementCreditSpotRepository repository;
    private final CreditSpotRepository creditRepository;
    private final RemboursementCreditSpotMapper mapper;
    private final ReglesRemboursementCreditSpot regles;
    private final GardeLienTransactionService gardeLienTransaction;
    private final ReverseTransactionService reverseTransactionService;
    private final RemboursementCreditSpotExportService exportService;

    public RemboursementCreditSpotServiceImpl(RemboursementCreditSpotRepository repository,
                                              CreditSpotRepository creditRepository,
                                              RemboursementCreditSpotMapper mapper, ReglesRemboursementCreditSpot regles,
                                              GardeLienTransactionService gardeLienTransaction,
                                              ReverseTransactionService reverseTransactionService,
                                              RemboursementCreditSpotExportService exportService) {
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
    @AuditableAction(operation = AuditOperation.CREATE, entity = RemboursementCreditSpot.class)
    public RemboursementCreditSpotResponseDto creer(RemboursementCreditSpotRequestDto dto) {
        log.info("Création d'un remboursement — crédit spot {}, montant {}", dto.creditSpotId(), dto.montant());
        RemboursementCreditSpot remboursement = new RemboursementCreditSpot();
        appliquer(remboursement, dto, null);
        return mapper.toResponseDto(repository.save(remboursement));
    }

    @Override
    @Transactional(readOnly = true)
    public RemboursementCreditSpotResponseDto getById(Long id) {
        return mapper.toResponseDto(trouver(id));
    }

    @Override
    @Transactional(readOnly = true)
    public Page<RemboursementCreditSpotResponseDto> rechercher(RemboursementCreditSpotSearchDto criteres, Pageable pageable) {
        Pageable tri = pageable.getSort().isSorted() ? pageable
                : PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), Sort.by(Sort.Direction.DESC, "id"));
        return repository.findAll(RemboursementCreditSpotSpecification.searchByCriteria(criteres), tri)
                .map(mapper::toResponseDto);
    }

    @Override
    @Transactional
    @AuditableAction(operation = AuditOperation.UPDATE, entity = RemboursementCreditSpot.class)
    public RemboursementCreditSpotResponseDto modifier(Long id, RemboursementCreditSpotRequestDto dto) {
        log.info("Modification du remboursement {}", id);
        RemboursementCreditSpot remboursement = trouver(id);
        if (remboursement.getStatut() != StatutRemboursementCreditSpot.PREVU) {
            throw new ValidationException("Le remboursement " + id + " est payé : modifiez sa transaction depuis le rapprochement.");
        }
        appliquer(remboursement, dto, id);
        return mapper.toResponseDto(repository.save(remboursement));
    }

    @Override
    @Transactional
    @AuditableAction(operation = AuditOperation.DELETE, entity = RemboursementCreditSpot.class)
    public void supprimer(Long id) {
        log.info("Suppression du remboursement {}", id);
        RemboursementCreditSpot remboursement = trouver(id);
        if (remboursement.getStatut() != StatutRemboursementCreditSpot.PREVU) {
            throw new ValidationException("Le remboursement " + id + " est payé et ne peut plus être supprimé.");
        }
        gardeLienTransaction.exigerSansTransaction(Set.of(TransactionSource.CREDIT_SPOT_REMBOURSEMENT), id);
        repository.delete(remboursement);
    }

    @Override
    @Transactional
    @AuditableAction(operation = AuditOperation.UPDATE, entity = RemboursementCreditSpot.class)
    public RemboursementCreditSpotResponseDto remettrePrevu(Long id) {
        log.info("Retour à « prévu » du remboursement {}", id);
        RemboursementCreditSpot remboursement = trouver(id);
        if (remboursement.getStatut() != StatutRemboursementCreditSpot.PAYE) {
            throw new ValidationException("Le remboursement " + id + " est déjà prévu.");
        }
        regles.exigerCreditActif(remboursement.getCreditSpot());
        // Une transaction liée est annulée comme depuis le rapprochement ; sans transaction, la bascule est une correction manuelle.
        if (reverseTransactionService.annulerSiRapproche(Set.of(TransactionSource.CREDIT_SPOT_REMBOURSEMENT), id).effectuee()) {
            return mapper.toResponseDto(trouver(id));
        }
        remboursement.setStatut(StatutRemboursementCreditSpot.PREVU);
        remboursement.setDateOperation(null);
        remboursement.setDateValeur(null);
        return mapper.toResponseDto(repository.save(remboursement));
    }

    @Override
    @Transactional(readOnly = true)
    public byte[] exporterPdf(RemboursementCreditSpotSearchDto criteres) {
        return exportService.pdf(chargerPourExport(criteres));
    }

    @Override
    @Transactional(readOnly = true)
    public byte[] exporterExcel(RemboursementCreditSpotSearchDto criteres) {
        return exportService.excel(chargerPourExport(criteres));
    }

    private List<RemboursementCreditSpotResponseDto> chargerPourExport(RemboursementCreditSpotSearchDto criteres) {
        return repository.findAll(RemboursementCreditSpotSpecification.searchByCriteria(criteres), Sort.by(Sort.Direction.DESC, "id"))
                .stream().map(mapper::toResponseDto).toList();
    }

    private RemboursementCreditSpot trouver(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Remboursement de crédit spot introuvable avec l'ID: " + id));
    }

    /** Applique la saisie : les contrôles portent sur le crédit choisi, y compris quand il change à la modification. */
    private void appliquer(RemboursementCreditSpot remboursement, RemboursementCreditSpotRequestDto dto, Long exclureId) {
        CreditSpot credit = creditRepository.findById(dto.creditSpotId())
                .orElseThrow(() -> new ResourceNotFoundException("Crédit spot introuvable avec l'ID: " + dto.creditSpotId()));
        regles.exigerCreditActif(credit);
        regles.verifierSaisie(credit, dto.montant(), exclureId);
        remboursement.setCreditSpot(credit);
        remboursement.setLibelle(dto.libelle().trim());
        remboursement.setObservation(dto.observation().trim());
        remboursement.setMontant(dto.montant());
        remboursement.setDateEmission(dto.dateEmission());
    }
}
