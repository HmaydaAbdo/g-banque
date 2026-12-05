package staport.finance.gBanque.moyensDePaiements.recap.services;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import staport.finance.gBanque.moyensDePaiements.recap.dtos.request.RecapMoyenPaiementSearchDto;
import staport.finance.gBanque.moyensDePaiements.recap.dtos.response.AgregatedRecapMoyenPaiementDto;
import staport.finance.gBanque.moyensDePaiements.recap.dtos.response.RecapMoyenPaiementItem;
import staport.finance.gBanque.moyensDePaiements.recap.entities.RecapMoyenPaiementView;
import staport.finance.gBanque.moyensDePaiements.recap.mappers.RecapMoyenPaiementMapper;
import staport.finance.gBanque.moyensDePaiements.recap.repositories.RecapMoyenPaiementRepository;
import staport.finance.gBanque.moyensDePaiements.recap.services.interfaces.IRecapMoyenPaiementService;
import staport.finance.gBanque.moyensDePaiements.recap.specs.RecapMoyenPaiementSpecification;
import staport.finance.gBanque.moyensDePaiements.virements.enums.Type;
import staport.finance.gBanque.Bank.services.IBanqueService;
import staport.finance.gBanque.exception.customExceptions.ResourceNotFoundException;
import staport.finance.gBanque.moyensDePaiements.export.ColonnesMoyenPaiement;
import staport.finance.gBanque.reports.export.ColonneExport;
import staport.finance.gBanque.reports.export.FormatExport;
import staport.finance.gBanque.reports.export.TableauExport;
import staport.finance.gBanque.reports.export.TableauExportService;
import staport.finance.gBanque.transactions.enums.TransactionSource;
import staport.finance.gBanque.reports.utils.MontantFormatter;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Vue consolidée Recap Encaissement / Recap Décaissement des moyens de paiement (Chèques, LCN,
 * Virements nationaux, Virements internationaux, Mises à disposition), tous statuts confondus,
 * toutes banques confondues avec filtre banque.
 *
 * <p>Interroge {@link RecapMoyenPaiementRepository}, adossé à la vue SQL
 * {@code v_recap_moyens_paiement} — pagination, tri et agrégation réels en base, même pattern que
 * {@code RecapitulatifServiceImpl} (module États des encours / Récapitulatif).</p>
 */
@Service
@Transactional(readOnly = true)
public class RecapMoyenPaiementServiceImpl implements IRecapMoyenPaiementService {

    private static final Logger log = LoggerFactory.getLogger(RecapMoyenPaiementServiceImpl.class);

    private static final Map<TransactionSource, String> SOURCE_LABELS = Map.of(
            TransactionSource.CHEQUE, "Chèque",
            TransactionSource.LCN_ENCAISSEMENT, "LCN Encaissement",
            TransactionSource.LCN_DECAISSEMENT, "LCN Décaissement",
            TransactionSource.LCN_ESCOMPTE, "LCN Escompte",
            TransactionSource.Virement, "Virement",
            TransactionSource.MiseADisposition, "Mise à disposition",
            TransactionSource.VIREMENT_INTERNATIONAL, "Virement international"
    );

    private final RecapMoyenPaiementRepository repository;
    private final RecapMoyenPaiementMapper mapper;
    private final TableauExportService tableauExportService;
    private final IBanqueService banqueService;

    public RecapMoyenPaiementServiceImpl(
            RecapMoyenPaiementRepository repository,
            RecapMoyenPaiementMapper mapper,
            TableauExportService tableauExportService,
            IBanqueService banqueService) {
        this.repository = repository;
        this.mapper = mapper;
        this.tableauExportService = tableauExportService;
        this.banqueService = banqueService;
    }

    @Override
    public AgregatedRecapMoyenPaiementDto getEncaissements(Pageable pageable, RecapMoyenPaiementSearchDto searchDto) {
        return buildAgregatedRecap(pageable, searchDto, Type.ENCAISSEMENT);
    }

    @Override
    public AgregatedRecapMoyenPaiementDto getDecaissements(Pageable pageable, RecapMoyenPaiementSearchDto searchDto) {
        return buildAgregatedRecap(pageable, searchDto, Type.DECAISSEMENT);
    }

    private AgregatedRecapMoyenPaiementDto buildAgregatedRecap(
            Pageable pageable, RecapMoyenPaiementSearchDto searchDto, Type type) {

        Specification<RecapMoyenPaiementView> spec = RecapMoyenPaiementSpecification.searchByCriteria(searchDto, type);

        Page<RecapMoyenPaiementItem> page = repository.findAll(spec, pageable).map(mapper::toDto);
        BigDecimal total = repository.sumMontant(spec);

        return new AgregatedRecapMoyenPaiementDto(total, page);
    }

    /**
     * Colonnes exportables, dans l'ordre de la liste ; clés alignées sur {@code RECAP_MOYENS_PAIEMENT_COLONNES_EXPORT}
     * du frontend. La colonne « tiers » est l'émetteur à l'encaissement et le bénéficiaire au décaissement.
     */
    static List<ColonneExport<RecapMoyenPaiementItem>> colonnesExport(Type type) {
        return List.of(
                ColonneExport.texte("source", "Moyen de paiement", 10f,
                        it -> it.source() != null ? SOURCE_LABELS.getOrDefault(it.source(), it.source().name()) : null),
                ColonneExport.texte("banque", "Banque", 10f, RecapMoyenPaiementItem::banqueNom),
                ColonneExport.centre("numero", "Numéro", 8f, RecapMoyenPaiementItem::numero),
                type == Type.ENCAISSEMENT
                        ? ColonneExport.texte("tiers", "Émetteur", 11f, RecapMoyenPaiementItem::emetteur)
                        : ColonneExport.texte("tiers", "Bénéficiaire", 11f, RecapMoyenPaiementItem::beneficiaire),
                ColonnesMoyenPaiement.montant(RecapMoyenPaiementItem::montant, l -> type),
                ColonneExport.date("dateEmission", "Date d'émission", 8f, RecapMoyenPaiementItem::dateEmission),
                ColonneExport.date("dateOperation", "Date d'opération", 8f, RecapMoyenPaiementItem::dateOperation),
                ColonneExport.date("dateValeur", "Date de valeur", 8f, RecapMoyenPaiementItem::dateValeur),
                ColonneExport.date("dateEcheance", "Date d'échéance", 8f, RecapMoyenPaiementItem::dateEcheance),
                ColonnesMoyenPaiement.statut(RecapMoyenPaiementItem::statut),
                ColonneExport.texte("libelle", "Libellé", 12f, RecapMoyenPaiementItem::libelle));
    }

    @Override
    public byte[] exportEncaissements(RecapMoyenPaiementSearchDto searchDto, FormatExport format, List<String> colonnes) {
        return exporter(searchDto, Type.ENCAISSEMENT, "Recap Encaissement — Moyens de Paiement", "Recap encaissement", format, colonnes);
    }

    @Override
    public byte[] exportDecaissements(RecapMoyenPaiementSearchDto searchDto, FormatExport format, List<String> colonnes) {
        return exporter(searchDto, Type.DECAISSEMENT, "Recap Décaissement — Moyens de Paiement", "Recap décaissement", format, colonnes);
    }

    private byte[] exporter(RecapMoyenPaiementSearchDto searchDto, Type type, String titre, String feuille,
                            FormatExport format, List<String> colonnes) {
        log.info("Export {} « {} » — critères: {}, colonnes: {}", format, titre, searchDto, colonnes);
        Specification<RecapMoyenPaiementView> spec = RecapMoyenPaiementSpecification.searchByCriteria(searchDto, type);
        List<RecapMoyenPaiementItem> items = repository.findAll(spec, Sort.by("dateEmission", "id.sourceType", "id.entityId")).stream()
                .map(mapper::toDto)
                .toList();
        TableauExport<RecapMoyenPaiementItem> export = ColonnesMoyenPaiement.parBanque(titre, feuille, "ligne(s)",
                filtres(searchDto), items, RecapMoyenPaiementItem::banqueNom);
        return tableauExportService.exporter(format, export, TableauExportService.selectionner(colonnesExport(type), colonnes));
    }

    private List<String> filtres(RecapMoyenPaiementSearchDto dto) {
        List<String> lignes = new ArrayList<>();
        if (dto == null) {
            return lignes;
        }
        if (dto.banqueId() != null) {
            try {
                lignes.add("Banque : " + banqueService.findOrThrow(dto.banqueId()).getNom());
            } catch (ResourceNotFoundException ignored) {
                // Filtre obsolète (banque supprimée depuis) — ignoré dans le rappel des filtres.
            }
        }
        if (dto.sources() != null && !dto.sources().isEmpty()) {
            lignes.add("Moyens de paiement : " + dto.sources().stream()
                    .map(src -> SOURCE_LABELS.getOrDefault(src, src.name())).collect(Collectors.joining(", ")));
        }
        if (dto.statuts() != null && !dto.statuts().isEmpty()) {
            lignes.add("Statuts : " + dto.statuts().stream()
                    .map(ColonnesMoyenPaiement::libelle).collect(Collectors.joining(", ")));
        }
        ColonnesMoyenPaiement.texte(lignes, "Libellé", dto.libelle());
        ColonnesMoyenPaiement.texte(lignes, "Numéro", dto.numero());
        if (dto.montant() != null) {
            lignes.add("Montant : " + MontantFormatter.format(dto.montant()) + " MAD");
        }
        ColonnesMoyenPaiement.plage(lignes, "Date émission", dto.dateEmissionFrom(), dto.dateEmissionTo());
        ColonnesMoyenPaiement.plage(lignes, "Date opération", dto.dateOperationFrom(), dto.dateOperationTo());
        ColonnesMoyenPaiement.plage(lignes, "Date valeur", dto.dateValeurFrom(), dto.dateValeurTo());
        return lignes;
    }
}
