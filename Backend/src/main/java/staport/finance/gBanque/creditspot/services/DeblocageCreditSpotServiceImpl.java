package staport.finance.gBanque.creditspot.services;

import java.math.BigDecimal;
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
import staport.finance.gBanque.creditspot.entities.RemboursementCreditSpot;
import staport.finance.gBanque.creditspot.enums.StatutDeblocageCreditSpot;
import staport.finance.gBanque.creditspot.mappers.DeblocageCreditSpotMapper;
import staport.finance.gBanque.creditspot.repositories.CreditSpotRepository;
import staport.finance.gBanque.creditspot.repositories.DeblocageCreditSpotRepository;
import staport.finance.gBanque.creditspot.repositories.RemboursementCreditSpotRepository;
import staport.finance.gBanque.creditspot.spec.DeblocageCreditSpotSpecification;
import staport.finance.gBanque.exception.customExceptions.ResourceNotFoundException;
import staport.finance.gBanque.exception.customExceptions.ValidationException;
import staport.finance.gBanque.transactions.enums.TransactionSource;
import staport.finance.gBanque.transactions.service.GardeLienTransactionService;

/**
 * Crédit spot, étape 2b : les déblocages. Le crédit est résolu par son repository (même domaine). Un déblocage est un
 * encaissement ; sa validation en rapprochement (statut PAYE) passe par {@code DeblocageCreditSpotValidationService}.
 */
@Service
public class DeblocageCreditSpotServiceImpl implements IDeblocageCreditSpotService {

    private static final Logger log = LoggerFactory.getLogger(DeblocageCreditSpotServiceImpl.class);
    private static final String PREFIXE_REMBOURSEMENT = "Remboursement – ";
    private static final int LONGUEUR_MAX = 255;

    private final DeblocageCreditSpotRepository repository;
    private final CreditSpotRepository creditRepository;
    private final DeblocageCreditSpotMapper mapper;
    private final ReglesDeblocageCreditSpot regles;
    private final GardeLienTransactionService gardeLienTransaction;
    private final DeblocageCreditSpotExportService exportService;
    private final RemboursementCreditSpotRepository remboursementRepository;
    private final AgiosCreditSpotSynchronisation agios;

    public DeblocageCreditSpotServiceImpl(DeblocageCreditSpotRepository repository, CreditSpotRepository creditRepository,
                                          DeblocageCreditSpotMapper mapper, ReglesDeblocageCreditSpot regles,
                                          GardeLienTransactionService gardeLienTransaction,
                                          DeblocageCreditSpotExportService exportService,
                                          RemboursementCreditSpotRepository remboursementRepository,
                                          AgiosCreditSpotSynchronisation agios) {
        this.repository = repository;
        this.creditRepository = creditRepository;
        this.mapper = mapper;
        this.regles = regles;
        this.gardeLienTransaction = gardeLienTransaction;
        this.exportService = exportService;
        this.remboursementRepository = remboursementRepository;
        this.agios = agios;
    }

    @Override
    @Transactional
    @AuditableAction(operation = AuditOperation.CREATE, entity = DeblocageCreditSpot.class)
    public DeblocageCreditSpotResponseDto creer(DeblocageCreditSpotRequestDto dto) {
        log.info("Création d'un déblocage — crédit spot {}", dto.creditSpotId());
        DeblocageCreditSpot deblocage = new DeblocageCreditSpot();
        appliquer(deblocage, dto, null);
        DeblocageCreditSpot enregistre = repository.save(deblocage);
        remboursementRepository.save(remboursementAutomatique(enregistre));
        // Le remboursement automatique reçoit son agios prévisionnel, jusqu'à l'échéance du déblocage (GBAN-87).
        agios.recalculer(enregistre.getCreditSpot());
        return mapper.toResponseDto(enregistre);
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
        // Le crédit quitté (ou le même crédit, montant baissé) doit garder des déblocages couvrant ses remboursements.
        Long ancienCreditId = deblocage.getCreditSpot().getId();
        BigDecimal montantRestant = ancienCreditId.equals(dto.creditSpotId()) ? dto.montant() : null;
        regles.verifierCouvertureRemboursements(ancienCreditId, id, montantRestant, false);
        if (montantRestant == null) {
            regles.verifierRetraitDeblocage(deblocage.getCreditSpot(), id);
        }
        CreditSpot ancienCredit = deblocage.getCreditSpot();
        appliquer(deblocage, dto, id);
        DeblocageCreditSpot enregistre = repository.save(deblocage);
        recalculerAgios(ancienCredit, enregistre.getCreditSpot());
        return mapper.toResponseDto(enregistre);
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
        regles.verifierCouvertureRemboursements(deblocage.getCreditSpot().getId(), id, null, false);
        regles.verifierRetraitDeblocage(deblocage.getCreditSpot(), id);
        repository.delete(deblocage);
        agios.recalculer(deblocage.getCreditSpot());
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

    /** Agios prévisionnels du crédit modifié, et du crédit quitté s'il change (GBAN-87). */
    private void recalculerAgios(CreditSpot ancienCredit, CreditSpot nouveauCredit) {
        agios.recalculer(nouveauCredit);
        if (!ancienCredit.getId().equals(nouveauCredit.getId())) {
            agios.recalculer(ancienCredit);
        }
    }

    private DeblocageCreditSpot trouver(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Déblocage de crédit spot introuvable avec l'ID: " + id));
    }

    /**
     * Remboursement créé avec le déblocage (GBAN-68) : même crédit, même montant, émis à l'échéance du déblocage. Aucun lien
     * n'est gardé entre les deux : c'est ensuite un remboursement ordinaire, que la modification du déblocage ne suit pas.
     */
    private static RemboursementCreditSpot remboursementAutomatique(DeblocageCreditSpot deblocage) {
        RemboursementCreditSpot remboursement = new RemboursementCreditSpot();
        remboursement.setCreditSpot(deblocage.getCreditSpot());
        String libelle = PREFIXE_REMBOURSEMENT + deblocage.getLibelle();
        remboursement.setLibelle(libelle.length() > LONGUEUR_MAX ? libelle.substring(0, LONGUEUR_MAX) : libelle);
        remboursement.setObservation(deblocage.getObservation());
        remboursement.setMontant(deblocage.getMontant());
        remboursement.setDateEmission(deblocage.getDateEcheance());
        return remboursement;
    }

    /**
     * Applique la saisie : les contrôles portent sur le crédit choisi, y compris quand il change à la modification. Le
     * plafond daté se contrôle avant toute écriture sur l'entité, sur le déblocage tel qu'il sera ({@code id} nul : création,
     * avec son remboursement automatique).
     */
    private void appliquer(DeblocageCreditSpot deblocage, DeblocageCreditSpotRequestDto dto, Long id) {
        CreditSpot credit = creditRepository.findById(dto.creditSpotId())
                .orElseThrow(() -> new ResourceNotFoundException("Crédit spot introuvable avec l'ID: " + dto.creditSpotId()));
        regles.exigerCreditActif(credit);
        regles.verifierDates(credit, dto.dateEmission(), dto.dateEcheance());
        if (id == null) {
            regles.verifierEncoursNouveauDeblocage(credit, dto.montant(), dto.dateEmission(), dto.dateEcheance());
        } else {
            regles.verifierEncoursDeblocage(credit, id, dto.montant(), false, dto.dateEmission(), null);
        }
        deblocage.setCreditSpot(credit);
        deblocage.setLibelle(dto.libelle().trim());
        deblocage.setObservation(dto.observation().trim());
        deblocage.setMontant(dto.montant());
        deblocage.setDateEmission(dto.dateEmission());
        deblocage.setDateEcheance(dto.dateEcheance());
    }
}
