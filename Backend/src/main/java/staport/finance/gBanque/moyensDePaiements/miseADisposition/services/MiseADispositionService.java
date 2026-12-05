package staport.finance.gBanque.moyensDePaiements.miseADisposition.services;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import staport.finance.gBanque.exception.customExceptions.ResourceNotFoundException;
import staport.finance.gBanque.moyensDePaiements.miseADisposition.dtos.*;
import staport.finance.gBanque.moyensDePaiements.miseADisposition.entities.MiseADisposition;
import staport.finance.gBanque.moyensDePaiements.miseADisposition.mapper.MiseADispositionMapper;
import staport.finance.gBanque.moyensDePaiements.miseADisposition.metrics.MiseADispositionMetrics;
import staport.finance.gBanque.moyensDePaiements.miseADisposition.repositories.MiseADispositionRepository;
import staport.finance.gBanque.moyensDePaiements.miseADisposition.specs.MiseADispositionSpec;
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
 * Service métier du module Mise à Disposition.
 *
 * <p>Façade publique du domaine {@code miseADisposition} (architecture.md — Encapsulation des
 * domaines) : les autres modules doivent passer par ce service, jamais par
 * {@code MiseADispositionRepository} directement.
 */
@Service
public class MiseADispositionService {

    private static final Logger log = LoggerFactory.getLogger(MiseADispositionService.class);
    private final MiseADispositionRepository miseADispositionRepository;
    private final MiseADispositionMapper miseADispositionMapper;
    private final MiseADispositionMetrics miseADispositionMetrics;
    private final TableauExportService tableauExportService;

    public MiseADispositionService(MiseADispositionRepository miseADispositionRepository,
                                    MiseADispositionMapper miseADispositionMapper, MiseADispositionMetrics miseADispositionMetrics,
                                    TableauExportService tableauExportService) {
        this.miseADispositionRepository = miseADispositionRepository;
        this.miseADispositionMapper = miseADispositionMapper;
        this.miseADispositionMetrics = miseADispositionMetrics;
        this.tableauExportService = tableauExportService;
    }

    @Transactional(readOnly = true)
    public MiseADispositionResponseDto getMiseAdispositionById(Long id) {
        log.debug("Récupération de la mise à disposition avec l'ID={}", id);
        return toDto(trouverOuLeverException(id));
    }

    @Transactional(readOnly = true)
    public Page<MiseADispositionResponseDto> getDecaissementForMiseAdisposition(MiseADispositionSearchDto searchDto, Pageable pageable) {
        log.debug("Recherche des mises à disposition de décaissement avec les filtres={} et pagination={}", searchDto, pageable);

        Specification<MiseADisposition> spec = MiseADispositionSpec.bySearchDto(searchDto)
                .and(MiseADispositionSpec.hasType(Type.DECAISSEMENT));
        Page<MiseADisposition> miseADispositionPage = miseADispositionRepository.findAll(spec, stablePageable(pageable));

        log.debug("{} mise(s) à disposition de décaissement trouvée(s)", miseADispositionPage.getTotalElements());
        return miseADispositionPage.map(this::toDto);
    }

    // ── Export PDF / Excel ────────────────────────────────────────────────────

    /** Colonnes exportables, dans l'ordre de la liste ; clés alignées sur {@code MAD_COLONNES_EXPORT} du frontend. */
    static final List<ColonneExport<MiseADisposition>> COLONNES_EXPORT = List.of(
            ColonneExport.texte("numero", "N° MAD", 9f, MiseADisposition::getNumero),
            ColonneExport.date("dateEmission", "Date d'émission", 8f, MiseADisposition::getDateEmission),
            ColonneExport.date("dateOperation", "Date d'opération", 8f, MiseADisposition::getDateOperation),
            ColonneExport.date("dateValeur", "Date de valeur", 8f, MiseADisposition::getDateValeur),
            ColonneExport.texte("beneficiaire", "Bénéficiaire", 11f, MiseADisposition::getBeneficiaire),
            ColonneExport.texte("cinBeneficiaire", "CIN bénéficiaire", 8f, MiseADisposition::getCinBeneficiaire),
            ColonnesMoyenPaiement.montant(MiseADisposition::getMontant, MiseADisposition::getType),
            ColonneExport.texte("banque", "Banque", 10f, m -> m.getBanque() != null ? m.getBanque().getNom() : null),
            ColonneExport.texte("libelle", "Libellé", 11f, MiseADisposition::getBeneficiaire),
            ColonneExport.texte("observation", "Observation", 9f, MiseADispositionService::observation),
            ColonnesMoyenPaiement.statut(MiseADisposition::getStatut));

    /** Exporte toutes les mises à disposition filtrées (sans pagination), avec les colonnes demandées ({@code null} : toutes). */
    @Transactional(readOnly = true)
    public byte[] exportDecaissements(MiseADispositionSearchDto searchDto, FormatExport format, List<String> colonnes) {
        log.info("Export {} des mises à disposition — critères: {}, colonnes: {}", format, searchDto, colonnes);
        Specification<MiseADisposition> spec = MiseADispositionSpec.bySearchDto(searchDto)
                .and(MiseADispositionSpec.hasType(Type.DECAISSEMENT));
        List<MiseADisposition> mads = miseADispositionRepository.findAll(spec,
                Sort.by("dateEmission", "id"));
        TableauExport<MiseADisposition> export = ColonnesMoyenPaiement.parBanque("État des Mises à Disposition de Décaissement",
                "Mises à disposition", "mise(s) à disposition", filtres(searchDto), mads,
                ligne -> ligne.getBanque() != null ? ligne.getBanque().getNom() : null);
        return tableauExportService.exporter(format, export, TableauExportService.selectionner(COLONNES_EXPORT, colonnes));
    }

    private List<String> filtres(MiseADispositionSearchDto dto) {
        List<String> lignes = new ArrayList<>();
        ColonnesMoyenPaiement.texte(lignes, "N° MAD", dto.numero());
        ColonnesMoyenPaiement.texte(lignes, "Banque", dto.banqueName());
        ColonnesMoyenPaiement.texte(lignes, "Bénéficiaire", dto.beneficiaire());
        ColonnesMoyenPaiement.texte(lignes, "CIN bénéficiaire", dto.cinBeneficiaire());
        ColonnesMoyenPaiement.texte(lignes, "Émetteur", dto.emetteur());
        ColonnesMoyenPaiement.texte(lignes, "Statut", ColonnesMoyenPaiement.libelle(dto.statut()));
        ColonnesMoyenPaiement.plage(lignes, "Date émission", dto.dateEmissionFrom(), dto.dateEmissionTo());
        ColonnesMoyenPaiement.plage(lignes, "Date opération", dto.dateOperationFrom(), dto.dateOperationTo());
        ColonnesMoyenPaiement.plage(lignes, "Date valeur", dto.dateValeurFrom(), dto.dateValeurTo());
        return lignes;
    }

    // ── Helpers internes ──────────────────────────────────────────────────────

    private MiseADisposition trouverOuLeverException(Long id) {
        return miseADispositionRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Mise à disposition with id " + id + " not found."));
    }

    private Pageable stablePageable(Pageable pageable) {
        return pageable.getSort().isSorted()
                ? pageable
                : PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), Sort.by(Sort.Direction.ASC, "id"));
    }

    /**
     * Mappe l'entité vers le DTO puis applique les champs d'affichage calculés (règle métier
     * propre au service — jamais dans le Mapper, cf. architecture.md) : observation (" MAD " +
     * numéro) et libellé (bénéficiaire) — comportement identique à l'ancien mapper statique.
     */
    private MiseADispositionResponseDto toDto(MiseADisposition miseADisposition) {
        MiseADispositionResponseDto dto = miseADispositionMapper.toDto(miseADisposition);
        dto.setObservation(observation(miseADisposition));
        dto.setLibelle(miseADisposition.getBeneficiaire());
        return dto;
    }

    private static String observation(MiseADisposition miseADisposition) {
        return " MAD " + miseADisposition.getNumero();
    }
}
