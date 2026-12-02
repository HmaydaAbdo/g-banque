package staport.finance.gBanque.impayees.service;

import staport.finance.gBanque.reports.export.TableauExportService;
import staport.finance.gBanque.reports.export.TableauExport;
import staport.finance.gBanque.reports.export.FormatExport;
import staport.finance.gBanque.reports.export.ColonneExport;
import staport.finance.gBanque.reports.charte.Charte.Ton;
import staport.finance.gBanque.transactions.service.GardeLienTransactionService;
import java.util.Set;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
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
import staport.finance.gBanque.impayees.dtos.*;
import staport.finance.gBanque.impayees.entities.Impayee;
import staport.finance.gBanque.impayees.mapper.ImpayeeMapper;
import staport.finance.gBanque.impayees.repository.ImpayeeRepository;
import staport.finance.gBanque.impayees.specs.ImpayeeSpecifications;
import staport.finance.gBanque.moyensDePaiements.virements.enums.Type;
import staport.finance.gBanque.prefinancement.enums.Status;
import staport.finance.gBanque.transactions.enums.TransactionSource;
import staport.finance.gBanque.reports.utils.MontantFormatter;

import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * Implémentation du service Impayées.
 *
 * <p>Encapsulation des domaines (architecture.md) : la résolution de la {@link Banque} passe
 * exclusivement par {@link IBanqueService} — jamais par injection directe de
 * {@code BanqueRepository}.
 */
@Service
public class ImpayeeServiceImpl implements IImpayeeService {

    private static final Logger log = LogManager.getLogger(ImpayeeServiceImpl.class);
    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final GardeLienTransactionService gardeLienTransaction;
    private final ImpayeeRepository impayeeRepository;
    private final IBanqueService banqueService;
    private final ImpayeeMapper impayeeMapper;
    private final TableauExportService tableauExportService;

    public ImpayeeServiceImpl(ImpayeeRepository impayeeRepository, IBanqueService banqueService, ImpayeeMapper impayeeMapper,
                               TableauExportService tableauExportService,
            GardeLienTransactionService gardeLienTransaction) {
        this.gardeLienTransaction = gardeLienTransaction;
        this.impayeeRepository = impayeeRepository;
        this.banqueService = banqueService;
        this.impayeeMapper = impayeeMapper;
        this.tableauExportService = tableauExportService;
    }

    @Override
    @Transactional
    @AuditableAction(operation = AuditOperation.CREATE, entity = Impayee.class)
    public ImpayeeResponseDto createImpayee(ImpayeeRequestDto requestDto) {
        log.info("Début de création d'une impayée avec les données: {}", requestDto);

        validerNumero(requestDto.motif(), requestDto.numero());

        Banque banque = banqueService.findOrThrow(requestDto.banqueId());

        Impayee impayee = impayeeMapper.toEntity(requestDto, banque);
        impayeeRepository.save(impayee);

        log.info("Impayée créée avec succès: id={}", impayee.getId());
        return impayeeMapper.toResponseDto(impayee);
    }

    @Override
    @Transactional(readOnly = true)
    public ImpayeeResponseDto getById(Long id) {
        log.info("Récupération de l'impayée id={}", id);
        Impayee impayee = impayeeRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Impayée introuvable avec l'ID: " + id));
        return impayeeMapper.toResponseDto(impayee);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ImpayeeResponseDto> searchImpayees(ImpayeeSearchDto searchDto, Pageable pageable) {
        log.info("Recherche d'impayées - Critères: {}", searchDto);
        Page<ImpayeeResponseDto> result = impayeeRepository.findAll(ImpayeeSpecifications.buildSpecification(searchDto), pageable)
                .map(impayeeMapper::toResponseDto);
        log.info("Recherche terminée: {} éléments trouvés", result.getTotalElements());
        return result;
    }

    @Override
    @Transactional
    @AuditableAction(operation = AuditOperation.UPDATE, entity = Impayee.class)
    public ImpayeeResponseDto updateImpayee(Long id, ImpayeeRequestDto requestDto) {
        log.info("Mise à jour de l'impayée id={}", id);

        validerNumero(requestDto.motif(), requestDto.numero());

        Impayee impayee = impayeeRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Impayée introuvable avec l'ID: " + id));

        Banque banque = banqueService.findOrThrow(requestDto.banqueId());

        impayee.setLibelle(requestDto.libelle());
        impayee.setMontant(requestDto.montant());
        impayee.setBanque(banque);
        impayee.setMotif(requestDto.motif());
        impayee.setNumero(requestDto.numero());
        impayee.setDateEmission(requestDto.dateEmission());
        impayee.setObservation(requestDto.observation());

        impayeeRepository.save(impayee);
        log.info("Impayée mise à jour avec succès: id={}", id);
        return impayeeMapper.toResponseDto(impayee);
    }

    @Override
    @Transactional
    @AuditableAction(operation = AuditOperation.DELETE, entity = Impayee.class)
    public void deleteImpayee(Long id) {
        log.info("Suppression de l'impayée id={}", id);

        Impayee impayee = impayeeRepository.findById(id).orElseThrow(() -> {
            log.warn("Impayée introuvable — id={}", id);
            return new ResourceNotFoundException("Impayée introuvable avec l'ID: " + id);
        });

        if (impayee.getStatus() != Status.PREVU) {
            log.warn("Tentative de suppression d'une impayée déjà réglée — id={}", id);
            throw new ValidationException("L'impayée id: " + id + " est déjà réglée et ne peut plus être supprimée.");
        }

        // GBAN-42 : jamais de suppression d'une opération déjà liée à une transaction de rapprochement.
        gardeLienTransaction.exigerSansTransaction(Set.of(TransactionSource.IMPAYEE), id);
        impayeeRepository.deleteById(id);
        log.info("Impayée supprimée avec succès: id={}", id);
    }

    /**
     * Le numéro du moyen de paiement d'origine (numéro de chèque ou de LCN) est obligatoire
     * lorsque le motif de l'impayée est CHEQUE ou l'une des trois variantes LCN sélectionnables
     * à l'écran (LCN_ENCAISSEMENT, LCN_DECAISSEMENT, LCN_ESCOMPTE) — optionnel pour tous les
     * autres motifs. Le motif générique {@code LCN} n'est volontairement pas inclus ici : il
     * n'est pas proposé par le formulaire Impayée (seules les 3 variantes le sont).
     * Pas exprimable via une seule annotation Bean Validation sur le DTO (dépend d'un autre
     * champ), donc vérifié manuellement ici, appelé à la création et à la modification.
     */
    private static final java.util.Set<TransactionSource> MOTIFS_NUMERO_OBLIGATOIRE = java.util.EnumSet.of(
            TransactionSource.CHEQUE,
            TransactionSource.LCN_ENCAISSEMENT,
            TransactionSource.LCN_DECAISSEMENT,
            TransactionSource.LCN_ESCOMPTE
    );

    private void validerNumero(TransactionSource motif, String numero) {
        if (MOTIFS_NUMERO_OBLIGATOIRE.contains(motif) && (numero == null || numero.isBlank())) {
            log.warn("Numéro manquant pour une impayée de motif {} — création/modification refusée", motif);
            throw new ValidationException(
                    "Le numéro est obligatoire lorsque le motif est " + motif + ".");
        }
    }

    // ── Export PDF / Excel ────────────────────────────────────────────────────

    /** Colonnes exportables, dans l'ordre de la liste ; clés alignées sur le catalogue du frontend. */
    static final List<ColonneExport<Impayee>> COLONNES_EXPORT = List.of(
            ColonneExport.texte("libelle", "Libellé", 14f, Impayee::getLibelle),
            ColonneExport.texte("banque", "Banque", 10f, x -> x.getBanque() != null ? x.getBanque().getNom() : null),
            ColonneExport.texte("motif", "Motif", 10f, x -> x.getMotif() != null ? x.getMotif().name() : null),
            ColonneExport.texte("numero", "Numéro", 9f, Impayee::getNumero),
            ColonneExport.centre("type", "Type", 9f, x -> x.getType() == null ? null : x.getType() == Type.ENCAISSEMENT ? "Encaissement" : "Décaissement"),
            ColonneExport.montant("montant", "Montant (MAD)", 10f, Impayee::getMontant,
                    x -> x.getType() == null ? Ton.NOIR : x.getType() == Type.ENCAISSEMENT ? Ton.VERT : Ton.ROUGE),
            ColonneExport.date("dateEmission", "Date d'émission", 8f, Impayee::getDateEmission),
            ColonneExport.date("dateOperation", "Date d'opération", 8f, Impayee::getDateOperation),
            ColonneExport.date("dateValeur", "Date de valeur", 8f, Impayee::getDateValeur),
            ColonneExport.texte("observation", "Observation", 12f, Impayee::getObservation),
            ColonneExport.statut("statut", "Statut", 7f, x -> x.getStatus() == null ? null : x.getStatus() == Status.PAYE ? "Payée" : "Prévue",
                    x -> x.getStatus() == Status.PAYE ? Ton.VERT : Ton.ROUGE));

    /**
     * Exporte, en PDF ou en Excel, toutes les lignes correspondant aux critères de la liste (sans
     * pagination), avec les colonnes demandées ({@code null} : toutes).
     */
    @Override
    @Transactional(readOnly = true)
    public byte[] exporter(ImpayeeSearchDto searchDto, FormatExport format, List<String> colonnes) {
        log.info("Export {} des impayées — critères: {}, colonnes: {}", format, searchDto, colonnes);
        List<Impayee> lignes = impayeeRepository.findAll(ImpayeeSpecifications.buildSpecification(searchDto),
                Sort.by(Sort.Direction.DESC, "dateEmission").and(Sort.by("id")));
        TableauExport<Impayee> export = new TableauExport<>("État des Impayées", "Impayées", "impayée(s)",
                buildFilterSummary(searchDto), lignes);
        return tableauExportService.exporter(format, export, TableauExportService.selectionner(COLONNES_EXPORT, colonnes));
    }

    private String libelleType(Type type) {
        return type == Type.ENCAISSEMENT ? "Encaissements" : "Décaissements";
    }

    private List<String> buildFilterSummary(ImpayeeSearchDto dto) {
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
        if (dto.motif() != null)
            lines.add("Motif : " + dto.motif());
        if (dto.numero() != null && !dto.numero().isBlank())
            lines.add("Numéro : " + dto.numero());
        if (dto.type() != null)
            lines.add("Type : " + libelleType(dto.type()));
        if (dto.montant() != null)
            lines.add("Montant : " + MontantFormatter.format(dto.montant()) + " MAD");
        if (dto.status() != null)
            lines.add("Statut : " + (dto.status() == Status.PAYE ? "Payée" : "Prévue"));
        if (dto.dateEmissionDebut() != null)
            lines.add("Date d'émission min : " + dto.dateEmissionDebut().format(DATE_FMT));
        if (dto.dateEmissionFin() != null)
            lines.add("Date d'émission max : " + dto.dateEmissionFin().format(DATE_FMT));
        if (dto.dateOperationDebut() != null)
            lines.add("Date d'opération min : " + dto.dateOperationDebut().format(DATE_FMT));
        if (dto.dateOperationFin() != null)
            lines.add("Date d'opération max : " + dto.dateOperationFin().format(DATE_FMT));
        if (dto.dateValeurDebut() != null)
            lines.add("Date de valeur min : " + dto.dateValeurDebut().format(DATE_FMT));
        if (dto.dateValeurFin() != null)
            lines.add("Date de valeur max : " + dto.dateValeurFin().format(DATE_FMT));

        return lines;
    }
}
