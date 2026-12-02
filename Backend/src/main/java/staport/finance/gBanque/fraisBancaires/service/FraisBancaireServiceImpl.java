package staport.finance.gBanque.fraisBancaires.service;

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
import staport.finance.gBanque.fraisBancaires.dtos.FraisBancaireRequestDto;
import staport.finance.gBanque.fraisBancaires.dtos.FraisBancaireResponseDto;
import staport.finance.gBanque.fraisBancaires.dtos.FraisBancaireSearchDto;
import staport.finance.gBanque.fraisBancaires.entities.FraisBancaire;
import staport.finance.gBanque.fraisBancaires.mapper.FraisBancaireMapper;
import staport.finance.gBanque.fraisBancaires.repositories.FraisBancaireRepository;
import staport.finance.gBanque.fraisBancaires.spec.FraisBancaireSpecification;
import staport.finance.gBanque.prefinancement.enums.Status;
import staport.finance.gBanque.reports.utils.MontantFormatter;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Implémentation du service Frais bancaires.
 *
 * <p>Encapsulation des domaines (architecture.md) : la résolution de la {@link Banque} passe
 * exclusivement par {@link IBanqueService} — jamais par injection directe de
 * {@code BanqueRepository}.
 *
 * <p>Renommé depuis {@code FraisBancaireService} (sweep de conformité) pour respecter la
 * convention {@code IXxxService}/{@code XxxServiceImpl} appliquée à tous les modules déjà
 * sweepés — le contrôleur injectait auparavant la classe concrète directement.
 */
@Service
public class FraisBancaireServiceImpl implements IFraisBancaireService {

    private static final Logger log = LoggerFactory.getLogger(FraisBancaireServiceImpl.class);
    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private final GardeLienTransactionService gardeLienTransaction;
    private final FraisBancaireRepository fraisBancaireRepository;
    private final IBanqueService banqueService;
    private final FraisBancaireMapper fraisBancaireMapper;
    private final TableauExportService tableauExportService;

    public FraisBancaireServiceImpl(FraisBancaireRepository fraisBancaireRepository,
                                     IBanqueService banqueService,
                                     FraisBancaireMapper fraisBancaireMapper,
                                     TableauExportService tableauExportService,
            GardeLienTransactionService gardeLienTransaction) {
        this.gardeLienTransaction = gardeLienTransaction;
        this.fraisBancaireRepository = fraisBancaireRepository;
        this.banqueService = banqueService;
        this.fraisBancaireMapper = fraisBancaireMapper;
        this.tableauExportService = tableauExportService;
    }

    @Override
    @Transactional(readOnly = true)
    public boolean existsChargeFixeGeneree(Long banqueId, String libelle, LocalDate debut, LocalDate fin) {
        return fraisBancaireRepository.existsByBanqueIdAndLibelleAndDateEmissionBetween(banqueId, libelle, debut, fin);
    }

    @Override
    @Transactional
    @AuditableAction(operation = AuditOperation.CREATE, entity = FraisBancaire.class)
    public FraisBancaireResponseDto createFraisBancaire(FraisBancaireRequestDto requestDto) {
        log.info("Création d'un frais bancaire - Banque ID: {}, Libellé: '{}'", requestDto.banqueId(), requestDto.libelle());

        Banque banque = banqueService.findOrThrow(requestDto.banqueId());
        FraisBancaire fraisBancaire = fraisBancaireMapper.toEntity(requestDto, banque);
        FraisBancaire saved = fraisBancaireRepository.save(fraisBancaire);

        log.info("Frais bancaire créé avec succès - ID: {}", saved.getId());
        return fraisBancaireMapper.toResponseDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public FraisBancaireResponseDto getById(Long id) {
        log.info("Récupération du frais bancaire avec l'ID: {}", id);

        FraisBancaire fraisBancaire = fraisBancaireRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Frais bancaire non trouvé avec l'ID: " + id));

        return fraisBancaireMapper.toResponseDto(fraisBancaire);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<FraisBancaireResponseDto> searchFraisBancaire(FraisBancaireSearchDto searchDto, Pageable pageable) {
        log.info("Recherche de frais bancaires - Critères: {}", searchDto);

        Page<FraisBancaireResponseDto> result = fraisBancaireRepository.findAll(
                        FraisBancaireSpecification.searchByCriteria(searchDto), pageable)
                .map(fraisBancaireMapper::toResponseDto);

        log.info("Recherche terminée - {} frais bancaire(s) trouvé(s) sur {} au total",
                result.getNumberOfElements(), result.getTotalElements());
        return result;
    }

    // ── Export PDF / Excel ────────────────────────────────────────────────────

    /** Colonnes exportables, dans l'ordre de la liste ; clés alignées sur le catalogue du frontend. */
    static final List<ColonneExport<FraisBancaireResponseDto>> COLONNES_EXPORT = List.of(
            ColonneExport.texte("libelle", "Libellé", 14f, FraisBancaireResponseDto::libelle),
            ColonneExport.texte("banque", "Banque", 10f, FraisBancaireResponseDto::banqueNom),
            ColonneExport.montant("montant", "Montant (MAD)", 10f, FraisBancaireResponseDto::montant, x -> Ton.ROUGE),
            ColonneExport.date("dateEmission", "Date d'émission", 8f, FraisBancaireResponseDto::dateEmission),
            ColonneExport.date("dateOperation", "Date d'opération", 8f, FraisBancaireResponseDto::dateOperation),
            ColonneExport.date("dateValeur", "Date de valeur", 8f, FraisBancaireResponseDto::dateValeur),
            ColonneExport.texte("observation", "Observation", 12f, FraisBancaireResponseDto::observation),
            ColonneExport.statut("statut", "Statut", 7f, x -> x.status() == null ? null : x.status() == Status.PAYE ? "Payé" : "Prévu",
                    x -> x.status() == Status.PAYE ? Ton.VERT : Ton.ROUGE));

    /**
     * Exporte, en PDF ou en Excel, toutes les lignes correspondant aux critères de la liste (sans
     * pagination), avec les colonnes demandées ({@code null} : toutes).
     */
    @Override
    @Transactional(readOnly = true)
    public byte[] exporter(FraisBancaireSearchDto searchDto, FormatExport format, List<String> colonnes) {
        log.info("Export {} des frais bancaires — critères: {}, colonnes: {}", format, searchDto, colonnes);
        List<FraisBancaireResponseDto> lignes = fraisBancaireRepository.findAll(
                        FraisBancaireSpecification.searchByCriteria(searchDto),
                        Sort.by(Sort.Direction.DESC, "dateEmission").and(Sort.by("id"))).stream()
                .map(fraisBancaireMapper::toResponseDto)
                .toList();
        TableauExport<FraisBancaireResponseDto> export = new TableauExport<>("État des Frais bancaires", "Frais bancaires",
                "frais bancaire(s)", buildFilterSummary(searchDto), lignes);
        return tableauExportService.exporter(format, export, TableauExportService.selectionner(COLONNES_EXPORT, colonnes));
    }

    @Override
    @Transactional
    @AuditableAction(operation = AuditOperation.UPDATE, entity = FraisBancaire.class)
    public FraisBancaireResponseDto updateFraisBancaire(Long id, FraisBancaireRequestDto requestDto) {
        log.info("Mise à jour du frais bancaire ID: {}", id);

        FraisBancaire fraisBancaire = fraisBancaireRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Frais bancaire non trouvé avec l'ID: " + id));

        Banque banque = banqueService.findOrThrow(requestDto.banqueId());

        fraisBancaire.setLibelle(requestDto.libelle());
        fraisBancaire.setObservation(requestDto.observation());
        fraisBancaire.setMontant(requestDto.montant());
        fraisBancaire.setBanque(banque);
        fraisBancaire.setDateEmission(requestDto.dateEmission());

        FraisBancaire updated = fraisBancaireRepository.save(fraisBancaire);
        log.info("Frais bancaire ID: {} mis à jour avec succès", id);
        return fraisBancaireMapper.toResponseDto(updated);
    }

    @Override
    @Transactional
    @AuditableAction(operation = AuditOperation.DELETE, entity = FraisBancaire.class)
    public void deleteFraisBancaire(Long id) {
        log.info("Suppression du frais bancaire avec l'ID: {}", id);

        FraisBancaire fraisBancaire = fraisBancaireRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Frais bancaire non trouvé avec l'ID: " + id));

        if (fraisBancaire.getStatus() != Status.PREVU) {
            log.warn("Tentative de suppression d'un frais bancaire déjà réglé — id: {}", id);
            throw new ValidationException("Le frais bancaire id: " + id + " est déjà réglé et ne peut plus être supprimé.");
        }

        // GBAN-42 : jamais de suppression d'une opération déjà liée à une transaction de rapprochement.
        gardeLienTransaction.exigerSansTransaction(Set.of(TransactionSource.FRAIS_BANCAIRE), id);
        fraisBancaireRepository.deleteById(id);
        log.info("Frais bancaire ID: {} supprimé avec succès", id);
    }

    private List<String> buildFilterSummary(FraisBancaireSearchDto dto) {
        List<String> lines = new ArrayList<>();
        if (dto == null) return lines;

        if (dto.libelle() != null && !dto.libelle().isBlank()) {
            lines.add("Libellé : " + dto.libelle());
        }
        if (dto.banqueId() != null) {
            try {
                lines.add("Banque : " + banqueService.findOrThrow(dto.banqueId()).getNom());
            } catch (ResourceNotFoundException e) {
                log.debug("Banque id={} introuvable pour le résumé de filtre export — ignorée", dto.banqueId());
            }
        }
        if (dto.status() != null) {
            lines.add("Statut : " + dto.status().name());
        }
        if (dto.montant() != null) {
            lines.add("Montant : " + MontantFormatter.format(dto.montant()));
        }
        if (dto.dateEmissionDebut() != null) {
            lines.add("Date émission min : " + dto.dateEmissionDebut().format(DATE_FMT));
        }
        if (dto.dateEmissionFin() != null) {
            lines.add("Date émission max : " + dto.dateEmissionFin().format(DATE_FMT));
        }
        if (dto.dateOperationDebut() != null) {
            lines.add("Date opération min : " + dto.dateOperationDebut().format(DATE_FMT));
        }
        if (dto.dateOperationFin() != null) {
            lines.add("Date opération max : " + dto.dateOperationFin().format(DATE_FMT));
        }
        if (dto.dateValeurDebut() != null) {
            lines.add("Date valeur min : " + dto.dateValeurDebut().format(DATE_FMT));
        }
        if (dto.dateValeurFin() != null) {
            lines.add("Date valeur max : " + dto.dateValeurFin().format(DATE_FMT));
        }
        return lines;
    }

}
