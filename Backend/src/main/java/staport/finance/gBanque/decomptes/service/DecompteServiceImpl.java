package staport.finance.gBanque.decomptes.service;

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
import staport.finance.gBanque.decomptes.dtos.request.DecompteRequestDto;
import staport.finance.gBanque.decomptes.dtos.request.DecompteSearchDto;
import staport.finance.gBanque.decomptes.dtos.response.DecompteResponseDto;
import staport.finance.gBanque.decomptes.entities.Decompte;
import staport.finance.gBanque.decomptes.mapper.DecompteMapper;
import staport.finance.gBanque.decomptes.repositories.DecompteRepository;
import staport.finance.gBanque.decomptes.spec.DecompteSpec;
import staport.finance.gBanque.exception.customExceptions.ResourceNotFoundException;
import staport.finance.gBanque.exception.customExceptions.ValidationException;
import staport.finance.gBanque.marches.entities.Marche;
import staport.finance.gBanque.marches.service.IMarcheService;
import staport.finance.gBanque.prefinancement.enums.Status;
import staport.finance.gBanque.reports.export.ColonneExport;
import staport.finance.gBanque.reports.export.ColonnesOperationMarche;
import staport.finance.gBanque.reports.export.FormatExport;
import staport.finance.gBanque.reports.export.TableauExport;
import staport.finance.gBanque.reports.export.TableauExportService;
import staport.finance.gBanque.reports.utils.MontantFormatter;

import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * Implémentation du service Décompte.
 *
 * <p>Encapsulation des domaines (architecture.md) : la résolution du {@link Marche} et de la
 * {@link Banque} d'encaissement passe exclusivement par la façade publique de chaque module
 * ({@link IMarcheService}, {@link IBanqueService}) — jamais par injection directe d'un
 * {@code Repository} étranger.
 *
 * <p>Anti-N+1 : {@code DecompteRepository.findAll} porte l'{@code @EntityGraph}
 * {@code "Decompte.avecAssociations"} (marché + banque du marché + banque d'encaissement).
 *
 * <p>19/09/2026 : l'encours de décomptes par banque (écran dédié {@code decomptes}) a été retiré —
 * le récapitulatif unifié couvre désormais la validation de cette source.
 * {@code getDecomptesEncoursForBanque}, son export PDF et le calcul de somme par
 * {@code EntityManager} qu'ils utilisaient seuls ont été retirés avec lui.
 */
@Service
public class DecompteServiceImpl implements IDecompteService {

    private static final Logger log = LoggerFactory.getLogger(DecompteServiceImpl.class);

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    /** Tri par défaut : dateValeur DESC, les NULL en dernier */
    private static final Sort DEFAULT_SORT =
            Sort.by(Sort.Order.desc("dateValeur").nullsLast());

    private final GardeLienTransactionService gardeLienTransaction;
    private final DecompteRepository decompteRepository;
    private final DecompteMapper decompteMapper;
    private final IMarcheService marcheService;
    private final IBanqueService banqueService;
    private final TableauExportService tableauExportService;

    public DecompteServiceImpl(DecompteRepository decompteRepository, DecompteMapper decompteMapper,
                                IMarcheService marcheService, IBanqueService banqueService,
                                TableauExportService tableauExportService,
            GardeLienTransactionService gardeLienTransaction) {
        this.gardeLienTransaction = gardeLienTransaction;
        this.decompteRepository = decompteRepository;
        this.decompteMapper = decompteMapper;
        this.marcheService = marcheService;
        this.banqueService = banqueService;
        this.tableauExportService = tableauExportService;
    }

    /**
     * Applique le tri demandé en garantissant NULLS LAST sur dateValeur.
     * Si aucun tri n'est fourni, utilise DEFAULT_SORT.
     */
    private Sort resolveSort(Sort incoming) {
        if (!incoming.isSorted()) return DEFAULT_SORT;
        List<Sort.Order> orders = incoming.stream()
                .map(order -> order.getProperty().equals("dateValeur")
                        ? (order.isAscending()
                                ? Sort.Order.asc("dateValeur").nullsLast()
                                : Sort.Order.desc("dateValeur").nullsLast())
                        : order)
                .toList();
        return Sort.by(orders);
    }

    @Override
    @Transactional
    @AuditableAction(operation = AuditOperation.CREATE, entity = Decompte.class)
    public DecompteResponseDto createDecompte(DecompteRequestDto requestDTO) {
        log.info("Début de création d'un décompte pour le marché ID: {}", requestDTO.marcheId());

        Marche marche = marcheService.findOrThrow(requestDTO.marcheId());
        Banque banqueEncaissement = banqueService.findOrThrow(requestDTO.banqueEncaissementId());

        Decompte decompte = decompteMapper.toEntity(requestDTO, marche, banqueEncaissement);
        decompte.setObservation("Marche: " + marche.getNumero());
        decompte = decompteRepository.save(decompte);

        log.info("Décompte créé avec succès - ID: {}, banque encaissement ID: {}",
                decompte.getId(), banqueEncaissement.getId());

        return decompteMapper.toDto(decompte);
    }

    @Override
    @Transactional
    @AuditableAction(operation = AuditOperation.UPDATE, entity = Decompte.class)
    public DecompteResponseDto updateDecompte(Long id, DecompteRequestDto requestDTO) {
        log.info("Début de la modification du décompte ID: {}", id);

        Decompte existingDecompte = decompteRepository.findById(id)
                .orElseThrow(() -> {
                    log.error("Décompte non trouvé avec l'ID: {}", id);
                    return new ResourceNotFoundException("Décompte non trouvé avec l'ID: " + id);
                });

        Marche marche = marcheService.findOrThrow(requestDTO.marcheId());
        Banque banqueEncaissement = banqueService.findOrThrow(requestDTO.banqueEncaissementId());

        existingDecompte.setMarche(marche);
        existingDecompte.setBanqueEncaissement(banqueEncaissement);
        existingDecompte.setDateEmission(requestDTO.dateEmission());
        existingDecompte.setMontant(requestDTO.montant());
        existingDecompte.setLibelle(requestDTO.libelle());
        existingDecompte.setObservation("Marche: " + marche.getNumero());

        Decompte updatedDecompte = decompteRepository.save(existingDecompte);

        log.info("Décompte modifié avec succès - ID: {}", id);

        return decompteMapper.toDto(updatedDecompte);
    }

    @Override
    @Transactional
    @AuditableAction(operation = AuditOperation.DELETE, entity = Decompte.class)
    public void deleteDecompte(Long id) {
        log.info("Tentative de suppression du décompte ID: {}", id);

        Decompte decompte = decompteRepository.findById(id)
                .orElseThrow(() -> {
                    log.error("Impossible de supprimer - Décompte non trouvé avec l'ID: {}", id);
                    return new ResourceNotFoundException("Décompte non trouvé avec l'ID: " + id);
                });

        if (decompte.getStatus() != Status.PREVU) {
            log.warn("Tentative de suppression d'un décompte déjà réglé — id: {}", id);
            throw new ValidationException("Le décompte id: " + id + " est déjà réglé et ne peut plus être supprimé.");
        }

        // GBAN-42 : jamais de suppression d'une opération déjà liée à une transaction de rapprochement.
        gardeLienTransaction.exigerSansTransaction(Set.of(TransactionSource.DECOMPTES), id);
        decompteRepository.deleteById(id);
        log.info("Décompte ID: {} supprimé avec succès", id);
    }

    @Override
    @Transactional(readOnly = true)
    public DecompteResponseDto findById(Long id) {
        log.debug("Recherche du décompte avec l'ID: {}", id);

        Decompte decompte = decompteRepository.findById(id)
                .orElseThrow(() -> {
                    log.error("Décompte non trouvé avec l'ID: {}", id);
                    return new ResourceNotFoundException("Décompte non trouvé avec l'ID: " + id);
                });

        return decompteMapper.toDto(decompte);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<DecompteResponseDto> findAll(DecompteSearchDto searchDTO, Pageable pageable) {
        log.info("Recherche de décomptes avec critères - marché: {}, banque: {}, statut: {}",
                searchDTO.marcheId(), searchDTO.banqueId(), searchDTO.status());

        Specification<Decompte> spec = DecompteSpec.searchByCriteria(searchDTO);
        Sort sort = resolveSort(pageable.getSort());
        Page<Decompte> decomptes = decompteRepository.findAll(spec,
                PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), sort));

        log.info("Recherche terminée - {} résultat(s) trouvé(s) sur {} élément(s) au total",
                decomptes.getNumberOfElements(), decomptes.getTotalElements());

        return decomptes.map(decompteMapper::toDto);
    }

    // ── Export PDF / Excel ────────────────────────────────────────────────────

    /** Colonnes exportables, dans l'ordre de la liste ; clés alignées sur {@code DECOMPTE_COLONNES_EXPORT} du frontend. */
    static final List<ColonneExport<Decompte>> COLONNES_EXPORT = List.of(
            ColonneExport.centre("id", "ID", 4f, d -> d.getId() != null ? String.valueOf(d.getId()) : null),
            ColonneExport.texte("marche", "Marché", 12f, d -> d.getMarche() != null ? d.getMarche().getNumero() : null),
            ColonneExport.texte("banque", "Banque d'encaissement", 12f,
                    d -> d.getBanqueEncaissement() != null ? d.getBanqueEncaissement().getNom() : null),
            ColonneExport.montant("montant", "Montant (MAD)", 10f, Decompte::getMontant),
            ColonneExport.texte("observation", "Observation", 14f, Decompte::getObservation),
            ColonneExport.date("dateEmission", "Date d'émission", 8f, Decompte::getDateEmission),
            ColonneExport.date("dateOperation", "Date d'opération", 8f, Decompte::getDateOperation),
            ColonneExport.date("dateValeur", "Date de valeur", 8f, Decompte::getDateValeur),
            ColonnesOperationMarche.statut(Decompte::getStatus));

    @Override
    @Transactional(readOnly = true)
    public byte[] exporter(DecompteSearchDto searchDTO, FormatExport format, List<String> colonnes) {
        log.info("Export {} des décomptes — critères: {}, colonnes: {}", format, searchDTO, colonnes);
        List<Decompte> decomptes = decompteRepository.findAll(
                DecompteSpec.searchByCriteria(searchDTO));
        TableauExport<Decompte> export = ColonnesOperationMarche.parMarche("État des Décomptes", "Décomptes",
                "décompte(s)", buildFilterSummary(searchDTO), decomptes, Decompte::getMarche, Decompte::getDateEmission, Decompte::getId);
        return tableauExportService.exporter(format, export, TableauExportService.selectionner(COLONNES_EXPORT, colonnes));
    }

    private List<String> buildFilterSummary(DecompteSearchDto dto) {
        List<String> lines = new ArrayList<>();
        if (dto == null) return lines;
        if (dto.marcheId() != null) {
            try {
                Marche m = marcheService.findOrThrow(dto.marcheId());
                lines.add("Marché : " + m.getNumero());
            } catch (ResourceNotFoundException ignored) {
                // Filtre obsolète (marché supprimé depuis) — ignoré silencieusement dans le résumé PDF.
            }
        }
        if (dto.banqueId() != null) {
            try {
                Banque b = banqueService.findOrThrow(dto.banqueId());
                lines.add("Banque : " + b.getNom());
            } catch (ResourceNotFoundException ignored) {
                // idem
            }
        }
        if (dto.status() != null)
            lines.add("Statut : " + (dto.status() == Status.PAYE ? "Payé" : "Prévu"));
        if (dto.dateEmissionFrom() != null || dto.dateEmissionTo() != null) {
            String from = dto.dateEmissionFrom() != null ? dto.dateEmissionFrom().format(DATE_FMT) : "…";
            String to   = dto.dateEmissionTo()   != null ? dto.dateEmissionTo().format(DATE_FMT)   : "…";
            lines.add("Date émission : " + from + " → " + to);
        }
        if (dto.dateOperationFrom() != null || dto.dateOperationTo() != null) {
            String from = dto.dateOperationFrom() != null ? dto.dateOperationFrom().format(DATE_FMT) : "…";
            String to   = dto.dateOperationTo()   != null ? dto.dateOperationTo().format(DATE_FMT)   : "…";
            lines.add("Date opération : " + from + " → " + to);
        }
        if (dto.dateValeurFrom() != null || dto.dateValeurTo() != null) {
            String from = dto.dateValeurFrom() != null ? dto.dateValeurFrom().format(DATE_FMT) : "…";
            String to   = dto.dateValeurTo()   != null ? dto.dateValeurTo().format(DATE_FMT)   : "…";
            lines.add("Date valeur : " + from + " → " + to);
        }
        if (dto.montant() != null) {
            lines.add("Montant : " + MontantFormatter.format(dto.montant()) + " MAD");
        }
        return lines;
    }

}
