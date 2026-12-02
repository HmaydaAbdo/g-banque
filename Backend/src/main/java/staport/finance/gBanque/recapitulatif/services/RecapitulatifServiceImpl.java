package staport.finance.gBanque.recapitulatif.services;

import staport.finance.gBanque.reports.charte.Charte.Ton;

import staport.finance.gBanque.reports.export.ColonneExport;
import staport.finance.gBanque.reports.export.FormatExport;
import staport.finance.gBanque.reports.export.TableauExport;
import staport.finance.gBanque.reports.export.TableauExportService;
import staport.finance.gBanque.transactions.enums.TransactionSource;
import staport.finance.gBanque.validation.services.cumul.DepassementRemboursementService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import staport.finance.gBanque.Bank.dtos.response.BanqueResponse;
import staport.finance.gBanque.Bank.services.IBanqueService;
import staport.finance.gBanque.moyensDePaiements.virements.enums.Type;
import staport.finance.gBanque.recapitulatif.dtos.request.RecapitulatifSearchDto;
import staport.finance.gBanque.recapitulatif.dtos.response.*;
import staport.finance.gBanque.recapitulatif.enums.PeriodeRecap;
import staport.finance.gBanque.recapitulatif.entities.RecapitulatifEncoursView;
import staport.finance.gBanque.recapitulatif.mappers.RecapitulatifEncoursMapper;
import staport.finance.gBanque.recapitulatif.repositories.RecapitulatifEncoursRepository;
import staport.finance.gBanque.recapitulatif.services.interfaces.IRecapitulatifService;
import staport.finance.gBanque.recapitulatif.specs.RecapitulatifEncoursSpecification;
import staport.finance.gBanque.transactions.enums.SensOperation;
import staport.finance.gBanque.reports.utils.MontantFormatter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Service pour générer un récapitulatif consolidé de tous les décaissements/encaissements
 * prévisionnels (échéances leasing/CMT, moyens de paiement, agios, commissions, etc.) jusqu'à
 * l'horizon choisi : fin du mois en cours par défaut, ou fin du trimestre (voir {@link PeriodeRecap}).
 *
 * <p>Interroge {@link RecapitulatifEncoursRepository}, adossé à la vue SQL
 * {@code v_recapitulatif_encours} — pagination, tri et agrégation réels en base, remplaçant
 * l'ancienne implémentation qui chargeait ~17 repositories en mémoire (voir historique dans
 * {@code modules_sweep.md}, sweep États des encours / Récapitulatif, Phase 2, 17/07/2026).</p>
 *
 * <p>Depuis le 06/09/2026, les deux écrans Récapitulatif Décaissements et Récapitulatif
 * Encaissements sont fusionnés en un seul : le sens est devenu un critère de recherche optionnel
 * au lieu d'être fixé par la route, et les deux totaux sont retournés ensemble.</p>
 */
@Service
@Transactional(readOnly = true)
public class RecapitulatifServiceImpl implements IRecapitulatifService {

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final Logger log = LoggerFactory.getLogger(RecapitulatifServiceImpl.class);

    private final RecapitulatifEncoursRepository encoursRepository;
    private final RecapitulatifEncoursMapper mapper;
    private final IBanqueService banqueService;
    private final TableauExportService tableauExportService;
    private final DepassementRemboursementService depassementRemboursementService;

    public RecapitulatifServiceImpl(
            RecapitulatifEncoursRepository encoursRepository,
            RecapitulatifEncoursMapper mapper,
            IBanqueService banqueService,
            TableauExportService tableauExportService,
            DepassementRemboursementService depassementRemboursementService) {
        this.depassementRemboursementService = depassementRemboursementService;
        this.encoursRepository = encoursRepository;
        this.mapper = mapper;
        this.banqueService = banqueService;
        this.tableauExportService = tableauExportService;
    }

    /**
     * Ajoute à chaque remboursement PREVU des sources suivies par le contrôle GBAN-40 le dépassement que sa validation
     * provoquerait (calculé à l'affichage, jamais stocké) : Finance le voit avant de valider.
     */
    private Page<RecaputilatifItem> avecDepassementsPrevus(Page<RecaputilatifItem> page) {
        Map<TransactionSource, Map<Long, BigDecimal>> parSource = new EnumMap<>(TransactionSource.class);
        for (TransactionSource source : depassementRemboursementService.sourcesSuivies()) {
            List<Long> ids = page.getContent().stream()
                    .filter(item -> item.source() == source).map(RecaputilatifItem::id).toList();
            parSource.put(source, depassementRemboursementService.depassementsPrevus(source, ids));
        }
        return page.map(item -> {
            Map<Long, BigDecimal> depassements = parSource.get(item.source());
            return depassements == null ? item : item.avecDepassementPrevu(depassements.get(item.id()));
        });
    }

    /**
     * Borne de l'horizon, recalculée à chaque appel à partir de la date du jour — ce service est un
     * singleton Spring, une borne figée à la construction du bean resterait bloquée sur la date de
     * démarrage du backend (bug identifié le 28/07/2026). {@code null} vaut fin de mois.
     */
    private LocalDate horizon(PeriodeRecap periode) {
        return (periode != null ? periode : PeriodeRecap.FIN_DE_MOIS).horizon(LocalDate.now());
    }

    @Override
    public AgregatedRecapDto getRecapitulatifForCurrentMonthForGivenBanque(
            Pageable pageable, RecapitulatifSearchDto searchDto, Long banqueId) {

        Specification<RecapitulatifEncoursView> spec = buildSearchSpecification(searchDto, banqueId);

        Page<RecaputilatifItem> page = avecDepassementsPrevus(encoursRepository.findAll(spec, normalizeSort(pageable))
                .map(mapper::toDto));

        Map<Type, BigDecimal> totaux = encoursRepository.sumMontantParSens(spec);

        return new AgregatedRecapDto(
                totaux.getOrDefault(Type.DECAISSEMENT, BigDecimal.ZERO),
                totaux.getOrDefault(Type.ENCAISSEMENT, BigDecimal.ZERO),
                page);
    }

    /**
     * Construit la Specification unique de l'écran à partir des critères saisis. La même
     * instance sert à la fois à la page retournée et aux totaux : c'est ce qui garantit que les
     * totaux affichés correspondent exactement aux lignes filtrées, et que le total du sens exclu
     * vaut zéro dès qu'un sens précis est demandé (le regroupement par sens ne renvoie alors
     * qu'une seule clé).
     */
    private Specification<RecapitulatifEncoursView> buildSearchSpecification(
            RecapitulatifSearchDto searchDto, Long banqueId) {

        return RecapitulatifEncoursSpecification.searchByCriteria(
                searchDto, banqueId, toLegacySens(searchDto),
                resolveDateReferenceDepuis(searchDto), resolveDateReferenceUntil(searchDto));
    }

    /**
     * Borne basse optionnelle — contrairement à {@link #resolveDateReferenceUntil}, aucune valeur
     * par défaut n'est appliquée quand elle est absente : {@code null} signifie simplement
     * « aucune borne basse », pas un repli sur une date calculée.
     */
    private LocalDate resolveDateReferenceDepuis(RecapitulatifSearchDto searchDto) {
        return (searchDto != null) ? searchDto.dateReferenceDepuis() : null;
    }

    /**
     * Convertit le sens demandé ({@link SensOperation}, type public du projet) vers l'enum legacy
     * {@link Type} porté par la vue SQL. Les deux enums déclarent les mêmes constantes, la
     * correspondance par nom suffit donc. {@code null} traverse tel quel : la Specification traite
     * alors le sens comme non filtré et retourne les deux sens.
     */
    private Type toLegacySens(RecapitulatifSearchDto searchDto) {
        SensOperation sens = (searchDto != null) ? searchDto.sens() : null;
        return sens == null ? null : Type.valueOf(sens.name());
    }

    /**
     * Les colonnes triables côté Angular (écran Récapitulatif) incluent "debit"/"credit"/
     * "dateEcheance", qui n'existent pas comme propriétés distinctes sur
     * {@link RecapitulatifEncoursView} : la vue ne porte qu'une seule colonne "montant" (sa
     * direction étant donnée par la colonne "sens"), et la date d'échéance y est exposée sous
     * "dateEcheanceAffichage". On les retraduit ici plutôt que de les exposer tel quel côté base
     * pour ne pas changer le contrat frontend.
     */
    private Pageable normalizeSort(Pageable pageable) {
        if (pageable.getSort().isUnsorted()) {
            return pageable;
        }
        Sort normalized = Sort.by(pageable.getSort().stream()
                .map(order -> new Sort.Order(order.getDirection(), mapSortProperty(order.getProperty())))
                .toList());
        return PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), normalized);
    }

    private String mapSortProperty(String property) {
        return switch (property) {
            case "debit", "credit" -> "montant";
            case "dateEcheance" -> "dateEcheanceAffichage";
            default -> property;
        };
    }

    /** Colonnes exportables, dans l'ordre du tableau ; clés alignées sur {@code RECAPITULATIF_COLONNES_EXPORT} du frontend. */
    static final List<ColonneExport<RecaputilatifItem>> COLONNES_EXPORT = List.of(
            ColonneExport.centre("sens", "Sens", 8f, it -> it.sens() != null ? libelleSens(it.sens()) : null),
            ColonneExport.date("dateEmission", "Date d'émission", 8f, RecaputilatifItem::dateEmission),
            ColonneExport.date("dateEcheance", "Date d'échéance", 8f, RecaputilatifItem::dateEcheance),
            ColonneExport.texte("libelle", "Libellé", 18f, RecaputilatifItem::libelle),
            ColonneExport.texte("observations", "Observations", 14f, RecaputilatifItem::observations),
            ColonneExport.montant("debit", "Débit (MAD)", 10f, RecaputilatifItem::debit, l -> Ton.ROUGE),
            ColonneExport.montant("credit", "Crédit (MAD)", 10f, RecaputilatifItem::credit, l -> Ton.VERT),
            ColonneExport.centre("source", "Source", 10f, it -> it.source() != null ? it.source().name() : null),
            ColonneExport.centre("idSource", "ID source", 6f, it -> it.id() != null ? String.valueOf(it.id()) : null));

    @Override
    public byte[] exportRecapitulatif(RecapitulatifSearchDto searchDto, Long banqueId, FormatExport format, List<String> colonnes) {
        log.info("Export {} du récapitulatif — banque: {}, critères: {}, colonnes: {}", format, banqueId, searchDto, colonnes);
        BanqueResponse banque = banqueService.getBanqueById(banqueId);
        Specification<RecapitulatifEncoursView> spec = buildSearchSpecification(searchDto, banqueId);
        List<RecaputilatifItem> items =
                encoursRepository.findAll(spec, Sort.by(Sort.Direction.DESC, "dateReference")).stream()
                        .map(mapper::toDto)
                        .toList();

        List<String> filterLines = new ArrayList<>();
        filterLines.add("Banque : " + banque.nom());
        if (searchDto != null) {
            if (searchDto.sens() != null) {
                filterLines.add("Sens : " + libelleSens(searchDto.sens()));
            }
            if (searchDto.libelleOuObservation() != null && !searchDto.libelleOuObservation().isBlank()) {
                filterLines.add("Libellé / Observation : " + searchDto.libelleOuObservation());
            }
            if (searchDto.numero() != null && !searchDto.numero().isBlank()) {
                filterLines.add("N° de pièce : " + searchDto.numero());
            }
            if (searchDto.transactionSources() != null && !searchDto.transactionSources().isEmpty()) {
                filterLines.add("Source : " + searchDto.transactionSources());
            }
            if (searchDto.dateReferenceDepuis() != null) {
                filterLines.add("Date de référence depuis : " + searchDto.dateReferenceDepuis().format(DATE_FMT));
            }
            if (searchDto.dateReferenceJusqua() != null) {
                filterLines.add("Date de référence jusqu'au : " + searchDto.dateReferenceJusqua().format(DATE_FMT));
            }
            if (searchDto.montant() != null) {
                filterLines.add("Montant : " + MontantFormatter.format(searchDto.montant()) + " MAD");
            }
            if (searchDto.commissionOperation() != null) {
                filterLines.add("Motif Commission : " + searchDto.commissionOperation());
            }
            if (searchDto.impotEtTaxeMotif() != null) {
                filterLines.add("Motif Impôt/Taxe : " + searchDto.impotEtTaxeMotif());
            }
        }
        if (searchDto == null || searchDto.dateReferenceJusqua() == null) {
            PeriodeRecap periode = periodeDe(searchDto);
            filterLines.add("Horizon : " + periode.libelle() + " (" + horizon(periode).format(DATE_FMT) + ")");
        }

        TableauExport<RecaputilatifItem> export = new TableauExport<>(titreRapport(searchDto) + " — " + banque.nom(),
                "Récapitulatif", "ligne(s)", filterLines, items);
        return tableauExportService.exporter(format, export, TableauExportService.selectionner(COLONNES_EXPORT, colonnes));
    }

    /**
     * Intitulé du rapport, adapté au filtre de sens actif — aucun filtre (« Tous » côté écran)
     * produit un titre couvrant les deux sens.
     */
    private String titreRapport(RecapitulatifSearchDto searchDto) {
        SensOperation sens = (searchDto != null) ? searchDto.sens() : null;
        if (sens == SensOperation.DECAISSEMENT) {
            return "Récapitulatif des Décaissements Prévisionnels";
        }
        if (sens == SensOperation.ENCAISSEMENT) {
            return "Récapitulatif des Encaissements Prévisionnels";
        }
        return "Récapitulatif des Encaissements et Décaissements Prévisionnels";
    }

    private static String libelleSens(SensOperation sens) {
        return sens == SensOperation.DECAISSEMENT ? "Décaissement" : "Encaissement";
    }

    /**
     * Détermine la borne supérieure ("jusqu'à") appliquée sur {@code dateReference} : la date
     * choisie par l'utilisateur si elle est renseignée dans les filtres de la source, sinon
     * l'horizon de l'écran (fin de mois par défaut, ou fin de trimestre).
     */
    private LocalDate resolveDateReferenceUntil(RecapitulatifSearchDto searchDto) {
        return (searchDto != null && searchDto.dateReferenceJusqua() != null)
                ? searchDto.dateReferenceJusqua()
                : horizon(periodeDe(searchDto));
    }

    private PeriodeRecap periodeDe(RecapitulatifSearchDto searchDto) {
        return (searchDto != null && searchDto.periode() != null) ? searchDto.periode() : PeriodeRecap.FIN_DE_MOIS;
    }

    @Override
    public RecaputilatifGlobal getRecapitulatifGlobal(Long banqueId, PeriodeRecap periode) {
        BanqueResponse banque = this.banqueService.getBanqueById(banqueId);
        // Plafond FC stocké en positif en base (colonne ligne_fonctionnelle.plafond) — conservé
        // tel quel ici (pas de negate()) pour rester cohérent avec RecapGeneralDetailleServiceImpl
        // (ResumeSectionDto.plafondLigne), qui affiche le même plafond en positif. Voir
        // RecaputilatifGlobal.disponibilitePrevue() pour le calcul de marge qui en découle
        // (retour utilisateur du 31/08/2026 : l'ancien negate() ici inversait le signe de cette
        // marge par rapport à la convention déjà utilisée dans l'autre rapport).
        BigDecimal plafondFc = banqueService.getPlafondFC(banqueId);

        LocalDate horizon = horizon(periode);
        List<RecaputilatifItem> decaissements = fetchOutstanding(banqueId, Type.DECAISSEMENT, horizon);
        List<RecaputilatifItem> encaissements = fetchOutstanding(banqueId, Type.ENCAISSEMENT, horizon);

        return new RecaputilatifGlobal(
                banque.id(),
                banque.nom(),
                banque.soldeActuel(),
                plafondFc,
                encaissements,
                decaissements
        );
    }

    private List<RecaputilatifItem> fetchOutstanding(Long banqueId, Type sens, LocalDate horizon) {
        Specification<RecapitulatifEncoursView> spec = Specification
                .where(RecapitulatifEncoursSpecification.byBanqueId(banqueId))
                .and(RecapitulatifEncoursSpecification.bySens(sens))
                .and(RecapitulatifEncoursSpecification.outstandingUntil(horizon));

        return encoursRepository.findAll(spec).stream()
                .map(mapper::toDto)
                .toList();
    }

    @Override
    public List<RecaputilatifItem> getEncoursToutesBanques(PeriodeRecap periode) {
        Specification<RecapitulatifEncoursView> spec = RecapitulatifEncoursSpecification.outstandingUntil(horizon(periode));
        return encoursRepository.findAll(spec, Sort.by("banqueId", "dateReference")).stream()
                .map(mapper::toDto)
                .toList();
    }

    @Override
    public List<RecaputilatifGlobal> getAllRecapitulatifsGlobaux(PeriodeRecap periode) {
        List<Long> allBankIds = this.banqueService.getAllBanqueIds();

        return allBankIds.stream()
                .map(id -> getRecapitulatifGlobal(id, periode))
                .collect(Collectors.toList());
    }

    @Override
    public EncoursPrevusDto getEncoursPrevus(Long banqueId, PeriodeRecap periode) {
        Map<Type, BigDecimal> sums = new EnumMap<>(Type.class);
        for (Object[] row : encoursRepository.sumByBanqueAndSensUntil(banqueId, horizon(periode))) {
            sums.put((Type) row[0], (BigDecimal) row[1]);
        }
        return new EncoursPrevusDto(sums.get(Type.ENCAISSEMENT), sums.get(Type.DECAISSEMENT));
    }

    @Override
    public Map<Long, EncoursPrevusDto> getEncoursPrevusParBanque(PeriodeRecap periode) {
        Map<Long, Map<Type, BigDecimal>> sumsByBanque = new HashMap<>();
        for (Object[] row : encoursRepository.sumAllBanquesBySensUntil(horizon(periode))) {
            sumsByBanque
                    .computeIfAbsent((Long) row[0], k -> new EnumMap<>(Type.class))
                    .put((Type) row[1], (BigDecimal) row[2]);
        }

        Map<Long, EncoursPrevusDto> result = new HashMap<>();
        sumsByBanque.forEach((banqueId, sums) -> result.put(banqueId,
                new EncoursPrevusDto(sums.get(Type.ENCAISSEMENT), sums.get(Type.DECAISSEMENT))));
        return result;
    }

    @Override
    public List<SourceRecapDto> getRecapitulatifParSource(RecapitulatifSearchDto searchDto, Long banqueId) {
        Specification<RecapitulatifEncoursView> spec = buildSearchSpecification(searchDto, banqueId);

        return encoursRepository.aggregateBySource(spec, LocalDate.now()).stream()
                .sorted(Comparator.comparingLong(SourceRecapDto::operationsCount).reversed()
                        .thenComparing(s -> s.source().name()))
                .toList();
    }
}
