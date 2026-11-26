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
import staport.finance.gBanque.creditspot.entities.RemboursementCreditSpot;
import staport.finance.gBanque.creditspot.enums.StatutRemboursementCreditSpot;
import staport.finance.gBanque.creditspot.repositories.RemboursementCreditSpotRepository;
import staport.finance.gBanque.creditspot.services.AgiosCreditSpotSynchronisation;
import staport.finance.gBanque.creditspot.services.ReglesDeblocageCreditSpot;
import staport.finance.gBanque.creditspot.services.EncoursCreditSpotCalculateur.Mouvement;
import staport.finance.gBanque.creditspot.services.ReglesRemboursementCreditSpot;
import staport.finance.gBanque.creditspot.validation.dto.RemboursementCreditSpotTransactionRequest;
import staport.finance.gBanque.creditspot.validation.mapper.RemboursementCreditSpotTransactionMapper;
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
 * Validation d'un remboursement de crédit spot : crée la transaction bancaire, l'attache au rapprochement et passe le
 * remboursement à PAYE. La banque validée est celle du crédit. Au paiement, les remboursements payés du crédit ne dépassent
 * pas ses déblocages payés (refus net).
 */
@Service
public class RemboursementCreditSpotValidationService implements IRemboursementCreditSpotValidationService {

    private static final Logger log = LoggerFactory.getLogger(RemboursementCreditSpotValidationService.class);

    private final RemboursementCreditSpotRepository repository;
    private final RemboursementCreditSpotTransactionMapper mapper;
    private final TransactionRepository transactionRepository;
    private final RapprochementRepository rapprochementRepository;
    private final SoldeCascadeService soldeCascadeService;
    private final ReglesRemboursementCreditSpot regles;
    private final AgiosCreditSpotSynchronisation agios;
    private final ReglesDeblocageCreditSpot reglesDeblocage;

    public RemboursementCreditSpotValidationService(RemboursementCreditSpotRepository repository,
                                                RemboursementCreditSpotTransactionMapper mapper,
                                                TransactionRepository transactionRepository,
                                                RapprochementRepository rapprochementRepository,
                                                SoldeCascadeService soldeCascadeService,
                                                ReglesRemboursementCreditSpot regles,
                                                AgiosCreditSpotSynchronisation agios,
                                                ReglesDeblocageCreditSpot reglesDeblocage) {
        this.reglesDeblocage = reglesDeblocage;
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
    @AuditableAction(operation = AuditOperation.UPDATE, entity = RemboursementCreditSpot.class, idAccessor = "getReferent")
    public Transaction valider(RemboursementCreditSpotTransactionRequest requete) {
        log.info("Validation du remboursement de crédit spot {}", requete.remboursementId());
        RemboursementCreditSpot remboursement = trouver(requete.remboursementId());
        if (remboursement.getStatut() == StatutRemboursementCreditSpot.PAYE) {
            throw new ValidationException("Le remboursement " + remboursement.getId() + " est déjà payé.");
        }
        var banque = remboursement.getCreditSpot().getBanque();
        if (requete.banqueId() == null || !banque.getId().equals(requete.banqueId())) {
            throw new ValidationException("Le banqueId fourni (" + requete.banqueId()
                    + ") ne correspond pas à la banque du remboursement " + remboursement.getId() + ".");
        }
        regles.exigerCreditActif(remboursement.getCreditSpot());
        ReglesDeblocageCreditSpot.exigerValeurApresEmission(requete.dateValeur(), remboursement.getDateEmission());
        regles.verifierPaiement(remboursement.getCreditSpot(), remboursement.getMontant(), remboursement.getId());

        BigDecimal montantTva = TvaResolver.resoudre(remboursement.getMontant(), requete.tauxTva(), requete.montantTva());
        Transaction transaction = mapper.toEntity(requete, remboursement, banque, montantTva);
        Transaction enregistree = rattacher(transaction, banque.getId(), requete.rapprochementId());

        remboursement.setStatut(StatutRemboursementCreditSpot.PAYE);
        remboursement.setDateOperation(enregistree.getDateOperations());
        remboursement.setDateValeur(enregistree.getDateValeur());
        remboursement.setLibelle(enregistree.getLibelle());
        remboursement.setObservation(enregistree.getObservation());
        repository.save(remboursement);
        agios.recalculer(remboursement.getCreditSpot());
        return enregistree;
    }

    @Override
    @Transactional
    public void synchroniser(Long remboursementId, LocalDate dateValeur, LocalDate dateOperation, String libelle, String observation) {
        RemboursementCreditSpot remboursement = trouver(remboursementId);
        ReglesDeblocageCreditSpot.exigerValeurApresEmission(dateValeur, emissionDeLaTransaction(remboursement));
        remboursement.setDateValeur(dateValeur);
        remboursement.setDateOperation(dateOperation);
        remboursement.setLibelle(libelle);
        remboursement.setObservation(observation);
        repository.save(remboursement);
        agios.recalculer(remboursement.getCreditSpot());
    }

    @Override
    @Transactional
    public void synchroniserMontant(Long remboursementId, BigDecimal montant, LocalDate dateEmission) {
        RemboursementCreditSpot remboursement = trouver(remboursementId);
        LocalDate emission = dateEmission != null ? dateEmission : remboursement.getDateEmission();
        regles.verifierDateEmission(remboursement.getCreditSpot(), emission);
        ReglesDeblocageCreditSpot.exigerValeurApresEmission(remboursement.getDateValeur(), emission);
        regles.verifierSaisie(remboursement.getCreditSpot(), montant, remboursement.getId());
        regles.verifierPaiement(remboursement.getCreditSpot(), montant, remboursement.getId());
        reglesDeblocage.verifierPlafondRemboursement(remboursement.getCreditSpot(), remboursement.getId(),
                Mouvement.remboursement(montant, true, emission, remboursement.getDateValeur()));
        remboursement.setMontant(montant);
        remboursement.setDateEmission(emission);
        repository.save(remboursement);
        agios.recalculer(remboursement.getCreditSpot());
    }

    /**
     * Date d'émission que portera le remboursement après la modification de sa transaction : celle de la transaction, déjà
     * mise à jour quand elle change dans la même modification (sa propagation suit celle des dates).
     */
    private LocalDate emissionDeLaTransaction(RemboursementCreditSpot remboursement) {
        return transactionRepository.findByTransactionSourceInAndReferent(
                        Set.of(TransactionSource.CREDIT_SPOT_REMBOURSEMENT), remboursement.getId()).stream()
                .map(Transaction::getDateEmission).filter(Objects::nonNull).findFirst()
                .orElse(remboursement.getDateEmission());
    }

    private RemboursementCreditSpot trouver(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Remboursement de crédit spot introuvable avec l'ID: " + id));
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
