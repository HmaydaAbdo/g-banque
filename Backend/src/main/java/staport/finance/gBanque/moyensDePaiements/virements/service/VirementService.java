package staport.finance.gBanque.moyensDePaiements.virements.service;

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
import staport.finance.gBanque.moyensDePaiements.virements.dtos.*;
import staport.finance.gBanque.moyensDePaiements.virements.entities.Virement;
import staport.finance.gBanque.moyensDePaiements.virements.enums.Type;
import staport.finance.gBanque.moyensDePaiements.virements.exceptions.VirementBusinessException;
import staport.finance.gBanque.moyensDePaiements.virements.mapper.VirementMapper;
import staport.finance.gBanque.moyensDePaiements.virements.metrics.VirementMetrics;
import staport.finance.gBanque.moyensDePaiements.virements.repositories.VirementRepository;
import staport.finance.gBanque.moyensDePaiements.virements.specs.VirementSpec;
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
 * Service métier du module Virement.
 *
 * <p>Façade publique du domaine {@code virements} (architecture.md — Encapsulation des domaines) :
 * les autres modules doivent passer par ce service, jamais par {@code VirementRepository} directement.
 */
@Service
public class VirementService {

    private static final Logger log = LoggerFactory.getLogger(VirementService.class);
    private final GardeLienTransactionService gardeLienTransaction;
    private final VirementRepository virementRepository;
    private final IBanqueService banqueService;
    private final VirementMapper virementMapper;
    private final VirementMetrics virementMetrics;
    private final TableauExportService tableauExportService;

    public VirementService(VirementRepository virementRepository, IBanqueService banqueService,
                            VirementMapper virementMapper, VirementMetrics virementMetrics,
                            TableauExportService tableauExportService,
            GardeLienTransactionService gardeLienTransaction) {
        this.gardeLienTransaction = gardeLienTransaction;
        this.virementRepository = virementRepository;
        this.banqueService = banqueService;
        this.virementMapper = virementMapper;
        this.virementMetrics = virementMetrics;
        this.tableauExportService = tableauExportService;
    }

    @Transactional
    @AuditableAction(operation = AuditOperation.CREATE, entity = Virement.class)
    public VirementResponseDto createEncaissementVirement(VirementRequestDto dto) {
        log.info("Création d'un nouveau virement d'encaissement: {}", dto);

        Banque banque = banqueService.findOrThrow(dto.getBanqueBeneficiaireId());
        Virement virement = virementMapper.toEntity(dto, banque);
        virement = virementRepository.save(virement);
        virementMetrics.incrementerCreation(virement.getType());

        log.info("Virement créé avec succès avec l'ID: {}", virement.getId());
        return toDto(virement);
    }

    @Transactional
    @AuditableAction(operation = AuditOperation.UPDATE, entity = Virement.class)
    public VirementResponseDto editEncaissementVirement(Long id, VirementRequestDto dto) {
        log.info("Modification du virement d'encaissement ID={} avec les données={}", id, dto);

        Virement existingVirement = trouverOuLeverException(id);

        if (existingVirement.getType() != Type.ENCAISSEMENT) {
            log.warn("Tentative de modification d'un virement qui n'est pas de type ENCAISSEMENT, ID={}", id);
            throw new VirementBusinessException("Modification interdite: le virement with id " + id + " n'est pas de type ENCAISSEMENT.");
        }

        if (existingVirement.getStatut() == StatutMoyenPaiement.REGLE) {
            log.warn("Tentative de modification d'un virement déjà réglé, ID={}", id);
            throw new VirementBusinessException("Modification interdite: le virement with id " + id + " est déjà réglé.");
        }

        if (dto.getMontant() != null) {
            existingVirement.setMontant(dto.getMontant());
        }
        if (dto.getDateReception() != null) {
            existingVirement.setDateEmission(dto.getDateReception());
        }
        if (dto.getEmetteur() != null) {
            existingVirement.setEmetteur(dto.getEmetteur());
        }
        if (dto.getBanqueBeneficiaireId() != null) {
            existingVirement.setBanqueBeneficiare(banqueService.findOrThrow(dto.getBanqueBeneficiaireId()));
        }

        existingVirement = virementRepository.save(existingVirement);
        log.info("Virement ID={} mis à jour avec succès", id);
        return toDto(existingVirement);
    }

    @Transactional(readOnly = true)
    public VirementResponseDto getVirementById(Long id) {
        log.debug("Récupération du virement avec l'ID={}", id);
        return toDto(trouverOuLeverException(id));
    }

    @Transactional(readOnly = true)
    public Page<VirementResponseDto> getEncaissementVirements(VirementSearchDto searchDto, Pageable pageable) {
        log.debug("Recherche des virements d'encaissement avec les filtres={} et pagination={}", searchDto, pageable);

        Specification<Virement> spec = VirementSpec.bySearchDto(searchDto)
                .and(VirementSpec.hasType(Type.ENCAISSEMENT));

        Page<Virement> virementPage = virementRepository.findAll(spec, stablePageable(pageable));
        log.debug("{} virement(s) d'encaissement trouvé(s)", virementPage.getTotalElements());
        return virementPage.map(this::toDto);
    }

    @Transactional(readOnly = true)
    public Page<VirementResponseDto> getDecaissementVirements(VirementSearchDto searchDto, Pageable pageable) {
        log.debug("Recherche des virements de décaissement avec les filtres={} et pagination={}", searchDto, pageable);

        Specification<Virement> spec = VirementSpec.bySearchDto(searchDto)
                .and(VirementSpec.hasType(Type.DECAISSEMENT));

        Page<Virement> virementPage = virementRepository.findAll(spec, stablePageable(pageable));
        log.debug("{} virement(s) de décaissement trouvé(s)", virementPage.getTotalElements());
        return virementPage.map(this::toDto);
    }

    /**
     * Supprime un virement saisi manuellement.
     *
     * <p>Un virement issu de la synchronisation FunPaiement ({@code idPaiement} renseigné) ne peut
     * pas être supprimé : le lecteur de synchro relit tout l'historique à chaque exécution
     * ({@code PaymentItemReader.open()} → {@code fetchAll()}) et la seule clé d'idempotence est
     * {@code findByIdPaiement}. Supprimer la ligne efface cette clé, et la synchro suivante la
     * recrée à l'identique — boucle observée en production du 13 au 17/07/2026 sur les
     * encaissements de virements internes du 18/03/2026. Pour retirer une telle ligne des encours,
     * l'annuler plutôt que la supprimer : une ligne existante n'est jamais recréée ni écrasée par
     * la synchro.
     */
    @Transactional
    @AuditableAction(operation = AuditOperation.DELETE, entity = Virement.class)
    public void deleteVirement(Long id) {
        log.info("Suppression du virement ID={}", id);

        Virement virement = trouverOuLeverException(id);

        if (virement.getStatut() == StatutMoyenPaiement.REGLE) {
            log.warn("Tentative de suppression d'un virement déjà réglé, ID={}", id);
            throw new VirementBusinessException("Suppression interdite: le virement with id " + id + " est déjà réglé.");
        }

        if (virement.getIdPaiement() != null) {
            log.warn("Tentative de suppression d'un virement synchronisé, ID={}, idPaiement={}",
                    id, virement.getIdPaiement());
            throw new VirementBusinessException(
                    "Suppression interdite: le virement " + id + " provient de la synchronisation FunPaiement "
                            + "et serait recréé à la prochaine synchronisation. Annulez-le plutôt que de le supprimer.");
        }

        // GBAN-42 : jamais de suppression d'une opération déjà liée à une transaction de rapprochement.
        gardeLienTransaction.exigerSansTransaction(Set.of(TransactionSource.Virement), id);
        virementRepository.delete(virement);
        log.info("Virement ID={} supprimé avec succès", id);
    }

    /**
     * Nombre de virements échus à la date donnée, groupés par banque — façade publique sur
     * {@link VirementRepository#countEchusGroupedByBanque}. Permet à d'autres domaines (ex.
     * l'agrégateur accueil de Bank) de lire cette information sans jamais injecter
     * {@code VirementRepository} directement (Backend/CLAUDE.md, "Encapsulation des domaines").
     */
    @Transactional(readOnly = true)
    public List<Object[]> countEchusGroupedByBanque(LocalDate today) {
        return virementRepository.countEchusGroupedByBanque(today);
    }

    /**
     * Nombre de virements échus pour une banque donnée — façade publique sur
     * {@link VirementRepository#countEchusByBanqueId}. Utilisé par l'agrégateur accueil (requête
     * ciblée sur une seule banque, plus efficace que {@link #countEchusGroupedByBanque}).
     */
    @Transactional(readOnly = true)
    public long countEchusByBanqueId(Long banqueId, LocalDate today) {
        return virementRepository.countEchusByBanqueId(banqueId, today);
    }

    // ── Export PDF / Excel ────────────────────────────────────────────────────

    /**
     * Colonnes exportables, dans l'ordre de la liste ; clés alignées sur {@code VIREMENT_COLONNES_EXPORT}
     * du frontend. Seul le libellé de la date d'émission change : « Date de réception » à l'encaissement.
     */
    static List<ColonneExport<Virement>> colonnesExport(Type type) {
        return List.of(
                ColonneExport.texte("numero", "N° Virement", 9f, Virement::getNumero),
                ColonneExport.date("dateEmission", type == Type.ENCAISSEMENT ? "Date de réception" : "Date d'émission", 8f, Virement::getDateEmission),
                ColonneExport.date("dateOperation", "Date d'opération", 8f, Virement::getDateOperation),
                ColonneExport.date("dateValeur", "Date de valeur", 8f, Virement::getDateValeur),
                ColonneExport.texte("emetteur", "Émetteur", 11f, Virement::getEmetteur),
                ColonneExport.texte("beneficiaire", "Bénéficiaire", 11f, Virement::getBeneficiaire),
                ColonneExport.texte("banqueEmettrice", "Banque émettrice", 10f,
                        v -> v.getBanqueEmettrice() != null ? v.getBanqueEmettrice().getNom() : null),
                ColonneExport.texte("banqueBeneficiaire", type == Type.ENCAISSEMENT ? "Banque d'encaissement" : "Banque bénéficiaire", 10f,
                        VirementService::banqueBeneficiaireNom),
                ColonneExport.texte("ribBeneficiaire", "RIB bénéficiaire", 12f, Virement::getRibBeneficiaire),
                ColonnesMoyenPaiement.montant(Virement::getMontant, Virement::getType),
                ColonneExport.texte("libelle", "Libellé", 11f, VirementService::libelle),
                ColonneExport.texte("observation", "Observation", 9f, VirementService::observation),
                ColonnesMoyenPaiement.statut(Virement::getStatut));
    }

    /** Banque Staport d'un virement : celle qui encaisse à l'encaissement, celle qui émet au décaissement. */
    private static String banqueStaport(Virement v, Type type) {
        Banque banque = type == Type.ENCAISSEMENT ? v.getBanqueBeneficiare() : v.getBanqueEmettrice();
        return banque != null ? banque.getNom() : null;
    }

    /** Exporte tous les virements d'encaissement filtrés (sans pagination), avec les colonnes demandées ({@code null} : toutes). */
    @Transactional(readOnly = true)
    public byte[] exportEncaissements(VirementSearchDto searchDto, FormatExport format, List<String> colonnes) {
        log.info("Export {} des virements d'encaissement — critères: {}, colonnes: {}", format, searchDto, colonnes);
        return exporter("État des Virements d'Encaissement", "Virements encaissement", Type.ENCAISSEMENT, searchDto, format, colonnes);
    }

    @Transactional(readOnly = true)
    public byte[] exportDecaissements(VirementSearchDto searchDto, FormatExport format, List<String> colonnes) {
        log.info("Export {} des virements de décaissement — critères: {}, colonnes: {}", format, searchDto, colonnes);
        return exporter("État des Virements de Décaissement", "Virements décaissement", Type.DECAISSEMENT, searchDto, format, colonnes);
    }

    private byte[] exporter(String titre, String feuille, Type type, VirementSearchDto searchDto,
                            FormatExport format, List<String> colonnes) {
        Specification<Virement> spec = VirementSpec.bySearchDto(searchDto).and(VirementSpec.hasType(type));
        List<Virement> virements = virementRepository.findAll(spec, Sort.by("dateEmission", "id"));
        TableauExport<Virement> export = ColonnesMoyenPaiement.parBanque(titre, feuille, "virement(s)", filtres(searchDto),
                virements, v -> banqueStaport(v, type));
        return tableauExportService.exporter(format, export, TableauExportService.selectionner(colonnesExport(type), colonnes));
    }

    private List<String> filtres(VirementSearchDto dto) {
        List<String> lignes = new ArrayList<>();
        ColonnesMoyenPaiement.texte(lignes, "N° Virement", dto.numero());
        ColonnesMoyenPaiement.texte(lignes, "Banque bénéficiaire", dto.banqueBeneficiaire());
        ColonnesMoyenPaiement.texte(lignes, "Banque émettrice", dto.nomBanqueEmettrice());
        ColonnesMoyenPaiement.texte(lignes, "Bénéficiaire", dto.beneficiaire());
        ColonnesMoyenPaiement.texte(lignes, "Émetteur", dto.emetteur());
        ColonnesMoyenPaiement.texte(lignes, "RIB bénéficiaire", dto.ribBeneficiaire());
        ColonnesMoyenPaiement.texte(lignes, "Statut", ColonnesMoyenPaiement.libelle(dto.statut()));
        if (dto.montant() != null) {
            lignes.add("Montant : " + MontantFormatter.format(dto.montant()) + " MAD");
        }
        ColonnesMoyenPaiement.plage(lignes, "Date émission", dto.dateEmissionFrom(), dto.dateEmissionTo());
        ColonnesMoyenPaiement.plage(lignes, "Date opération", dto.dateOperationFrom(), dto.dateOperationTo());
        ColonnesMoyenPaiement.plage(lignes, "Date valeur", dto.dateValeurFrom(), dto.dateValeurTo());
        return lignes;
    }

    private static String banqueBeneficiaireNom(Virement v) {
        return v.getBanqueBeneficiare() != null ? v.getBanqueBeneficiare().getNom() : v.getNomBanqueBeneficiaireLibre();
    }

    // ── Helpers internes ──────────────────────────────────────────────────────

    private Virement trouverOuLeverException(Long id) {
        return virementRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Virement with id " + id + " not found."));
    }

    private Pageable stablePageable(Pageable pageable) {
        return pageable.getSort().isSorted()
                ? pageable
                : PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), Sort.by(Sort.Direction.ASC, "id"));
    }

    /**
     * Mappe l'entité vers le DTO puis applique les champs d'affichage calculés
     * (règle métier propre au service — jamais dans le Mapper, cf. architecture.md) :
     * libellé, observation, et le nom de la banque bénéficiaire (référencée ou libre).
     */
    private VirementResponseDto toDto(Virement virement) {
        VirementResponseDto dto = virementMapper.toDto(virement);
        dto.setObservation(observation(virement));
        dto.setLibelle(libelle(virement));
        dto.setBanqueBeneficiaire(banqueBeneficiaireNom(virement));
        return dto;
    }

    private static String observation(Virement virement) {
        return " VIREMENT N° " + virement.getNumero();
    }

    private static String libelle(Virement virement) {
        return virement.getType() == Type.DECAISSEMENT ? virement.getBeneficiaire() : virement.getEmetteur();
    }
}
