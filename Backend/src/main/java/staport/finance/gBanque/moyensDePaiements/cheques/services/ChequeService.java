package staport.finance.gBanque.moyensDePaiements.cheques.services;

import staport.finance.gBanque.transactions.service.GardeLienTransactionService;
import java.util.Set;
import staport.finance.gBanque.transactions.enums.TransactionSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import staport.finance.gBanque.Bank.entities.Banque;
import staport.finance.gBanque.Bank.services.IBanqueService;
import staport.finance.gBanque.audit.AuditOperation;
import staport.finance.gBanque.audit.AuditableAction;
import staport.finance.gBanque.exception.customExceptions.ResourceNotFoundException;
import staport.finance.gBanque.moyensDePaiements.cheques.dtos.*;
import staport.finance.gBanque.moyensDePaiements.cheques.entities.Cheque;
import staport.finance.gBanque.moyensDePaiements.cheques.exceptions.ChequeBusinessException;
import staport.finance.gBanque.moyensDePaiements.cheques.mappers.ChequeMapper;
import staport.finance.gBanque.moyensDePaiements.cheques.metrics.ChequeMetrics;
import staport.finance.gBanque.moyensDePaiements.cheques.repositories.ChequeRepository;
import staport.finance.gBanque.moyensDePaiements.cheques.specs.ChequeSpec;
import staport.finance.gBanque.moyensDePaiements.synchronisation.enums.StatutMoyenPaiement;
import staport.finance.gBanque.moyensDePaiements.virements.enums.Type;
import staport.finance.gBanque.moyensDePaiements.export.ColonnesMoyenPaiement;
import staport.finance.gBanque.reports.export.ColonneExport;
import staport.finance.gBanque.reports.export.FormatExport;
import staport.finance.gBanque.reports.export.TableauExport;
import staport.finance.gBanque.reports.export.TableauExportService;
import staport.finance.gBanque.reports.utils.MontantFormatter;

import java.util.ArrayList;
import java.util.List;

/**
 * Service métier du module Chèque.
 *
 * <p>Façade publique du domaine {@code cheques} (architecture.md — Encapsulation des domaines) :
 * les autres modules doivent passer par ce service, jamais par {@code ChequeRepository} directement.
 */
@Service
public class ChequeService {

    private static final Logger log = LoggerFactory.getLogger(ChequeService.class);

    private final GardeLienTransactionService gardeLienTransaction;
    private final ChequeRepository chequeRepository;
    private final IBanqueService banqueService;
    private final ChequeMapper chequeMapper;
    private final ChequeMetrics chequeMetrics;
    private final TableauExportService tableauExportService;

    public ChequeService(ChequeRepository chequeRepository, IBanqueService banqueService, ChequeMapper chequeMapper,
                          ChequeMetrics chequeMetrics, TableauExportService tableauExportService,
            GardeLienTransactionService gardeLienTransaction) {
        this.gardeLienTransaction = gardeLienTransaction;
        this.chequeRepository = chequeRepository;
        this.banqueService = banqueService;
        this.chequeMapper = chequeMapper;
        this.chequeMetrics = chequeMetrics;
        this.tableauExportService = tableauExportService;
    }

    @Transactional
    @AuditableAction(operation = AuditOperation.CREATE, entity = Cheque.class)
    public ChequeResponseDto createEncaissementCheque(ChequeRequestDto dto) {
        log.info("Création d'un chèque d'encaissement — numero: {}", dto.getNumero());

        Banque banque = banqueService.findOrThrow(dto.getBanqueId());
        Cheque cheque = chequeMapper.toEntity(dto, banque);
        cheque = chequeRepository.save(cheque);
        chequeMetrics.incrementerCreation(cheque.getType());

        log.info("Chèque créé — id: {}", cheque.getId());
        return toDto(cheque);
    }

    @Transactional
    @AuditableAction(operation = AuditOperation.UPDATE, entity = Cheque.class)
    public ChequeResponseDto editEncaissementCheque(Long id, ChequeRequestDto dto) {
        log.info("Modification chèque encaissement — id: {}", id);

        Cheque existingCheque = trouverOuLeverException(id);

        if (existingCheque.getType() != Type.ENCAISSEMENT) {
            log.warn("Tentative de modification d'un chèque non ENCAISSEMENT — id: {}", id);
            throw new ChequeBusinessException("Modification interdite : le chèque id " + id + " n'est pas de type ENCAISSEMENT.");
        }

        if (existingCheque.getStatut() == StatutMoyenPaiement.REGLE) {
            log.warn("Tentative de modification d'un chèque déjà réglé — id: {}", id);
            throw new ChequeBusinessException("Modification interdite : le chèque id " + id + " est déjà réglé.");
        }

        if (dto.getNumero() != null) {
            existingCheque.setNumero(dto.getNumero());
        }
        if (dto.getDateEmission() != null) {
            existingCheque.setDateEmission(dto.getDateEmission());
        }
        if (dto.getDateEcheance() != null) {
            existingCheque.setDateEcheance(dto.getDateEcheance());
        }
        if (dto.getBanqueId() != null) {
            existingCheque.setBanque(banqueService.findOrThrow(dto.getBanqueId()));
        }
        if (dto.getMontant() != null) {
            existingCheque.setMontant(dto.getMontant());
        }
        if (dto.getEmetteur() != null) {
            existingCheque.setEmetteur(dto.getEmetteur());
        }

        existingCheque = chequeRepository.save(existingCheque);
        log.info("Chèque modifié — id: {}", id);
        return toDto(existingCheque);
    }

    @Transactional(readOnly = true)
    public ChequeResponseDto getChequeById(Long id) {
        log.debug("Récupération chèque — id: {}", id);
        return toDto(trouverOuLeverException(id));
    }

    /**
     * Supprime un chèque saisi manuellement.
     *
     * <p>Un chèque issu de la synchronisation FunPaiement ({@code idPaiement} renseigné) ne peut pas
     * être supprimé : le lecteur de synchro relit tout l'historique à chaque exécution et la seule
     * clé d'idempotence est {@code findByIdPaiement}. Supprimer la ligne efface cette clé, et la
     * synchro suivante la recrée à l'identique. Pour retirer une telle ligne des encours, l'annuler
     * plutôt que la supprimer : une ligne existante n'est jamais recréée ni écrasée par la synchro.
     * Même règle que {@code VirementService.deleteVirement} (boucle constatée en production sur les
     * virements en juillet 2026).
     */
    @Transactional
    @AuditableAction(operation = AuditOperation.DELETE, entity = Cheque.class)
    public void deleteCheque(Long id) {
        log.info("Suppression chèque — id: {}", id);

        Cheque cheque = trouverOuLeverException(id);

        if (cheque.getStatut() == StatutMoyenPaiement.REGLE) {
            log.warn("Tentative de suppression d'un chèque déjà réglé — id: {}", id);
            throw new ChequeBusinessException("Suppression interdite : le chèque id " + id + " est déjà réglé.");
        }

        if (cheque.getIdPaiement() != null) {
            log.warn("Tentative de suppression d'un chèque synchronisé — id: {}, idPaiement: {}",
                    id, cheque.getIdPaiement());
            throw new ChequeBusinessException(
                    "Suppression interdite : le chèque " + id + " provient de la synchronisation FunPaiement "
                            + "et serait recréé à la prochaine synchronisation. Annulez-le plutôt que de le supprimer.");
        }

        // GBAN-42 : jamais de suppression d'une opération déjà liée à une transaction de rapprochement.
        gardeLienTransaction.exigerSansTransaction(Set.of(TransactionSource.CHEQUE), id);
        chequeRepository.deleteById(id);
        log.info("Chèque supprimé — id: {}", id);
    }

    @Transactional(readOnly = true)
    public Page<ChequeResponseDto> getAllDecaissement(ChequeSearchDto searchDto, Pageable pageable) {
        log.debug("Recherche chèques décaissement — critères: {}", searchDto);
        Page<Cheque> chequePage = chequeRepository.findAll(specDecaissement(searchDto), stablePageable(pageable));
        log.debug("{} chèque(s) de décaissement trouvé(s)", chequePage.getTotalElements());
        return chequePage.map(this::toDto);
    }

    @Transactional(readOnly = true)
    public Page<ChequeResponseDto> getAllEncaissement(ChequeSearchDto searchDto, Pageable pageable) {
        log.debug("Recherche chèques encaissement — critères: {}", searchDto);
        Page<Cheque> chequePage = chequeRepository.findAll(specEncaissement(searchDto), stablePageable(pageable));
        log.debug("{} chèque(s) d'encaissement trouvé(s)", chequePage.getTotalElements());
        return chequePage.map(this::toDto);
    }

    private Specification<Cheque> specEncaissement(ChequeSearchDto searchDto) {
        return Specification.where(ChequeSpec.hasType(Type.ENCAISSEMENT))
                .and(ChequeSpec.hasNomBanque(searchDto.nomBanque()))
                .and(ChequeSpec.hasStatut(searchDto.statut()))
                .and(ChequeSpec.hasMontant(searchDto.montant()))
                .and(ChequeSpec.byDateEmissionRange(searchDto.dateEmissionFrom(), searchDto.dateEmissionTo()))
                .and(ChequeSpec.byDateEcheanceRange(searchDto.dateEcheanceFrom(), searchDto.dateEcheanceTo()))
                .and(ChequeSpec.byDateOperationRange(searchDto.dateOperationFrom(), searchDto.dateOperationTo()))
                .and(ChequeSpec.byDateValeurRange(searchDto.dateValeurFrom(), searchDto.dateValeurTo()))
                .and(ChequeSpec.hasEmetteur(searchDto.emetteur()))
                .and(ChequeSpec.hasNumero(searchDto.numero()));
    }

    private Specification<Cheque> specDecaissement(ChequeSearchDto searchDto) {
        return Specification.where(ChequeSpec.hasNumero(searchDto.numero()))
                .and(ChequeSpec.hasBeneficiaire(searchDto.beneficiaire()))
                .and(ChequeSpec.hasNomBanque(searchDto.nomBanque()))
                .and(ChequeSpec.hasStatut(searchDto.statut()))
                .and(ChequeSpec.byDateEmissionRange(searchDto.dateEmissionFrom(), searchDto.dateEmissionTo()))
                .and(ChequeSpec.byDateEcheanceRange(searchDto.dateEcheanceFrom(), searchDto.dateEcheanceTo()))
                .and(ChequeSpec.byDateOperationRange(searchDto.dateOperationFrom(), searchDto.dateOperationTo()))
                .and(ChequeSpec.byDateValeurRange(searchDto.dateValeurFrom(), searchDto.dateValeurTo()))
                .and(ChequeSpec.hasType(Type.DECAISSEMENT));
    }

    // ── Export PDF / Excel ────────────────────────────────────────────────────

    /** Colonnes exportables, dans l'ordre de la liste ; clés alignées sur {@code CHEQUE_COLONNES_EXPORT} du frontend. */
    static final List<ColonneExport<Cheque>> COLONNES_EXPORT = List.of(
            ColonneExport.texte("numero", "N° Chèque", 9f, Cheque::getNumero),
            ColonneExport.date("dateEmission", "Date d'émission", 8f, Cheque::getDateEmission),
            ColonneExport.date("dateEcheance", "Date d'échéance", 8f, Cheque::getDateEcheance),
            ColonneExport.date("dateOperation", "Date d'opération", 8f, Cheque::getDateOperation),
            ColonneExport.date("dateValeur", "Date de valeur", 8f, Cheque::getDateValeur),
            ColonnesMoyenPaiement.montant(Cheque::getMontant, Cheque::getType),
            ColonneExport.texte("emetteur", "Émetteur", 11f, Cheque::getEmetteur),
            ColonneExport.texte("beneficiaire", "Bénéficiaire", 11f, Cheque::getBeneficiaire),
            ColonneExport.texte("banque", "Banque", 10f, c -> c.getBanque() != null ? c.getBanque().getNom() : null),
            ColonneExport.texte("libelle", "Libellé", 11f, ChequeService::libelle),
            ColonneExport.texte("observation", "Observation", 9f, ChequeService::observation),
            ColonnesMoyenPaiement.statut(Cheque::getStatut));

    /**
     * Exporte tous les chèques d'encaissement correspondant aux filtres de la liste (sans pagination),
     * avec les colonnes demandées ({@code null} ou vide : toutes).
     */
    @Transactional(readOnly = true)
    public byte[] exportEncaissements(ChequeSearchDto searchDto, FormatExport format, List<String> colonnes) {
        log.info("Export {} des chèques d'encaissement — critères: {}, colonnes: {}", format, searchDto, colonnes);
        return exporter("État des Chèques d'Encaissement", "Chèques encaissement",
                specEncaissement(searchDto), searchDto, format, colonnes);
    }

    @Transactional(readOnly = true)
    public byte[] exportDecaissements(ChequeSearchDto searchDto, FormatExport format, List<String> colonnes) {
        log.info("Export {} des chèques de décaissement — critères: {}, colonnes: {}", format, searchDto, colonnes);
        return exporter("État des Chèques de Décaissement", "Chèques décaissement",
                specDecaissement(searchDto), searchDto, format, colonnes);
    }

    private byte[] exporter(String titre, String feuille, Specification<Cheque> spec, ChequeSearchDto searchDto,
                            FormatExport format, List<String> colonnes) {
        List<Cheque> cheques = chequeRepository.findAll(spec,
                Sort.by("dateEmission", "id"));
        TableauExport<Cheque> export = ColonnesMoyenPaiement.parBanque(titre, feuille, "chèque(s)", filtres(searchDto), cheques,
                c -> c.getBanque() != null ? c.getBanque().getNom() : null);
        return tableauExportService.exporter(format, export, TableauExportService.selectionner(COLONNES_EXPORT, colonnes));
    }

    private List<String> filtres(ChequeSearchDto dto) {
        List<String> lignes = new ArrayList<>();
        ColonnesMoyenPaiement.texte(lignes, "N° Chèque", dto.numero());
        ColonnesMoyenPaiement.texte(lignes, "Banque", dto.nomBanque());
        ColonnesMoyenPaiement.texte(lignes, "Bénéficiaire", dto.beneficiaire());
        ColonnesMoyenPaiement.texte(lignes, "Émetteur", dto.emetteur());
        ColonnesMoyenPaiement.texte(lignes, "Statut", ColonnesMoyenPaiement.libelle(dto.statut()));
        if (dto.montant() != null) {
            lignes.add("Montant : " + MontantFormatter.format(dto.montant()) + " MAD");
        }
        ColonnesMoyenPaiement.plage(lignes, "Date émission", dto.dateEmissionFrom(), dto.dateEmissionTo());
        ColonnesMoyenPaiement.plage(lignes, "Date échéance", dto.dateEcheanceFrom(), dto.dateEcheanceTo());
        ColonnesMoyenPaiement.plage(lignes, "Date opération", dto.dateOperationFrom(), dto.dateOperationTo());
        ColonnesMoyenPaiement.plage(lignes, "Date valeur", dto.dateValeurFrom(), dto.dateValeurTo());
        return lignes;
    }

    // ── Helpers internes ──────────────────────────────────────────────────────

    private Cheque trouverOuLeverException(Long id) {
        return chequeRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Cheque with id " + id + " not found."));
    }

    private Pageable stablePageable(Pageable pageable) {
        return pageable.getSort().isSorted()
                ? pageable
                : PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), Sort.by(Sort.Direction.ASC, "id"));
    }

    /**
     * Mappe l'entité vers le DTO puis applique les libellés d'affichage calculés
     * (règle métier propre au service — jamais dans le Mapper, cf. architecture.md).
     */
    private ChequeResponseDto toDto(Cheque cheque) {
        ChequeResponseDto dto = chequeMapper.toDto(cheque);
        dto.setObservation(observation(cheque));
        dto.setLibelle(libelle(cheque));
        return dto;
    }

    private static String observation(Cheque cheque) {
        return "CHQ N°" + cheque.getNumero();
    }

    private static String libelle(Cheque cheque) {
        return cheque.getType() == Type.DECAISSEMENT ? cheque.getBeneficiaire() : cheque.getEmetteur();
    }
}
