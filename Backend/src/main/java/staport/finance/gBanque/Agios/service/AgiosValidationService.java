package staport.finance.gBanque.Agios.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import staport.finance.gBanque.Agios.service.calculateurs.EscompteLcnCalcul;
import staport.finance.gBanque.Agios.entities.Agios;
import staport.finance.gBanque.Agios.exceptions.AgiosBusinessException;
import staport.finance.gBanque.Agios.exceptions.AgiosNotFoundException;
import staport.finance.gBanque.Agios.repository.AgiosRepository;
import staport.finance.gBanque.Agios.service.interfaces.IAgiosValidationService;
import staport.finance.gBanque.audit.AuditableAction;
import staport.finance.gBanque.audit.AuditOperation;
import staport.finance.gBanque.creditspot.services.CreditSpotAgiosReader;
import staport.finance.gBanque.exception.customExceptions.ValidationException;
import staport.finance.gBanque.prefinancement.enums.Status;
import staport.finance.gBanque.rapprochement.entities.Rapprochement;
import staport.finance.gBanque.rapprochement.enums.StatutRapprochement;
import staport.finance.gBanque.rapprochement.repository.RapprochementRepository;
import staport.finance.gBanque.rapprochement.services.SoldeCascadeService;
import staport.finance.gBanque.transactions.entities.Transaction;
import staport.finance.gBanque.transactions.repositories.TransactionRepository;
import staport.finance.gBanque.validation.utils.TvaResolver;
import staport.finance.gBanque.Agios.dtos.AgiosTransactionResponse;
import staport.finance.gBanque.Agios.dtos.AgiosValidationRequest;
import staport.finance.gBanque.Agios.mapper.AgiosTransactionMapper;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.math.RoundingMode;

/**
 * Implémentation du service de validation des agios.
 * <p>
 * Coordonne la création de la transaction bancaire, l'attachement au rapprochement
 * et la mise à jour de l'agios source. Extrait du {@code ValidationService}
 * générique pour respecter le bounded context du module Agios.
 */
@Service
public class AgiosValidationService implements IAgiosValidationService {

    private static final Logger log = LoggerFactory.getLogger(AgiosValidationService.class);

    private final AgiosRepository agiosRepository;
    private final AgiosTransactionMapper agiosTransactionMapper;
    private final TransactionRepository transactionRepository;
    private final RapprochementRepository rapprochementRepository;
    private final SoldeCascadeService soldeCascadeService;
    private final CreditSpotAgiosReader creditSpotAgiosReader;
    private final AgiosFusionService fusionService;

    public AgiosValidationService(
            AgiosRepository agiosRepository,
            AgiosTransactionMapper agiosTransactionMapper,
            TransactionRepository transactionRepository,
            RapprochementRepository rapprochementRepository,
            SoldeCascadeService soldeCascadeService,
            CreditSpotAgiosReader creditSpotAgiosReader,
            AgiosFusionService fusionService) {
        this.agiosRepository        = agiosRepository;
        this.agiosTransactionMapper = agiosTransactionMapper;
        this.transactionRepository  = transactionRepository;
        this.rapprochementRepository = rapprochementRepository;
        this.soldeCascadeService    = soldeCascadeService;
        this.creditSpotAgiosReader  = creditSpotAgiosReader;
        this.fusionService          = fusionService;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @AuditableAction(operation = AuditOperation.UPDATE, entity = Agios.class)
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public AgiosTransactionResponse processAgiosToTransaction(AgiosValidationRequest dto) {
        log.info("Validation agios — agiosId: {}", dto.idAgio());

        Agios agios = agiosRepository.findByIdForUpdate(dto.idAgio())
                .orElseThrow(() -> {
                    log.warn("Agios introuvable — ID: {}", dto.idAgio());
                    return new AgiosNotFoundException(dto.idAgio());
                });

        if (agios.getStatus() == Status.PAYE) {
            log.warn("Tentative de validation d'un agios déjà payé — ID: {}", dto.idAgio());
            throw new AgiosBusinessException("L'agios ID " + dto.idAgio() + " est déjà payé.");
        }
        // Un agios de marché fusionné se paie avec sa fusion (GBAN-93).
        if (agios.estMembreDUnGroupe()) {
            throw new AgiosBusinessException("L'agios " + agios.getId() + " est fusionné dans l'agios " + agios.getAgiosGroupeId()
                    + " : rapprochez la fusion, qui paie tous ses agios de marché en une seule transaction.");
        }
        // L'agios d'un remboursement de crédit spot prévu est prévisionnel : la banque le facture au remboursement (GBAN-87).
        if (agios.getRemboursementCreditSpotId() != null
                && !creditSpotAgiosReader.remboursementPaye(agios.getRemboursementCreditSpotId())) {
            throw new ValidationException("Cet agios est prévisionnel : son remboursement de crédit spot est encore prévu. "
                    + "Payez d'abord le remboursement, puis rapprochez son agios.");
        }

        // Le facturé est le montant comptabilisé : saisi ici, ou déjà porté par l'agios (saisie manuelle).
        BigDecimal montantFacture = dto.montantFacture() != null ? dto.montantFacture() : agios.getMontantFacture();
        if (montantFacture == null || montantFacture.signum() <= 0) {
            throw new ValidationException("Saisissez le montant TTC facturé par la banque pour cet agios.");
        }
        if (montantFacture.stripTrailingZeros().scale() > 2) {
            throw new ValidationException("Le montant facturé ne peut pas avoir plus de deux décimales.");
        }
        agios.setMontantFacture(montantFacture.setScale(2, RoundingMode.HALF_UP));

        if (agios.estIndividuel()) {
            BigDecimal tauxCalcul = dto.tauxTva() != null ? BigDecimal.valueOf(dto.tauxTva()) : dto.tauxTvaCalcul();
            if (tauxCalcul == null || tauxCalcul.signum() < 0 || tauxCalcul.compareTo(BigDecimal.valueOf(100)) > 0) {
                throw new ValidationException("Saisissez le taux de TVA utilisé pour calculer le montant théorique TTC (entre 0 et 100 %).");
            }
            appliquerTvaTheorique(agios, tauxCalcul);
        }

        // Règles de saisie de la TVA (taux choisi XOR montant saisi, bornes) : logique métier,
        // donc portée par le service et non par le mapper (conventions/architecture.md).
        BigDecimal montantTva = TvaResolver.resoudre(
                agios.getMontantFacture(), dto.tauxTva(), dto.montantTva());

        Transaction transactionEntity = agiosTransactionMapper.toEntity(dto, agios, montantTva);
        Transaction savedTransaction  = saveTransactionWithCascade(
                transactionEntity,
                agios.getBanque().getId(),
                dto.rapprochementId(), agios.estIndividuel());

        agios.setStatus(Status.PAYE);
        agios.setObservation(savedTransaction.getObservation());
        agios.setLibelle(savedTransaction.getLibelle());
        agios.setDateValeur(savedTransaction.getDateValeur());
        agios.setDateOperation(savedTransaction.getDateOperations());
        agiosRepository.save(agios);
        fusionService.repercuterSurLesMembres(agios);

        log.info("Agios ID: {} validé — transaction créée ID: {}", dto.idAgio(), savedTransaction.getId());
        return agiosTransactionMapper.toResponseDto(savedTransaction);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional
    public void syncAgiosFromTransaction(Long agiosId, LocalDate dateValeur, LocalDate dateOperation, String libelle, String observation) {
        log.info("Synchronisation agios depuis transaction — agiosId: {}", agiosId);

        Agios agios = agiosRepository.findByIdForUpdate(agiosId)
                .orElseThrow(() -> {
                    log.warn("Agios introuvable pour synchronisation — ID: {}", agiosId);
                    return new AgiosNotFoundException(agiosId);
                });

        if (agios.getStatus() != Status.PAYE) {
            log.warn("Synchronisation ignorée — agios ID: {} n'est pas PAYE", agiosId);
            return;
        }

        agios.setDateValeur(dateValeur);
        agios.setDateOperation(dateOperation);
        agios.setLibelle(libelle);
        agios.setObservation(observation);
        agiosRepository.save(agios);
        fusionService.repercuterSurLesMembres(agios);

        log.info("Agios ID: {} synchronisé depuis transaction", agiosId);
    }

    @Override
    @AuditableAction(operation = AuditOperation.UPDATE, entity = Agios.class)
    @Transactional
    public void syncAgiosMontantFromTransaction(Long agiosId, BigDecimal montant, LocalDate dateEmission) {
        log.info("Synchronisation du montant agios depuis transaction — agiosId: {}", agiosId);

        Agios agios = agiosRepository.findByIdForUpdate(agiosId)
                .orElseThrow(() -> {
                    log.warn("Agios introuvable pour synchronisation — ID: {}", agiosId);
                    return new AgiosNotFoundException(agiosId);
                });

        if (agios.getStatus() != Status.PAYE) {
            log.warn("Synchronisation du montant ignorée — agios ID: {} n'est pas PAYE", agiosId);
            return;
        }

        // Le facturé suit la transaction ; le montant théorique calculé (montantCalcule) n'est jamais touché.
        agios.setMontantFacture(montant.setScale(2, RoundingMode.HALF_UP));
        if (dateEmission != null) {
            agios.setDateEmission(dateEmission);
        }
        agiosRepository.save(agios);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @AuditableAction(operation = AuditOperation.UPDATE, entity = Agios.class)
    @Transactional
    public void syncTvaTheoriqueFromTransaction(Long agiosId, Double tauxTva, BigDecimal tauxTvaCalcul, boolean tvaModifiee) {
        Agios agios = agiosRepository.findByIdForUpdate(agiosId)
                .orElseThrow(() -> new AgiosNotFoundException(agiosId));
        if (!agios.estIndividuel() || agios.getStatus() != Status.PAYE || agios.getMontantCalculeHt() == null) {
            return;
        }
        BigDecimal taux = tauxTva != null ? BigDecimal.valueOf(tauxTva) : tauxTvaCalcul;
        if (tauxTva == null && !tvaModifiee) {
            return;
        }
        if (taux == null || taux.signum() < 0 || taux.compareTo(BigDecimal.valueOf(100)) > 0) {
            throw new ValidationException("La TVA de cet agios d'escompte est modifiée en montant : indiquez aussi le taux de TVA (entre 0 et 100 %) utilisé pour son calcul théorique.");
        }
        appliquerTvaTheorique(agios, taux);
        agiosRepository.save(agios);
        log.info("Agios ID: {} — calcul théorique TTC mis à jour (TVA {} %)", agiosId, taux);
    }

    private static void appliquerTvaTheorique(Agios agios, BigDecimal taux) {
        agios.setTauxTvaCalcul(taux);
        BigDecimal tva = agios.getMontantCalculeHt().multiply(taux)
                .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
        agios.setMontantCalcule(agios.getMontantCalculeHt().add(tva));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @AuditableAction(operation = AuditOperation.UPDATE, entity = Agios.class)
    @Transactional
    public void resetAgios(Long agiosId) {
        log.info("Réinitialisation agios — ID: {}", agiosId);

        Agios agios = agiosRepository.findByIdForUpdate(agiosId)
                .orElseThrow(() -> {
                    log.warn("Agios introuvable pour réinitialisation — ID: {}", agiosId);
                    return new AgiosNotFoundException(agiosId);
                });

        if (agios.getStatus() == Status.PAYE && agiosRepository.existsByAgiosPrincipalId(agiosId)) {
            throw new AgiosBusinessException("L'agios " + agiosId + " a des compléments : annulez ou supprimez-les d'abord pour annuler son rapprochement.");
        }

        agios.setStatus(Status.PREVU);
        agios.setDateOperation(null);
        agios.setDateValeur(null);
        if (agios.getMontantCalcule() != null) {
            // Agios calculé : il redevient prévu au montant calculé, le facturé sera ressaisi au prochain rapprochement.
            agios.setMontantFacture(null);
        }
        if (agios.estIndividuel()) {
            appliquerTvaTheorique(agios, EscompteLcnCalcul.TVA_PAR_DEFAUT);
        }
        agiosRepository.save(agios);
        fusionService.repercuterSurLesMembres(agios);

        log.info("Agios ID: {} remis à PREVU", agiosId);
    }

    // ── Méthodes privées ──────────────────────────────────────────────────────

    /**
     * Attache la transaction au rapprochement cible, la sauvegarde
     * et déclenche le recalcul de solde en cascade si nécessaire.
     */
    private Transaction saveTransactionWithCascade(Transaction transaction,
                                                    Long banqueId,
                                                    Long rapprochementId,
                                                    boolean individuel) {
        Rapprochement rapprochement = rapprochementRepository.findById(rapprochementId)
                .orElseThrow(() -> new ValidationException(
                        "Rapprochement introuvable avec l'ID: " + rapprochementId));

        if (individuel
                && !rapprochement.getBanque().getId().equals(banqueId)) {
            throw new ValidationException("Le rapprochement sélectionné appartient à une autre banque que l'agios.");
        }

        if (rapprochement.getStatut() != StatutRapprochement.EN_COURS
                && rapprochement.getStatut() != StatutRapprochement.CLOTURE_PROVISOIRE) {
            throw new ValidationException(
                    "Impossible de valider vers un rapprochement " + rapprochement.getStatut()
                    + ". Seuls EN_COURS et CLOTURE_PROVISOIRE sont acceptés.");
        }

        transaction.setRapprochement(rapprochement);
        Transaction saved = transactionRepository.save(transaction);

        if (rapprochement.getStatut() == StatutRapprochement.CLOTURE_PROVISOIRE) {
            soldeCascadeService.recalculerCascade(banqueId);
        }

        return saved;
    }
}
