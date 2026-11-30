package staport.finance.gBanque.creditspot.services;

import java.util.List;
import java.util.Map;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import staport.finance.gBanque.Agios.service.AgiosCreditSpotService;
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
import staport.finance.gBanque.creditspot.services.EncoursCreditSpotCalculateur.Mouvement;
import staport.finance.gBanque.creditspot.spec.RemboursementCreditSpotSpecification;
import staport.finance.gBanque.exception.customExceptions.ResourceNotFoundException;
import staport.finance.gBanque.exception.customExceptions.ValidationException;
import staport.finance.gBanque.transactions.enums.TransactionSource;
import staport.finance.gBanque.transactions.service.GardeLienTransactionService;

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
    private final RemboursementCreditSpotExportService exportService;
    private final AgiosCreditSpotService agiosService;
    private final ReglesDeblocageCreditSpot reglesDeblocage;
    private final AgiosCreditSpotSynchronisation agios;

    public RemboursementCreditSpotServiceImpl(RemboursementCreditSpotRepository repository,
                                              CreditSpotRepository creditRepository,
                                              RemboursementCreditSpotMapper mapper, ReglesRemboursementCreditSpot regles,
                                              GardeLienTransactionService gardeLienTransaction,
                                              RemboursementCreditSpotExportService exportService,
                                              AgiosCreditSpotService agiosService,
                                              ReglesDeblocageCreditSpot reglesDeblocage,
                                              AgiosCreditSpotSynchronisation agios) {
        this.repository = repository;
        this.creditRepository = creditRepository;
        this.mapper = mapper;
        this.regles = regles;
        this.gardeLienTransaction = gardeLienTransaction;
        this.exportService = exportService;
        this.agiosService = agiosService;
        this.reglesDeblocage = reglesDeblocage;
        this.agios = agios;
    }

    @Override
    @Transactional
    @AuditableAction(operation = AuditOperation.CREATE, entity = RemboursementCreditSpot.class)
    public RemboursementCreditSpotResponseDto creer(RemboursementCreditSpotRequestDto dto) {
        log.info("Création d'un remboursement — crédit spot {}", dto.creditSpotId());
        RemboursementCreditSpot remboursement = new RemboursementCreditSpot();
        appliquer(remboursement, dto, null);
        RemboursementCreditSpot enregistre = repository.save(remboursement);
        // Agios prévisionnel du nouveau remboursement, et des autres remboursements prévus du crédit (GBAN-87).
        agios.recalculer(enregistre.getCreditSpot());
        return mapper.toResponseDto(enregistre);
    }

    @Override
    @Transactional(readOnly = true)
    public RemboursementCreditSpotResponseDto getById(Long id) {
        return versDtos(List.of(trouver(id))).get(0);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<RemboursementCreditSpotResponseDto> rechercher(RemboursementCreditSpotSearchDto criteres, Pageable pageable) {
        Pageable tri = pageable.getSort().isSorted() ? pageable
                : PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), Sort.by(Sort.Direction.DESC, "id"));
        Page<RemboursementCreditSpot> page = repository.findAll(RemboursementCreditSpotSpecification.searchByCriteria(criteres), tri);
        Map<Long, AgiosCreditSpotService.AgiosRemboursement> agios =
                agiosService.parRemboursement(page.getContent().stream().map(RemboursementCreditSpot::getId).toList());
        return page.map(r -> mapper.toResponseDto(r, agios.get(r.getId())));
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
        // Le crédit quitté voit son encours prévisionnel remonter : il reste sous le plafond à toute date (GBAN-84). Le
        // crédit visé (le même ou un autre) est contrôlé dans appliquer, sur le remboursement tel qu'il sera.
        CreditSpot ancienCredit = remboursement.getCreditSpot();
        if (!ancienCredit.getId().equals(dto.creditSpotId())) {
            reglesDeblocage.verifierEncoursRemboursement(ancienCredit, id, null);
        }
        appliquer(remboursement, dto, id);
        RemboursementCreditSpot enregistre = repository.save(remboursement);
        agios.recalculer(enregistre.getCreditSpot());
        if (!ancienCredit.getId().equals(enregistre.getCreditSpot().getId())) {
            agios.recalculer(ancienCredit);
        }
        return mapper.toResponseDto(enregistre);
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
        reglesDeblocage.verifierEncoursRemboursement(remboursement.getCreditSpot(), id, null);
        // Son agios prévisionnel disparaît avec lui ; ceux des autres remboursements du crédit sont recalculés (GBAN-87).
        agios.supprimerAgios(id);
        repository.delete(remboursement);
        agios.recalculer(remboursement.getCreditSpot());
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
        return versDtos(repository.findAll(RemboursementCreditSpotSpecification.searchByCriteria(criteres),
                Sort.by(Sort.Direction.DESC, "id")));
    }

    /** Remboursements avec l'agios de chacun (lu, jamais recopié). */
    private List<RemboursementCreditSpotResponseDto> versDtos(List<RemboursementCreditSpot> remboursements) {
        Map<Long, AgiosCreditSpotService.AgiosRemboursement> agios =
                agiosService.parRemboursement(remboursements.stream().map(RemboursementCreditSpot::getId).toList());
        return remboursements.stream().map(r -> mapper.toResponseDto(r, agios.get(r.getId()))).toList();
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
        regles.verifierDateEmission(credit, dto.dateEmission());
        regles.verifierSaisie(credit, dto.montant(), exclureId);
        // Sur le crédit visé, le remboursement tel qu'il sera : plafond daté (GBAN-84) et chronologie datée (GBAN-87).
        reglesDeblocage.verifierEncoursRemboursement(credit, exclureId,
                Mouvement.remboursement(dto.montant(), false, dto.dateEmission(), null));
        remboursement.setCreditSpot(credit);
        remboursement.setLibelle(dto.libelle().trim());
        remboursement.setObservation(dto.observation().trim());
        remboursement.setMontant(dto.montant());
        remboursement.setDateEmission(dto.dateEmission());
    }
}
