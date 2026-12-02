package staport.finance.gBanque.provision.services;

import staport.finance.gBanque.reports.export.TableauExportService;
import staport.finance.gBanque.reports.export.TableauExport;
import staport.finance.gBanque.reports.export.FormatExport;
import staport.finance.gBanque.reports.export.ColonneExport;
import staport.finance.gBanque.reports.charte.Charte.Ton;
import staport.finance.gBanque.transactions.service.GardeLienTransactionService;
import java.util.Set;
import staport.finance.gBanque.transactions.enums.TransactionSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import staport.finance.gBanque.Bank.entities.Banque;
import staport.finance.gBanque.Bank.services.IBanqueService;
import staport.finance.gBanque.audit.AuditOperation;
import staport.finance.gBanque.audit.AuditableAction;
import staport.finance.gBanque.exception.customExceptions.ResourceNotFoundException;
import staport.finance.gBanque.exception.customExceptions.ValidationException;
import staport.finance.gBanque.prefinancement.enums.Status;
import staport.finance.gBanque.provision.dtos.*;
import staport.finance.gBanque.provision.entities.Provision;
import staport.finance.gBanque.provision.mappers.ProvisionMapper;
import staport.finance.gBanque.provision.repositories.ProvisionRepository;
import staport.finance.gBanque.provision.spec.ProvisionSpecification;
import staport.finance.gBanque.transactions.enums.SensOperation;
import staport.finance.gBanque.reports.utils.MontantFormatter;

import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Implémentation du service Provision.
 *
 * <p>Encapsulation des domaines (architecture.md) : la résolution de la {@link Banque} passe
 * exclusivement par {@link IBanqueService} — jamais par injection directe de
 * {@code BanqueRepository}.
 *
 * <p>Suppression bloquée si déjà PAYE (règle transversale, {@code conventions/architecture.md},
 * "Règle 5") — {@code deleteProvision} lève {@link ValidationException} dans ce cas.
 */
@Service
public class ProvisionServiceImpl implements IProvisionService {

    private static final Logger log = LoggerFactory.getLogger(ProvisionServiceImpl.class);
    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final GardeLienTransactionService gardeLienTransaction;
    private final ProvisionRepository provisionRepository;
    private final IBanqueService banqueService;
    private final ProvisionMapper provisionMapper;
    private final TableauExportService tableauExportService;

    public ProvisionServiceImpl(ProvisionRepository provisionRepository,
                                 IBanqueService banqueService,
                                 ProvisionMapper provisionMapper,
                                 TableauExportService tableauExportService,
            GardeLienTransactionService gardeLienTransaction) {
        this.gardeLienTransaction = gardeLienTransaction;
        this.provisionRepository = provisionRepository;
        this.banqueService = banqueService;
        this.provisionMapper = provisionMapper;
        this.tableauExportService = tableauExportService;
    }

    @Override
    @Transactional
    @AuditableAction(operation = AuditOperation.CREATE, entity = Provision.class)
    public ProvisionResponseDto createProvision(ProvisionRequestDto requestDto) {
        log.info("Création d'une provision - Banque ID: {}, Libellé: '{}', Montant: {}, Motif: {}, Sens: {}",
                requestDto.banqueId(), requestDto.libelle(), requestDto.montant(), requestDto.motif(), requestDto.sens());

        Banque banque = banqueService.findOrThrow(requestDto.banqueId());

        Provision provision = provisionMapper.toEntity(requestDto, banque);
        Provision saved = provisionRepository.save(provision);

        log.info("Provision créée avec succès - ID: {}, Statut: {}, Motif: {}, Sens: {}",
                saved.getId(), saved.getStatus(), saved.getMotif(), saved.getSens());
        return provisionMapper.toResponseDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public ProvisionResponseDto getById(Long id) {
        log.info("Récupération de la provision avec l'ID: {}", id);

        Provision provision = provisionRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Provision non trouvée avec l'ID: " + id));

        return provisionMapper.toResponseDto(provision);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ProvisionResponseDto> searchProvision(ProvisionSearchDto searchDto, Pageable pageable) {
        log.info("Recherche de provisions - Critères: {}, Page: {}, Taille: {}",
                searchDto, pageable.getPageNumber(), pageable.getPageSize());

        Page<ProvisionResponseDto> result = provisionRepository.findAll(
                        ProvisionSpecification.searchByCriteria(searchDto), pageable)
                .map(provisionMapper::toResponseDto);

        log.info("Recherche terminée - {} provision(s) trouvée(s) sur {} au total",
                result.getNumberOfElements(), result.getTotalElements());
        return result;
    }

    @Override
    @Transactional
    @AuditableAction(operation = AuditOperation.UPDATE, entity = Provision.class)
    public ProvisionResponseDto updateProvision(Long id, ProvisionRequestDto requestDto) {
        log.info("Mise à jour de la provision ID: {} - Nouveau libellé: '{}', Motif: {}, Sens: {}",
                id, requestDto.libelle(), requestDto.motif(), requestDto.sens());

        Provision provision = provisionRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Provision non trouvée avec l'ID: " + id));

        Banque banque = banqueService.findOrThrow(requestDto.banqueId());

        provision.setLibelle(requestDto.libelle());
        provision.setObservation(requestDto.observation());
        provision.setMontant(requestDto.montant());
        provision.setBanque(banque);
        provision.setDateEmission(requestDto.dateEmission());
        provision.setMotif(requestDto.motif());
        provision.setSens(requestDto.sens());

        Provision updated = provisionRepository.save(provision);
        log.info("Provision ID: {} mise à jour avec succès", id);
        return provisionMapper.toResponseDto(updated);
    }

    @Override
    @Transactional
    @AuditableAction(operation = AuditOperation.DELETE, entity = Provision.class)
    public void deleteProvision(Long id) {
        log.info("Suppression de la provision avec l'ID: {}", id);

        Provision provision = provisionRepository.findById(id)
                .orElseThrow(() -> {
                    log.warn("Provision non trouvée avec l'ID: {}", id);
                    return new ResourceNotFoundException("Provision non trouvée avec l'ID: " + id);
                });

        if (provision.getStatus() != Status.PREVU) {
            log.warn("Tentative de suppression d'une provision déjà réglée — id: {}", id);
            throw new ValidationException("La provision id: " + id + " est déjà réglée et ne peut plus être supprimée.");
        }

        // GBAN-42 : jamais de suppression d'une opération déjà liée à une transaction de rapprochement.
        gardeLienTransaction.exigerSansTransaction(Set.of(TransactionSource.PROVISION), id);
        provisionRepository.deleteById(id);
        log.info("Provision ID: {} supprimée avec succès", id);
    }

    // ── Export PDF / Excel ────────────────────────────────────────────────────

    /** Colonnes exportables, dans l'ordre de la liste ; clés alignées sur le catalogue du frontend. */
    static final List<ColonneExport<Provision>> COLONNES_EXPORT = List.of(
            ColonneExport.texte("libelle", "Libellé", 14f, Provision::getLibelle),
            ColonneExport.texte("banque", "Banque", 10f, x -> x.getBanque() != null ? x.getBanque().getNom() : null),
            ColonneExport.texte("motif", "Motif", 10f, x -> x.getMotif() != null ? libelleEnum(x.getMotif()) : null),
            ColonneExport.centre("sens", "Sens", 9f, x -> x.getSens() == null ? null : x.getSens() == SensOperation.ENCAISSEMENT ? "Encaissement" : "Décaissement"),
            // Un décaissement compte négativement : le total de la colonne est le solde encaissements - décaissements.
            ColonneExport.montant("montant", "Montant (MAD)", 10f,
                    x -> x.getMontant() == null ? null : x.getSens() == SensOperation.DECAISSEMENT ? x.getMontant().negate() : x.getMontant(),
                    x -> x.getSens() == SensOperation.DECAISSEMENT ? Ton.ROUGE : Ton.VERT),
            ColonneExport.date("dateEmission", "Date d'émission", 8f, Provision::getDateEmission),
            ColonneExport.date("dateOperation", "Date d'opération", 8f, Provision::getDateOperation),
            ColonneExport.date("dateValeur", "Date de valeur", 8f, Provision::getDateValeur),
            ColonneExport.texte("observation", "Observation", 12f, Provision::getObservation),
            ColonneExport.statut("statut", "Statut", 7f, x -> x.getStatus() == null ? null : x.getStatus() == Status.PAYE ? "Payée" : "Prévue",
                    x -> x.getStatus() == Status.PAYE ? Ton.VERT : Ton.ROUGE));

    /**
     * Exporte, en PDF ou en Excel, toutes les lignes correspondant aux critères de la liste (sans
     * pagination), avec les colonnes demandées ({@code null} : toutes).
     */
    @Override
    @Transactional(readOnly = true)
    public byte[] exporter(ProvisionSearchDto searchDto, FormatExport format, List<String> colonnes) {
        log.info("Export {} des provisions — critères: {}, colonnes: {}", format, searchDto, colonnes);
        List<Provision> lignes = provisionRepository.findAll(ProvisionSpecification.searchByCriteria(searchDto),
                Sort.by(Sort.Direction.DESC, "dateEmission").and(Sort.by("id")));
        TableauExport<Provision> export = new TableauExport<>("État des Provisions", "Provisions", "provision(s)",
                buildFilterSummary(searchDto), lignes);
        return tableauExportService.exporter(format, export, TableauExportService.selectionner(COLONNES_EXPORT, colonnes));
    }

    /** Libellé lisible d'une valeur d'enum — même règle de formatage que le frontend (`formatMotifLabel`). */
    private static String libelleEnum(Enum<?> value) {
        if (value == null) return "—";
        String[] mots = value.name().replace('_', ' ').toLowerCase(Locale.FRANCE).split(" ");
        StringBuilder sb = new StringBuilder();
        for (String mot : mots) {
            if (mot.isEmpty()) continue;
            if (sb.length() > 0) sb.append(' ');
            sb.append(Character.toUpperCase(mot.charAt(0))).append(mot.substring(1));
        }
        return sb.toString();
    }

    private List<String> buildFilterSummary(ProvisionSearchDto dto) {
        List<String> lines = new ArrayList<>();
        if (dto == null) return lines;

        if (dto.banqueId() != null) {
            try {
                lines.add("Banque : " + banqueService.findOrThrow(dto.banqueId()).getNom());
            } catch (ResourceNotFoundException e) {
                log.debug("Banque id={} introuvable pour le résumé de filtre export — ignorée", dto.banqueId());
            }
        }
        if (dto.libelle() != null && !dto.libelle().isBlank())
            lines.add("Libellé : " + dto.libelle());
        if (dto.montant() != null)
            lines.add("Montant : " + MontantFormatter.format(dto.montant()) + " MAD");
        if (dto.status() != null)
            lines.add("Statut : " + (dto.status() == Status.PAYE ? "Payée" : "Prévue"));
        if (dto.motif() != null)
            lines.add("Motif : " + libelleEnum(dto.motif()));
        if (dto.sens() != null)
            lines.add("Sens : " + libelleEnum(dto.sens()));
        if (dto.dateEmissionDebut() != null)
            lines.add("Date émission min : " + dto.dateEmissionDebut().format(DATE_FMT));
        if (dto.dateEmissionFin() != null)
            lines.add("Date émission max : " + dto.dateEmissionFin().format(DATE_FMT));
        if (dto.dateOperationDebut() != null)
            lines.add("Date opération min : " + dto.dateOperationDebut().format(DATE_FMT));
        if (dto.dateOperationFin() != null)
            lines.add("Date opération max : " + dto.dateOperationFin().format(DATE_FMT));
        if (dto.dateValeurDebut() != null)
            lines.add("Date valeur min : " + dto.dateValeurDebut().format(DATE_FMT));
        if (dto.dateValeurFin() != null)
            lines.add("Date valeur max : " + dto.dateValeurFin().format(DATE_FMT));

        return lines;
    }

}
