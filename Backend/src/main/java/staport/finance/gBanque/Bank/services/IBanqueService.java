package staport.finance.gBanque.Bank.services;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.web.multipart.MultipartFile;
import staport.finance.gBanque.Bank.dtos.request.BanqueRequest;
import staport.finance.gBanque.Bank.dtos.request.BanqueSearchCriteria;
import staport.finance.gBanque.Bank.dtos.request.DemandeManuscriteRequest;
import staport.finance.gBanque.Bank.dtos.request.EmailsCourrierRequest;
import staport.finance.gBanque.Bank.dtos.response.BanqueResponse;
import staport.finance.gBanque.Bank.dtos.response.EmailsCourrierBanqueResponse;
import staport.finance.gBanque.Bank.entities.Banque;

import java.math.BigDecimal;
import java.util.List;

/**
 * Service contract for the Banque module.
 * Controllers must inject this interface (DIP), never the concrete class.
 * All operations that read the live balance read it from the Transaction table
 * (soldeDepart + SUM confirmed credits - SUM confirmed debits); the removed
 * soldeActuel column on the entity is no longer involved.
 */
public interface IBanqueService {

    /**
     * Creates a new banque. The logo file is mandatory.
     */
    BanqueResponse createBanque(BanqueRequest request, MultipartFile logoFile);

    /**
     * Returns a single banque by ID, with its live computed balance.
     */
    BanqueResponse getBanqueById(Long id);

    /**
     * Returns a paginated, filtered list of banques.
     */
    Page<BanqueResponse> getAllBanques(BanqueSearchCriteria criteria, Pageable pageable);

    /**
     * Updates name, devise, adresse, and agence. Logo is optional on update.
     */
    BanqueResponse updateBanque(Long id, BanqueRequest request, MultipartFile logoFile);

    /**
     * Deletes a banque only if all three guards pass:
     * <ol>
     *   <li>No active lignes fonctionnelles</li>
     *   <li>No pending (unconfirmed) transactions</li>
     *   <li>Computed balance == 0</li>
     * </ol>
     *
     * @throws staport.finance.gBanque.exception.customExceptions.ResourceNotFoundException if not found
     * @throws staport.finance.gBanque.Bank.exceptions.BanqueDeletionException if a guard fails
     */
    void deleteBanque(Long id);

    /**
     * Returns the plafond of the active Facilité de Caisse ligne for the given banque,
     * or {@link BigDecimal#ZERO} if none exists.
     */
    BigDecimal getPlafondFC(Long banqueId);

    List<Long> getAllBanqueIds();

    Banque findOrThrow(Long id);

    /**
     * Recherche une banque par son nom, insensible à la casse.
     *
     * <p>Façade dédiée au module {@code moyensDePaiements.batch} (synchronisation FunPaiement) —
     * le nom de banque est la seule clé disponible côté système externe, contrairement aux autres
     * consommateurs cross-domaine qui résolvent toujours une banque par ID.
     */
    java.util.Optional<Banque> findByNomIgnoreCase(String nom);

    /**
     * Returns every Banque entity. Façade pour les domaines qui ont besoin de la liste
     * complète des entités (ex. {@code BankAccueilAggregatorService}) — jamais via
     * {@code BanqueRepository} directement (Backend/CLAUDE.md, "Encapsulation des domaines").
     */
    List<Banque> getAllBanqueEntities();

    /** Adresses e-mail du courrier des demandes de caution de chaque banque, par nom (GBAN-83). */
    List<EmailsCourrierBanqueResponse> listerEmailsCourrier();

    /** Modifie les adresses e-mail du courrier des demandes de caution d'une banque (GBAN-83) ; opération auditée. */
    EmailsCourrierBanqueResponse modifierEmailsCourrier(Long id, EmailsCourrierRequest request);

    /** Règle si la banque exige une demande de caution remplie à la main puis scannée (GBAN-96) ; opération auditée. */
    EmailsCourrierBanqueResponse modifierDemandeManuscrite(Long id, DemandeManuscriteRequest request);
}
