package staport.finance.gBanque.moyensDePaiements.virementInternational.service;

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
import staport.finance.gBanque.moyensDePaiements.virementInternational.dtos.*;
import staport.finance.gBanque.moyensDePaiements.virementInternational.entities.VirementInternational;
import staport.finance.gBanque.moyensDePaiements.virementInternational.exceptions.VirementInternationalBusinessException;
import staport.finance.gBanque.moyensDePaiements.virementInternational.mapper.VirementInternationalMapper;
import staport.finance.gBanque.moyensDePaiements.virementInternational.metrics.VirementInternationalMetrics;
import staport.finance.gBanque.moyensDePaiements.virementInternational.repositories.VirementInternationalRepository;
import staport.finance.gBanque.moyensDePaiements.virementInternational.specs.VirementInternationalSpec;
import staport.finance.gBanque.moyensDePaiements.virements.enums.Type;
import staport.finance.gBanque.moyensDePaiements.export.ColonnesMoyenPaiement;
import staport.finance.gBanque.reports.export.ColonneExport;
import staport.finance.gBanque.reports.export.FormatExport;
import staport.finance.gBanque.reports.export.TableauExport;
import staport.finance.gBanque.reports.export.TableauExportService;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import staport.finance.gBanque.moyensDePaiements.synchronisation.enums.StatutMoyenPaiement;
import staport.finance.gBanque.reports.utils.MontantFormatter;

/**
 * Service métier du module Virement International.
 *
 * <p>Façade publique du domaine {@code virementInternational} (architecture.md — Encapsulation
 * des domaines) : les autres modules doivent passer par ce service, jamais par
 * {@code VirementInternationalRepository} directement.
 *
 * <p>Particularité métier : contrairement à Chèque/LCN/Virement, ce module n'a aucune
 * synchronisation FunPaiement — encaissements et décaissements sont tous deux saisis
 * manuellement (aucun {@code VirementInternationalPaymentProcessor} n'existe dans le module
 * {@code synchronisation}).
 */
@Service
public class VirementInternationalService {

    private static final Logger log = LoggerFactory.getLogger(VirementInternationalService.class);
    private final GardeLienTransactionService gardeLienTransaction;
    private final VirementInternationalRepository virementInternationalRepository;
    private final IBanqueService banqueService;
    private final VirementInternationalMapper virementInternationalMapper;
    private final VirementInternationalMetrics virementInternationalMetrics;
    private final TableauExportService tableauExportService;

    public VirementInternationalService(
            VirementInternationalRepository virementInternationalRepository,
            IBanqueService banqueService,
            VirementInternationalMapper virementInternationalMapper,
            VirementInternationalMetrics virementInternationalMetrics,
            TableauExportService tableauExportService,
            GardeLienTransactionService gardeLienTransaction) {
        this.gardeLienTransaction = gardeLienTransaction;
        this.virementInternationalRepository = virementInternationalRepository;
        this.banqueService = banqueService;
        this.virementInternationalMapper = virementInternationalMapper;
        this.virementInternationalMetrics = virementInternationalMetrics;
        this.tableauExportService = tableauExportService;
    }

    /**
     * Crée un nouveau virement international (ENCAISSEMENT ou DECAISSEMENT).
     */
    @Transactional
    @AuditableAction(operation = AuditOperation.CREATE, entity = VirementInternational.class)
    public VirementInternationalResponseDto createVirementInternational(VirementInternationalRequestDto dto) {
        log.info("Création d'un nouveau virement international de type {}: {}", dto.getType(), dto);

        Banque banque = banqueService.findOrThrow(dto.getBanqueId());
        VirementInternational virement = virementInternationalMapper.toEntity(dto, banque);
        virement = virementInternationalRepository.save(virement);
        virementInternationalMetrics.incrementerCreation(virement.getType());

        log.info("Virement international créé avec succès avec l'ID: {} (Type: {})", virement.getId(), virement.getType());
        return virementInternationalMapper.toDto(virement);
    }

    /**
     * Modifie un virement international existant. La modification n'est autorisée que si le
     * virement n'est pas déjà réglé.
     */
    @Transactional
    @AuditableAction(operation = AuditOperation.UPDATE, entity = VirementInternational.class)
    public VirementInternationalResponseDto editVirementInternational(Long id, VirementInternationalRequestDto dto) {
        log.info("Modification du virement international ID={} avec les données={}", id, dto);

        VirementInternational existingVirement = trouverOuLeverException(id);

        if (existingVirement.getStatut() == StatutMoyenPaiement.REGLE) {
            log.warn("Tentative de modification d'un virement international déjà réglé, ID={}", id);
            throw new VirementInternationalBusinessException("Modification interdite: le virement international with id " + id + " est déjà réglé.");
        }

        Banque banque = dto.getBanqueId() != null && !dto.getBanqueId().equals(existingVirement.getBanque().getId())
                ? banqueService.findOrThrow(dto.getBanqueId())
                : existingVirement.getBanque();

        VirementInternational updatedVirement = virementInternationalMapper.updateEntity(existingVirement, dto, banque);

        updatedVirement = virementInternationalRepository.save(updatedVirement);
        log.info("Virement international ID={} mis à jour avec succès", id);
        return virementInternationalMapper.toDto(updatedVirement);
    }

    @Transactional(readOnly = true)
    public VirementInternationalResponseDto getVirementInternationalById(Long id) {
        log.debug("Récupération du virement international avec l'ID={}", id);
        return virementInternationalMapper.toDto(trouverOuLeverException(id));
    }

    @Transactional(readOnly = true)
    public Page<VirementInternationalResponseDto> getVirementsInternationaux(
            VirementInternationalSearchDto searchDto, Pageable pageable) {
        log.debug("Recherche des virements internationaux avec les filtres={} et pagination={}", searchDto, pageable);

        Specification<VirementInternational> spec = VirementInternationalSpec.bySearchDto(searchDto);
        Page<VirementInternational> virementPage = virementInternationalRepository.findAll(spec, stablePageable(pageable));

        log.debug("{} virement(s) international(aux) trouvé(s)", virementPage.getTotalElements());
        return virementPage.map(virementInternationalMapper::toDto);
    }

    @Transactional(readOnly = true)
    public Page<VirementInternationalResponseDto> getEncaissementVirementsInternationaux(
            VirementInternationalSearchDto searchDto, Pageable pageable) {
        log.debug("Recherche des virements internationaux d'encaissement avec les filtres={} et pagination={}",
                searchDto, pageable);

        Specification<VirementInternational> spec = VirementInternationalSpec.bySearchDto(searchDto)
                .and(VirementInternationalSpec.hasType(Type.ENCAISSEMENT));
        Page<VirementInternational> virementPage = virementInternationalRepository.findAll(spec, stablePageable(pageable));

        log.debug("{} virement(s) international(aux) d'encaissement trouvé(s)", virementPage.getTotalElements());
        return virementPage.map(virementInternationalMapper::toDto);
    }

    @Transactional(readOnly = true)
    public Page<VirementInternationalResponseDto> getDecaissementVirementsInternationaux(
            VirementInternationalSearchDto searchDto, Pageable pageable) {
        log.debug("Recherche des virements internationaux de décaissement avec les filtres={} et pagination={}",
                searchDto, pageable);

        Specification<VirementInternational> spec = VirementInternationalSpec.bySearchDto(searchDto)
                .and(VirementInternationalSpec.hasType(Type.DECAISSEMENT));
        Page<VirementInternational> virementPage = virementInternationalRepository.findAll(spec, stablePageable(pageable));

        log.debug("{} virement(s) international(aux) de décaissement trouvé(s)", virementPage.getTotalElements());
        return virementPage.map(virementInternationalMapper::toDto);
    }

    /**
     * Supprime un virement international. La suppression n'est autorisée que si le virement n'est
     * pas déjà réglé.
     */
    @Transactional
    @AuditableAction(operation = AuditOperation.DELETE, entity = VirementInternational.class)
    public void deleteVirementInternational(Long id) {
        log.info("Suppression du virement international ID={}", id);

        VirementInternational virement = trouverOuLeverException(id);

        if (virement.getStatut() == StatutMoyenPaiement.REGLE) {
            log.warn("Tentative de suppression d'un virement international déjà réglé, ID={}", id);
            throw new VirementInternationalBusinessException("Suppression interdite: le virement international with id " + id + " est déjà réglé.");
        }

        // GBAN-42 : jamais de suppression d'une opération déjà liée à une transaction de rapprochement.
        gardeLienTransaction.exigerSansTransaction(Set.of(TransactionSource.VIREMENT_INTERNATIONAL), id);
        virementInternationalRepository.delete(virement);
        log.info("Virement international ID={} supprimé avec succès", id);
    }

    // ── Export PDF / Excel ────────────────────────────────────────────────────

    /** Colonnes exportables, dans l'ordre de la liste ; clés alignées sur {@code VIREMENT_INTERNATIONAL_COLONNES_EXPORT} du frontend. */
    static final List<ColonneExport<VirementInternational>> COLONNES_EXPORT = List.of(
            ColonneExport.date("dateEmission", "Date d'émission", 8f, VirementInternational::getDateEmission),
            ColonneExport.date("dateOperation", "Date d'opération", 8f, VirementInternational::getDateOperation),
            ColonneExport.date("dateValeur", "Date de valeur", 8f, VirementInternational::getDateValeur),
            ColonneExport.texte("beneficiaire", "Bénéficiaire", 11f, VirementInternational::getBeneficiaire),
            ColonneExport.texte("emetteur", "Émetteur", 11f, VirementInternational::getEmetteur),
            ColonneExport.texte("banque", "Banque", 10f, v -> v.getBanque() != null ? v.getBanque().getNom() : null),
            ColonnesMoyenPaiement.montant(VirementInternational::getMontant, VirementInternational::getType),
            ColonneExport.centre("type", "Type", 9f, v -> libelleType(v.getType())),
            ColonneExport.texte("libelle", "Libellé", 11f, VirementInternational::getLibelle),
            ColonneExport.texte("observation", "Observation", 10f, VirementInternational::getObservation),
            ColonnesMoyenPaiement.statut(VirementInternational::getStatut));

    /** Exporte tous les virements internationaux filtrés (sans pagination), avec les colonnes demandées ({@code null} : toutes). */
    @Transactional(readOnly = true)
    public byte[] exporter(VirementInternationalSearchDto searchDto, FormatExport format, List<String> colonnes) {
        log.info("Export {} des virements internationaux — critères: {}, colonnes: {}", format, searchDto, colonnes);
        List<VirementInternational> virements = virementInternationalRepository.findAll(
                VirementInternationalSpec.bySearchDto(searchDto),
                Sort.by("dateEmission", "id"));
        TableauExport<VirementInternational> export = ColonnesMoyenPaiement.parBanque("État des Virements Internationaux",
                "Virements internationaux", "virement(s)", filtres(searchDto), virements,
                ligne -> ligne.getBanque() != null ? ligne.getBanque().getNom() : null);
        return tableauExportService.exporter(format, export, TableauExportService.selectionner(COLONNES_EXPORT, colonnes));
    }

    private List<String> filtres(VirementInternationalSearchDto dto) {
        List<String> lignes = new ArrayList<>();
        if (dto.banqueId() != null) {
            try {
                lignes.add("Banque : " + banqueService.findOrThrow(dto.banqueId()).getNom());
            } catch (ResourceNotFoundException ignored) {
                // Filtre obsolète (banque supprimée depuis) — ignoré dans le rappel des filtres.
            }
        }
        ColonnesMoyenPaiement.texte(lignes, "Bénéficiaire", dto.beneficiaire());
        ColonnesMoyenPaiement.texte(lignes, "Émetteur", dto.emetteur());
        ColonnesMoyenPaiement.texte(lignes, "Libellé", dto.libelle());
        ColonnesMoyenPaiement.texte(lignes, "Observation", dto.observation());
        ColonnesMoyenPaiement.texte(lignes, "Type", libelleType(dto.type()));
        ColonnesMoyenPaiement.texte(lignes, "Statut", ColonnesMoyenPaiement.libelle(dto.statut()));
        if (dto.montant() != null) {
            lignes.add("Montant : " + MontantFormatter.format(dto.montant()) + " MAD");
        }
        ColonnesMoyenPaiement.plage(lignes, "Date émission", dto.dateEmissionFrom(), dto.dateEmissionTo());
        ColonnesMoyenPaiement.plage(lignes, "Date opération", dto.dateOperationFrom(), dto.dateOperationTo());
        ColonnesMoyenPaiement.plage(lignes, "Date valeur", dto.dateValeurFrom(), dto.dateValeurTo());
        return lignes;
    }

    private static String libelleType(Type type) {
        if (type == null) return null;
        return type == Type.ENCAISSEMENT ? "Encaissement" : "Décaissement";
    }

    // ── Helpers internes ──────────────────────────────────────────────────────

    private VirementInternational trouverOuLeverException(Long id) {
        return virementInternationalRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("VirementInternational with id " + id + " not found."));
    }

    private Pageable stablePageable(Pageable pageable) {
        return pageable.getSort().isSorted()
                ? pageable
                : PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), Sort.by(Sort.Direction.ASC, "id"));
    }
}
