package staport.finance.gBanque.creditspot.validation.services;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Objects;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import staport.finance.gBanque.audit.AuditOperation;
import staport.finance.gBanque.audit.AuditableAction;
import staport.finance.gBanque.creditspot.entities.DeblocageCreditSpot;
import staport.finance.gBanque.creditspot.enums.StatutDeblocageCreditSpot;
import staport.finance.gBanque.creditspot.repositories.DeblocageCreditSpotRepository;
import staport.finance.gBanque.creditspot.services.AgiosCreditSpotSynchronisation;
import staport.finance.gBanque.creditspot.services.ReglesDeblocageCreditSpot;
import staport.finance.gBanque.creditspot.validation.dto.DeblocageCreditSpotTransactionRequest;
import staport.finance.gBanque.creditspot.validation.mapper.DeblocageCreditSpotTransactionMapper;
import staport.finance.gBanque.exception.customExceptions.ResourceNotFoundException;
import staport.finance.gBanque.exception.customExceptions.ValidationException;
import staport.finance.gBanque.rapprochement.entities.Rapprochement;
import staport.finance.gBanque.rapprochement.enums.StatutRapprochement;
import staport.finance.gBanque.rapprochement.repository.RapprochementRepository;
import staport.finance.gBanque.rapprochement.services.SoldeCascadeService;
import staport.finance.gBanque.transactions.entities.Transaction;
import staport.finance.gBanque.transactions.enums.TransactionSource;
import staport.finance.gBanque.transactions.repositories.TransactionRepository;
import staport.finance.gBanque.validation.utils.TvaResolver;

/**
 * Validation d'un déblocage de crédit spot : crée la transaction bancaire, l'attache au rapprochement et passe le
 * déblocage à PAYE. La banque validée est celle du crédit ; la date de valeur ne précède pas la date d'émission (GBAN-84).
 * Aucun contrôle de plafond à la validation : la date de valeur est un fait bancaire ; le plafond daté est contrôlé à la
 * saisie et à chaque modification du montant ou de la date d'émission.
 */
@Service
public class DeblocageCreditSpotValidationService implements IDeblocageCreditSpotValidationService {

    private static final Logger log = LoggerFactory.getLogger(DeblocageCreditSpotValidationService.class);

    private final DeblocageCreditSpotRepository repository;
    private final DeblocageCreditSpotTransactionMapper mapper;
    private final TransactionRepository transactionRepository;
    private final RapprochementRepository rapprochementRepository;
    private final SoldeCascadeService soldeCascadeService;
    private final ReglesDeblocageCreditSpot regles;
    private final AgiosCreditSpotSynchronisation agios;

    public DeblocageCreditSpotValidationService(DeblocageCreditSpotRepository repository,
                                                DeblocageCreditSpotTransactionMapper mapper,
                                                TransactionRepository transactionRepository,
                                                RapprochementRepository rapprochementRepository,
                                                SoldeCascadeService soldeCascadeService,
                                                ReglesDeblocageCreditSpot regles,
                                                AgiosCreditSpotSynchronisation agios) {
        this.repository = repository;
        this.mapper = mapper;
        this.transactionRepository = transactionRepository;
        this.rapprochementRepository = rapprochementRepository;
        this.soldeCascadeService = soldeCascadeService;
        this.regles = regles;
        this.agios = agios;
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    @AuditableAction(operation = AuditOperation.UPDATE, entity = DeblocageCreditSpot.class, idAccessor = "getReferent")
    public Transaction valider(DeblocageCreditSpotTransactionRequest requete) {
        log.info("Validation du déblocage de crédit spot {}", requete.deblocageId());
        DeblocageCreditSpot deblocage = trouver(requete.deblocageId());
        if (deblocage.getStatut() == StatutDeblocageCreditSpot.PAYE) {
            throw new ValidationException("Le déblocage " + deblocage.getId() + " est déjà payé.");
        }
        var banque = deblocage.getCreditSpot().getBanque();
        if (requete.banqueId() == null || !banque.getId().equals(requete.banqueId())) {
            throw new ValidationException("Le banqueId fourni (" + requete.banqueId()
                    + ") ne correspond pas à la banque du déblocage " + deblocage.getId() + ".");
        }
        regles.exigerCreditActif(deblocage.getCreditSpot());
        ReglesDeblocageCreditSpot.exigerValeurApresEmission(requete.dateValeur(), deblocage.getDateEmission());

        BigDecimal montantTva = TvaResolver.resoudre(deblocage.getMontant(), requete.tauxTva(), requete.montantTva());
        Transaction transaction = mapper.toEntity(requete, deblocage, banque, montantTva);
        Transaction enregistree = rattacher(transaction, banque.getId(), requete.rapprochementId());

        deblocage.setStatut(StatutDeblocageCreditSpot.PAYE);
        deblocage.setDateOperation(enregistree.getDateOperations());
        deblocage.setDateValeur(enregistree.getDateValeur());
        deblocage.setLibelle(enregistree.getLibelle());
        deblocage.setObservation(enregistree.getObservation());
        repository.save(deblocage);
        agios.recalculer(deblocage.getCreditSpot());
        return enregistree;
    }

    @Override
    @Transactional
    public void synchroniser(Long deblocageId, LocalDate dateValeur, LocalDate dateOperation, String libelle, String observation) {
        DeblocageCreditSpot deblocage = trouver(deblocageId);
        ReglesDeblocageCreditSpot.exigerValeurApresEmission(dateValeur, emissionDeLaTransaction(deblocage));
        deblocage.setDateValeur(dateValeur);
        deblocage.setDateOperation(dateOperation);
        deblocage.setLibelle(libelle);
        deblocage.setObservation(observation);
        repository.save(deblocage);
        agios.recalculer(deblocage.getCreditSpot());
    }

    @Override
    @Transactional
    public void synchroniserMontant(Long deblocageId, BigDecimal montant, LocalDate dateEmission) {
        DeblocageCreditSpot deblocage = trouver(deblocageId);
        LocalDate emission = dateEmission != null ? dateEmission : deblocage.getDateEmission();
        regles.verifierDates(deblocage.getCreditSpot(), emission, deblocage.getDateEcheance());
        ReglesDeblocageCreditSpot.exigerValeurApresEmission(deblocage.getDateValeur(), emission);
        regles.verifierPlafondDeblocage(deblocage.getCreditSpot(), deblocage.getId(), montant, true, emission,
                deblocage.getDateValeur());
        regles.verifierCouvertureRemboursements(deblocage.getCreditSpot().getId(), deblocage.getId(), montant, true);
        deblocage.setMontant(montant);
        deblocage.setDateEmission(emission);
        repository.save(deblocage);
        agios.recalculer(deblocage.getCreditSpot());
    }

    /**
     * Date d'émission que portera le déblocage après la modification de sa transaction : celle de la transaction, déjà
     * mise à jour quand elle change dans la même modification (sa propagation suit celle des dates).
     */
    private LocalDate emissionDeLaTransaction(DeblocageCreditSpot deblocage) {
        return transactionRepository.findByTransactionSourceInAndReferent(Set.of(TransactionSource.CREDIT_SPOT_DEBLOCAGE),
                        deblocage.getId()).stream()
                .map(Transaction::getDateEmission).filter(Objects::nonNull).findFirst()
                .orElse(deblocage.getDateEmission());
    }

    private DeblocageCreditSpot trouver(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Déblocage de crédit spot introuvable avec l'ID: " + id));
    }

    private Transaction rattacher(Transaction transaction, Long banqueId, Long rapprochementId) {
        if (rapprochementId == null) {
            throw new ValidationException(
                    "rapprochementId est obligatoire. Veuillez sélectionner le rapprochement cible avant de valider.");
        }
        Rapprochement rapprochement = rapprochementRepository.findById(rapprochementId)
                .orElseThrow(() -> new ValidationException("Rapprochement introuvable avec l'ID: " + rapprochementId));
        if (rapprochement.getStatut() != StatutRapprochement.EN_COURS
                && rapprochement.getStatut() != StatutRapprochement.CLOTURE_PROVISOIRE) {
            throw new ValidationException("Impossible de valider vers un rapprochement " + rapprochement.getStatut()
                    + ". Seuls EN_COURS et CLOTURE_PROVISOIRE sont acceptés.");
        }
        transaction.setRapprochement(rapprochement);
        Transaction enregistree = transactionRepository.save(transaction);
        if (rapprochement.getStatut() == StatutRapprochement.CLOTURE_PROVISOIRE) {
            soldeCascadeService.recalculerCascade(banqueId);
        }
        return enregistree;
    }
}
