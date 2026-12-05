package staport.finance.gBanque.moyensDePaiements.lcn.services;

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
import staport.finance.gBanque.LigneFonctionnelle.generalLignes.entities.LigneFonctionnelle;
import staport.finance.gBanque.LigneFonctionnelle.generalLignes.services.LigneFonctionnelleReader;
import staport.finance.gBanque.audit.AuditOperation;
import staport.finance.gBanque.audit.AuditableAction;
import staport.finance.gBanque.exception.customExceptions.ResourceNotFoundException;
import staport.finance.gBanque.moyensDePaiements.lcn.dtos.*;
import staport.finance.gBanque.moyensDePaiements.lcn.entities.Lcn;
import staport.finance.gBanque.moyensDePaiements.lcn.exceptions.LcnBusinessException;
import staport.finance.gBanque.moyensDePaiements.lcn.mapper.LcnMapper;
import staport.finance.gBanque.moyensDePaiements.lcn.metrics.LcnMetrics;
import staport.finance.gBanque.moyensDePaiements.lcn.repositories.LcnRepository;
import staport.finance.gBanque.moyensDePaiements.lcn.specs.LcnSpecification;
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

import static staport.finance.gBanque.LigneFonctionnelle.NatureLigneFonctionnelle.services.NatureLigneFonctionnelleService.ESC_COM_CODE;

/**
 * Service métier du module LCN.
 *
 * <p>Façade publique du domaine {@code lcn} (architecture.md — Encapsulation des domaines) :
 * les autres modules doivent passer par ce service ou par {@link LcnReader}, jamais par
 * {@code LcnRepository} directement.
 */
@Service
public class LcnService {

    private static final Logger log = LoggerFactory.getLogger(LcnService.class);
    private final GardeLienTransactionService gardeLienTransaction;
    private final LcnRepository lcnRepository;
    private final IBanqueService banqueService;
    private final LigneFonctionnelleReader ligneFonctionnelleReader;
    private final LcnMapper lcnMapper;
    private final LcnMetrics lcnMetrics;
    private final TableauExportService tableauExportService;

    public LcnService(LcnRepository lcnRepository, IBanqueService banqueService,
                       LigneFonctionnelleReader ligneFonctionnelleReader, LcnMapper lcnMapper, LcnMetrics lcnMetrics,
                       TableauExportService tableauExportService,
            GardeLienTransactionService gardeLienTransaction) {
        this.gardeLienTransaction = gardeLienTransaction;
        this.lcnRepository = lcnRepository;
        this.banqueService = banqueService;
        this.ligneFonctionnelleReader = ligneFonctionnelleReader;
        this.lcnMapper = lcnMapper;
        this.lcnMetrics = lcnMetrics;
        this.tableauExportService = tableauExportService;
    }


    @Transactional
    @AuditableAction(operation = AuditOperation.CREATE, entity = Lcn.class)
    public LcnResponseDTO createLcn(LcnRequestDto requestDto) {
        log.info("Création d'un nouveau LCN d'encaissement: {}", requestDto);

        validateEscompteBusinessRule(requestDto.getType(), requestDto.getNatureLcn());

        Banque banque = banqueService.findOrThrow(requestDto.getBanqueId());

        LigneFonctionnelle ligneFonctionnelle = null;

        //  Association automatique pour les LCN de type ESCOMPTE
        if (requestDto.getNatureLcn() == NatureLcn.ESCOMPTE) {
            log.debug("LCN de type ESCOMPTE détecté - recherche de la ligne fonctionnelle escompte commerciale pour la banque ID: {}",
                    banque.getId());

            ligneFonctionnelle = ligneFonctionnelleReader
                    .findByBanqueIdAndNatureLigneFonctionnelleCodeAndActifTrue(banque.getId(), ESC_COM_CODE)
                    .orElseThrow(() -> {
                        log.error("Ligne fonctionnelle escompte commerciale active introuvable pour la banque ID: {}",
                                banque.getId());
                        return new ResourceNotFoundException(
                                "Aucune ligne fonctionnelle escompte commerciale active n'a été trouvée pour la banque '" +
                                        banque.getNom() + "' (ID: " + banque.getId() + "). " +
                                        "Veuillez activer une ligne fonctionnelle escompte commerciale avant de créer un LCN de type ESCOMPTE.");
                    });

            log.info("Ligne fonctionnelle escompte commerciale trouvée: ID={}, Plafond={}",
                    ligneFonctionnelle.getId(),
                    ligneFonctionnelle.getPlafond());
        }

        // Création de l'entité LCN
        Lcn lcn = lcnMapper.toEntity(requestDto, banque);

        //  Association de la ligne fonctionnelle si type ESCOMPTE
        if (ligneFonctionnelle != null) {
            lcn.setLigneFonctionnelle(ligneFonctionnelle);
            log.debug("LCN associé à la ligne fonctionnelle ID={}", ligneFonctionnelle.getId());
        }

        lcn = lcnRepository.save(lcn);
        lcnMetrics.incrementerCreation(lcn.getType());

        log.info("LCN créé avec succès - ID: {}, Type: {}, Nature: {}, Ligne fonctionnelle: {}",
                lcn.getId(),
                lcn.getType(),
                lcn.getNatureLcn(),
                ligneFonctionnelle != null ? ligneFonctionnelle.getId() : "N/A");

        return toDto(lcn);
    }

    @Transactional
    @AuditableAction(operation = AuditOperation.UPDATE, entity = Lcn.class)
    public LcnResponseDTO editEncaissementLcn(Long id, LcnRequestDto dto) {
        log.info("Modification du LCN d'encaissement ID={} avec les données={}", id, dto);

        Lcn existingLcn = trouverOuLeverException(id);

        if (existingLcn.getType() != Type.ENCAISSEMENT) {
            log.warn("Tentative de modification d'un LCN qui n'est pas de type ENCAISSEMENT, ID={}", id);
            throw new LcnBusinessException(
                    "Modification interdite: le lcn with id " + id + " n'est pas de type ENCAISSEMENT.");
        }

        if (existingLcn.getStatut() == StatutMoyenPaiement.REGLE) {
            log.warn("Tentative de modification d'un LCN déjà réglé, ID={}", id);
            throw new LcnBusinessException(
                    "Modification interdite: le lcn with id " + id + " est déjà réglé.");
        }

        if (dto.getDateEmission() != null) {
            existingLcn.setDateEmission(dto.getDateEmission());
        }

        if (dto.getNumero() != null) {
            existingLcn.setNumero(dto.getNumero());
        }

        if (dto.getNatureLcn() != null) {
            //  Si on change la nature vers ESCOMPTE, il faut associer la ligne fonctionnelle
            if (dto.getNatureLcn() == NatureLcn.ESCOMPTE &&
                    existingLcn.getNatureLcn() != NatureLcn.ESCOMPTE) {

                log.debug("Changement de nature vers ESCOMPTE - recherche de la ligne fonctionnelle");
                LigneFonctionnelle ligneFonctionnelle = ligneFonctionnelleReader
                        .findByBanqueIdAndNatureLigneFonctionnelleCodeAndActifTrue(
                                existingLcn.getBanque().getId(), ESC_COM_CODE)
                        .orElseThrow(() -> {
                            log.error("Ligne fonctionnelle escompte commerciale active introuvable pour la banque ID: {}",
                                    dto.getBanqueId());
                            return new ResourceNotFoundException(
                                    "Aucune ligne fonctionnelle escompte commerciale active n'a été trouvée pour cette banque.");
                        });

                existingLcn.setLigneFonctionnelle(ligneFonctionnelle);
                log.debug("Ligne fonctionnelle ID={} associée au LCN", ligneFonctionnelle.getId());
            }

            // Si on change la nature depuis ESCOMPTE vers autre chose, on dissocie la ligne
            if (dto.getNatureLcn() != NatureLcn.ESCOMPTE &&
                    existingLcn.getNatureLcn() == NatureLcn.ESCOMPTE) {
                log.debug("Changement de nature depuis ESCOMPTE - dissociation de la ligne fonctionnelle");
                existingLcn.setLigneFonctionnelle(null);
            }

            existingLcn.setNatureLcn(dto.getNatureLcn());
        }

        if (dto.getDateEcheance() != null) {
            existingLcn.setDateEcheance(dto.getDateEcheance());
        }

        if (dto.getBanqueId() != null) {
            existingLcn.setBanque(banqueService.findOrThrow(dto.getBanqueId()));
        }

        if (dto.getMontant() != null) {
            existingLcn.setMontant(dto.getMontant());
        }

        if (dto.getEmetteur() != null) {
            existingLcn.setEmetteur(dto.getEmetteur());
        }

        existingLcn = lcnRepository.save(existingLcn);
        log.info("LCN ID={} mis à jour avec succès", id);
        return toDto(existingLcn);
    }

    @Transactional(readOnly = true)
    public LcnResponseDTO getLcnById(Long id) {
        log.debug("Récupération du LCN avec l'ID={}", id);
        return toDto(trouverOuLeverException(id));
    }

    /**
     * Supprime un LCN saisi manuellement.
     *
     * <p>Un LCN issu de la synchronisation FunPaiement ({@code idPaiement} renseigné) ne peut pas
     * être supprimé : le lecteur de synchro relit tout l'historique à chaque exécution et la seule
     * clé d'idempotence est {@code findByIdPaiement}. Supprimer la ligne efface cette clé, et la
     * synchro suivante la recrée à l'identique. Pour retirer une telle ligne des encours, l'annuler
     * plutôt que la supprimer : une ligne existante n'est jamais recréée ni écrasée par la synchro.
     * Même règle que {@code VirementService.deleteVirement} (boucle constatée en production sur les
     * virements en juillet 2026).
     */
    @Transactional
    @AuditableAction(operation = AuditOperation.DELETE, entity = Lcn.class)
    public void deleteLcn(Long id) {
        log.info("Suppression du LCN avec l'ID={}", id);

        Lcn lcn = trouverOuLeverException(id);

        if (lcn.getStatut() == StatutMoyenPaiement.REGLE) {
            log.warn("Tentative de suppression d'un LCN déjà réglé, ID={}", id);
            throw new LcnBusinessException("Suppression interdite: le lcn with id " + id + " est déjà réglé.");
        }

        if (lcn.getIdPaiement() != null) {
            log.warn("Tentative de suppression d'un LCN synchronisé, ID={}, idPaiement={}",
                    id, lcn.getIdPaiement());
            throw new LcnBusinessException(
                    "Suppression interdite: le LCN " + id + " provient de la synchronisation FunPaiement "
                            + "et serait recréé à la prochaine synchronisation. Annulez-le plutôt que de le supprimer.");
        }

        // GBAN-42 : jamais de suppression d'une opération déjà liée à une transaction de rapprochement.
        gardeLienTransaction.exigerSansTransaction(Set.of(TransactionSource.LCN_DECAISSEMENT, TransactionSource.LCN_ENCAISSEMENT, TransactionSource.LCN_ESCOMPTE), id);
        lcnRepository.deleteById(id);
        log.info("LCN ID={} supprimé avec succès", id);
    }

    @Transactional(readOnly = true)
    public Page<LcnResponseDTO> getDecaissements(LcnSearchDTO searchDto, Pageable pageable) {
        log.debug("Recherche des LCN de décaissement avec les filtres={} et pagination={}", searchDto, pageable);

        Page<Lcn> lcnPage = lcnRepository.findAll(decaissementSpec(searchDto), stablePageable(pageable));
        log.debug("{} LCN de décaissement trouvé(s)", lcnPage.getTotalElements());

        return lcnPage.map(this::toDto);
    }

    @Transactional(readOnly = true)
    public Page<LcnResponseDTO> getEncaissements(LcnSearchDTO searchDto, Pageable pageable) {
        log.debug("Recherche des LCN d'encaissement avec les filtres={} et pagination={}", searchDto, pageable);

        Page<Lcn> lcnPage = lcnRepository.findAll(encaissementSpec(searchDto), stablePageable(pageable));
        log.debug("{} LCN d'encaissement trouvé(s)", lcnPage.getTotalElements());

        return lcnPage.map(this::toDto);
    }

    @Transactional(readOnly = true)
    public Page<LcnResponseDTO> getEscomptes(LcnSearchDTO searchDto, Pageable pageable) {
        log.debug("Recherche des LCN d'escompte avec les filtres={} et pagination={}", searchDto, pageable);

        Page<Lcn> lcnPage = lcnRepository.findAll(escompteSpec(searchDto), stablePageable(pageable));
        log.debug("{} LCN d'escompte trouvé(s)", lcnPage.getTotalElements());

        return lcnPage.map(this::toDto);
    }

    /**
     * Nombre de LCN échus à la date donnée, groupés par banque — façade publique sur
     * {@link LcnRepository#countEchusGroupedByBanque}. Permet à d'autres domaines (ex.
     * l'agrégateur accueil de Bank) de lire cette information sans jamais injecter
     * {@code LcnRepository} directement (Backend/CLAUDE.md, "Encapsulation des domaines").
     */
    @Transactional(readOnly = true)
    public List<Object[]> countEchusGroupedByBanque(LocalDate today) {
        return lcnRepository.countEchusGroupedByBanque(today);
    }

    /**
     * Nombre de LCN échus pour une banque donnée — façade publique sur
     * {@link LcnRepository#countEchusByBanqueId}. Utilisé par l'agrégateur accueil (requête
     * ciblée sur une seule banque, plus efficace que {@link #countEchusGroupedByBanque}).
     */
    @Transactional(readOnly = true)
    public long countEchusByBanqueId(Long banqueId, LocalDate today) {
        return lcnRepository.countEchusByBanqueId(banqueId, today);
    }

    // ── Export PDF / Excel ────────────────────────────────────────────────────

    /** Colonnes exportables des 3 listes LCN ; clés alignées sur {@code LCN_COLONNES_EXPORT} du frontend. */
    static final List<ColonneExport<Lcn>> COLONNES_EXPORT = List.of(
            ColonneExport.texte("numero", "N° LCN", 9f, Lcn::getNumero),
            ColonneExport.date("dateEmission", "Date d'émission", 8f, Lcn::getDateEmission),
            ColonneExport.date("dateEcheance", "Date d'échéance", 8f, Lcn::getDateEcheance),
            ColonneExport.date("dateOperation", "Date d'opération", 8f, Lcn::getDateOperation),
            ColonneExport.date("dateValeur", "Date de valeur", 8f, Lcn::getDateValeur),
            ColonnesMoyenPaiement.montant(Lcn::getMontant, Lcn::getType),
            ColonneExport.texte("emetteur", "Émetteur", 11f, Lcn::getEmetteur),
            ColonneExport.texte("beneficiaire", "Bénéficiaire", 11f, Lcn::getBeneficiaire),
            ColonneExport.texte("banque", "Banque", 10f, l -> l.getBanque() != null ? l.getBanque().getNom() : null),
            ColonneExport.centre("nature", "Nature", 8f, l -> l.getNatureLcn() != null ? libelleNature(l.getNatureLcn()) : null),
            ColonneExport.texte("libelle", "Libellé", 11f, LcnService::libelle),
            ColonneExport.texte("observation", "Observation", 9f, LcnService::observation),
            ColonnesMoyenPaiement.statut(Lcn::getStatut));

    /** Exporte tous les LCN d'encaissement filtrés (sans pagination), avec les colonnes demandées ({@code null} : toutes). */
    @Transactional(readOnly = true)
    public byte[] exportEncaissements(LcnSearchDTO searchDto, FormatExport format, List<String> colonnes) {
        log.info("Export {} des LCN d'encaissement — critères: {}, colonnes: {}", format, searchDto, colonnes);
        return exporter("État des LCN d'Encaissement", "LCN encaissement", encaissementSpec(searchDto), searchDto, format, colonnes);
    }

    @Transactional(readOnly = true)
    public byte[] exportEscomptes(LcnSearchDTO searchDto, FormatExport format, List<String> colonnes) {
        log.info("Export {} des LCN d'escompte — critères: {}, colonnes: {}", format, searchDto, colonnes);
        return exporter("État des LCN d'Escompte", "LCN escompte", escompteSpec(searchDto), searchDto, format, colonnes);
    }

    @Transactional(readOnly = true)
    public byte[] exportDecaissements(LcnSearchDTO searchDto, FormatExport format, List<String> colonnes) {
        log.info("Export {} des LCN de décaissement — critères: {}, colonnes: {}", format, searchDto, colonnes);
        return exporter("État des LCN de Décaissement", "LCN décaissement", decaissementSpec(searchDto), searchDto, format, colonnes);
    }

    private byte[] exporter(String titre, String feuille, Specification<Lcn> spec, LcnSearchDTO searchDto,
                            FormatExport format, List<String> colonnes) {
        List<Lcn> lcns = lcnRepository.findAll(spec, Sort.by("dateEmission", "id"));
        TableauExport<Lcn> export = ColonnesMoyenPaiement.parBanque(titre, feuille, "LCN", filtres(searchDto), lcns,
                l -> l.getBanque() != null ? l.getBanque().getNom() : null);
        return tableauExportService.exporter(format, export, TableauExportService.selectionner(COLONNES_EXPORT, colonnes));
    }

    private List<String> filtres(LcnSearchDTO dto) {
        List<String> lignes = new ArrayList<>();
        ColonnesMoyenPaiement.texte(lignes, "N° LCN", dto.numero());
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

    private static String libelleNature(NatureLcn nature) {
        return switch (nature) {
            case ESCOMPTE -> "Escompte";
            case ENCAISSEMENT -> "Encaissement";
        };
    }

    // ── Helpers internes ──────────────────────────────────────────────────────

    private Specification<Lcn> decaissementSpec(LcnSearchDTO searchDto) {
        return Specification.where(LcnSpecification.hasNumero(searchDto.numero()))
                .and(LcnSpecification.hasBeneficiaire(searchDto.beneficiaire()))
                .and(LcnSpecification.hasBanqueNom(searchDto.nomBanque()))
                .and(LcnSpecification.hasStatut(searchDto.statut()))
                .and(LcnSpecification.byDateEmissionRange(searchDto.dateEmissionFrom(), searchDto.dateEmissionTo()))
                .and(LcnSpecification.byDateEcheanceRange(searchDto.dateEcheanceFrom(), searchDto.dateEcheanceTo()))
                .and(LcnSpecification.byDateOperationRange(searchDto.dateOperationFrom(), searchDto.dateOperationTo()))
                .and(LcnSpecification.byDateValeurRange(searchDto.dateValeurFrom(), searchDto.dateValeurTo()))
                .and(LcnSpecification.hasType(Type.DECAISSEMENT));
    }

    /** LCN d'encaissement simples : type ENCAISSEMENT, hors nature ESCOMPTE (nature nulle incluse). */
    private Specification<Lcn> encaissementSpec(LcnSearchDTO searchDto) {
        return Specification.where(LcnSpecification.hasType(Type.ENCAISSEMENT))
                .and(LcnSpecification.isNotEscompte())
                .and(encaissementSearchFilters(searchDto));
    }

    /** LCN d'escompte : type ENCAISSEMENT et nature ESCOMPTE. */
    private Specification<Lcn> escompteSpec(LcnSearchDTO searchDto) {
        return Specification.where(LcnSpecification.hasType(Type.ENCAISSEMENT))
                .and(LcnSpecification.hasNatureLcn(NatureLcn.ESCOMPTE))
                .and(encaissementSearchFilters(searchDto));
    }

    private Specification<Lcn> encaissementSearchFilters(LcnSearchDTO searchDto) {
        return Specification.where(LcnSpecification.byDateEmissionRange(searchDto.dateEmissionFrom(), searchDto.dateEmissionTo()))
                .and(LcnSpecification.byDateEcheanceRange(searchDto.dateEcheanceFrom(), searchDto.dateEcheanceTo()))
                .and(LcnSpecification.byDateOperationRange(searchDto.dateOperationFrom(), searchDto.dateOperationTo()))
                .and(LcnSpecification.byDateValeurRange(searchDto.dateValeurFrom(), searchDto.dateValeurTo()))
                .and(LcnSpecification.hasEmetteur(searchDto.emetteur()))
                .and(LcnSpecification.hasMontant(searchDto.montant()))
                .and(LcnSpecification.hasBeneficiaire(searchDto.beneficiaire()))
                .and(LcnSpecification.hasBanqueNom(searchDto.nomBanque()))
                .and(LcnSpecification.hasStatut(searchDto.statut()))
                .and(LcnSpecification.hasNumero(searchDto.numero()));
    }

    private void validateEscompteBusinessRule(Type type, NatureLcn nature) {
        if (nature == NatureLcn.ESCOMPTE && type != Type.ENCAISSEMENT) {
            log.warn("Règle métier violée: tentative de création d'un LCN ESCOMPTE avec le type {}", type);
            throw new LcnBusinessException(
                    "Règle métier violée: Un LCN de nature ESCOMPTE ne peut être créé que pour des opérations d'ENCAISSEMENT. " +
                            "Type fourni: " + type + ". Veuillez corriger le type ou la nature du LCN.");
        }
    }

    private Lcn trouverOuLeverException(Long id) {
        return lcnRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Lcn with id " + id + " not found."));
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
    private LcnResponseDTO toDto(Lcn lcn) {
        LcnResponseDTO dto = lcnMapper.toDto(lcn);
        dto.setObservation(observation(lcn));
        dto.setLibelle(libelle(lcn));
        return dto;
    }

    private static String observation(Lcn lcn) {
        return " LCN N° " + lcn.getNumero();
    }

    private static String libelle(Lcn lcn) {
        return lcn.getType() == Type.DECAISSEMENT ? lcn.getBeneficiaire() : lcn.getEmetteur();
    }
}
