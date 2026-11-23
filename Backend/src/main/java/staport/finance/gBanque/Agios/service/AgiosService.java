package staport.finance.gBanque.Agios.service;

import staport.finance.gBanque.transactions.service.GardeLienTransactionService;
import java.util.Set;
import staport.finance.gBanque.transactions.enums.TransactionSource;
import staport.finance.gBanque.validation.services.ReverseTransactionService;
import com.lowagie.text.Chunk;
import com.lowagie.text.DocumentException;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.FontFactory;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.HorizontalAlignment;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.util.CellRangeAddress;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import staport.finance.gBanque.Agios.dtos.AgiosComplementRequestDto;
import staport.finance.gBanque.Agios.dtos.AgiosFicheCalculResponseDto;
import staport.finance.gBanque.Agios.dtos.AgiosJournalierResponseDto;
import staport.finance.gBanque.Agios.dtos.AgiosRequestDto;
import staport.finance.gBanque.Agios.dtos.AgiosResponseDto;
import staport.finance.gBanque.Agios.dtos.AgiosSearchDto;
import staport.finance.gBanque.Agios.entities.Agios;
import staport.finance.gBanque.Agios.enums.PeriodeCalculAgios;
import staport.finance.gBanque.Agios.enums.TypeAgios;
import staport.finance.gBanque.Agios.exceptions.AgiosBusinessException;
import staport.finance.gBanque.Agios.exceptions.AgiosNotFoundException;
import staport.finance.gBanque.Agios.mapper.AgiosCalculatorMapper;
import staport.finance.gBanque.Agios.mapper.AgiosMapper;
import staport.finance.gBanque.Agios.repository.AgiosJournalierRepository;
import staport.finance.gBanque.Agios.repository.AgiosRepository;
import staport.finance.gBanque.moyensDePaiements.lcn.services.LcnReader;
import staport.finance.gBanque.prefinancement.services.PrefinancementReader;
import staport.finance.gBanque.Agios.spec.AgiosSpec;
import staport.finance.gBanque.Bank.entities.Banque;
import staport.finance.gBanque.Bank.services.IBanqueService;
import staport.finance.gBanque.audit.AuditableAction;
import staport.finance.gBanque.audit.AuditOperation;
import staport.finance.gBanque.exception.customExceptions.ResourceNotFoundException;
import staport.finance.gBanque.exception.customExceptions.ValidationException;
import staport.finance.gBanque.prefinancement.enums.Status;
import staport.finance.gBanque.reports.service.StaportExcelReportService;
import staport.finance.gBanque.reports.service.StaportPdfReportService;
import staport.finance.gBanque.reports.utils.MontantFormatter;

import java.awt.Color;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class AgiosService implements IAgiosService {

    private static final Logger log = LoggerFactory.getLogger(AgiosService.class);
    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final Color MED_BLUE = Color.decode("#2563eb");
    private static final Color LIGHT_BLUE = Color.decode("#dbeafe");
    private static final Color ROW_ALT = Color.decode("#f8fafc");
    private static final Color BORDER_GRAY = Color.decode("#e5e7eb");

    private final GardeLienTransactionService gardeLienTransaction;
    private final AgiosRepository agiosRepository;
    private final AgiosJournalierRepository agiosJournalierRepository;
    private final AgiosCalculatorMapper agiosCalculatorMapper;
    private final LcnReader lcnReader;
    private final PrefinancementReader prefinancementReader;
    private final IBanqueService banqueService;
    private final AgiosMapper agiosMapper;
    private final StaportPdfReportService staportPdfReportService;
    private final StaportExcelReportService staportExcelReportService;
    private final ReverseTransactionService reverseTransactionService;

    public AgiosService(AgiosRepository agiosRepository,
                        AgiosJournalierRepository agiosJournalierRepository,
                        AgiosCalculatorMapper agiosCalculatorMapper,
                        LcnReader lcnReader,
                        PrefinancementReader prefinancementReader,
                        IBanqueService banqueService,
                        AgiosMapper agiosMapper,
                        StaportPdfReportService staportPdfReportService,
                        StaportExcelReportService staportExcelReportService,
                        ReverseTransactionService reverseTransactionService,
            GardeLienTransactionService gardeLienTransaction) {
        this.gardeLienTransaction = gardeLienTransaction;
        this.reverseTransactionService = reverseTransactionService;
        this.agiosRepository = agiosRepository;
        this.agiosJournalierRepository = agiosJournalierRepository;
        this.agiosCalculatorMapper = agiosCalculatorMapper;
        this.lcnReader = lcnReader;
        this.prefinancementReader = prefinancementReader;
        this.banqueService   = banqueService;
        this.agiosMapper     = agiosMapper;
        this.staportPdfReportService = staportPdfReportService;
        this.staportExcelReportService = staportExcelReportService;
    }

    // ── Montants trimestriels (frais d'arrêté de compte) ──────────────────────

    private static final Set<TypeAgios> TYPES_ARRETE_DE_COMPTE =
            Set.of(TypeAgios.FACILITE_CAISSE, TypeAgios.DROIT_CONSTATE, TypeAgios.PREFINANCEMENT);

    @Override
    @Transactional(readOnly = true)
    public Map<TypeAgios, BigDecimal> montantsAgiosTrimestriels(Long banqueId, int annee, int trimestre) {
        Map<TypeAgios, BigDecimal> montants = new EnumMap<>(TypeAgios.class);
        for (Agios a : agiosRepository.findByBanqueIdAndPeriodiciteAndPeriodeNumeroAndAnneeAndAgiosPrincipalIdIsNullOrderByIdAsc(
                banqueId, PeriodeCalculAgios.TRIMESTRIEL.name(), trimestre, annee)) {
            BigDecimal montant = a.getMontantFacture() != null ? a.getMontantFacture() : a.getMontantCalcule();
            if (TYPES_ARRETE_DE_COMPTE.contains(a.getTypeAgios()) && montant != null && montant.signum() > 0) {
                montants.putIfAbsent(a.getTypeAgios(), montant);
            }
        }
        return montants;
    }

    // ── Création ──────────────────────────────────────────────────────────────

    @Override
    @AuditableAction(operation = AuditOperation.CREATE, entity = Agios.class)
    @Transactional
    public AgiosResponseDto createAgios(AgiosRequestDto dto) {
        log.info("Création d'un agios — banqueId: {}, facturé: {}, calculé: {}", dto.banqueId(), dto.montantFacture(), dto.montantCalcule());

        Banque banque = findBanqueOuLeverException(dto.banqueId());

        exigerUnMontant(dto);

        Agios agios = new Agios();
        agios.setLibelle(dto.libelle());
        agios.setObservation(dto.observation());
        agios.setMontantFacture(dto.montantFacture());
        agios.setBanque(banque);
        agios.setDateEmission(dto.dateEmission());
        if (dto.typeAgios() != null) agios.setTypeAgios(dto.typeAgios());
        if (dto.periodicite() != null) agios.setPeriodicite(dto.periodicite());
        if (dto.periodeNumero() != null) agios.setPeriodeNumero(dto.periodeNumero());
        if (dto.annee() != null) agios.setAnnee(dto.annee());
        if (dto.montantCalcule() != null) agios.setMontantCalcule(dto.montantCalcule());

        Agios saved = agiosRepository.save(agios);
        log.info("Agios créé — id: {}, statut: {}", saved.getId(), saved.getStatus());
        return versDto(saved);
    }

    /**
     * Crée un complément de l'agios principal donné : un agios à part entière (« à payer », son propre facturé, sa propre
     * transaction au rapprochement) qui reprend le type, la périodicité, la période et l'année du principal.
     * Le principal doit être un agios calculé déjà facturé (payé) et ne pas être lui-même un complément.
     */
    @AuditableAction(operation = AuditOperation.CREATE, entity = Agios.class)
    @Transactional
    public AgiosResponseDto creerComplement(Long principalId, AgiosComplementRequestDto dto) {
        log.info("Création d'un complément — agios principal: {}, facturé: {}", principalId, dto.montantFacture());

        Agios principal = agiosRepository.findByIdForUpdate(principalId)
                .orElseThrow(() -> new AgiosNotFoundException(principalId));
        if (principal.estComplement()) {
            throw new AgiosBusinessException("L'agios " + principalId + " est déjà un complément : ajoutez le complément à son agios principal ("
                    + principal.getAgiosPrincipalId() + ").");
        }
        if (principal.getTypeAgios() == null || principal.getMontantCalcule() == null) {
            throw new AgiosBusinessException("Un complément se rattache à un agios calculé : l'agios " + principalId + " est une saisie manuelle.");
        }
        if (principal.getStatus() != Status.PAYE) {
            throw new AgiosBusinessException("Un complément s'ajoute à un agios déjà facturé : rapprochez d'abord l'agios " + principalId + ".");
        }

        Agios complement = new Agios();
        complement.setAgiosPrincipalId(principal.getId());
        complement.setBanque(principal.getBanque());
        complement.setTypeAgios(principal.getTypeAgios());
        complement.setPeriodicite(principal.getPeriodicite());
        complement.setPeriodeNumero(principal.getPeriodeNumero());
        complement.setAnnee(principal.getAnnee());
        complement.setLibelle(dto.libelle());
        complement.setObservation(dto.observation());
        complement.setMontantFacture(dto.montantFacture());
        complement.setDateEmission(dto.dateEmission());

        Agios saved = agiosRepository.save(complement);
        log.info("Complément créé — id: {}, agios principal: {}", saved.getId(), principalId);
        return versDto(saved);
    }

    /** Un agios porte au moins un montant : le facturé (saisie manuelle) ou le calculé (période issue du calcul). */
    private static void exigerUnMontant(AgiosRequestDto dto) {
        if (dto.montantFacture() == null && dto.montantCalcule() == null) {
            throw new ValidationException("Le montant est obligatoire");
        }
    }

    // ── Lecture ───────────────────────────────────────────────────────────────

    @Transactional(readOnly = true)
    public AgiosResponseDto getById(Long id) {
        log.info("Récupération de l'agios — id: {}", id);
        return versDto(findAgiosOuLeverException(id));
    }

    /** Détail journalier porté par l'agios (vide pour un agios sans calcul journalier : LCN, remboursement, complément). */
    @Transactional(readOnly = true)
    public List<AgiosJournalierResponseDto> getDetailJournalier(Long id) {
        log.info("Détail journalier de l'agios — id: {}", id);
        findAgiosOuLeverException(id);
        return agiosJournalierRepository.findDetailByAgiosId(id).stream()
                .map(agiosCalculatorMapper::toJourDto)
                .toList();
    }

    /**
     * Fiche de calcul d'un agios créé par opération (escompte LCN ou remboursement de préfinancement) : période couverte,
     * nombre de jours et éléments de la formule. Les jours se recalculent comme à la création de l'agios (mêmes bornes) ;
     * les montants sont ceux enregistrés sur l'agios.
     */
    @Transactional(readOnly = true)
    public AgiosFicheCalculResponseDto getFicheCalcul(Long id) {
        Agios a = findAgiosOuLeverException(id);
        if (a.getLcnId() != null) {
            var lcn = lcnReader.findById(a.getLcnId())
                    .orElseThrow(() -> new ResourceNotFoundException("LCN introuvable — id: " + a.getLcnId()));
            return fiche(a, "LCN n° " + lcn.getNumero(), lcn.getMontant(), lcn.getDateValeur(), lcn.getDateEcheance());
        }
        if (a.getPrefinancementId() != null) {
            var remboursement = prefinancementReader.findById(a.getPrefinancementId())
                    .orElseThrow(() -> new ResourceNotFoundException("Remboursement introuvable — id: " + a.getPrefinancementId()));
            LocalDate fin = remboursement.getDateValeur();
            LocalDate depart = prefinancementReader.dernierePaiementAvant(remboursement.getMarche(), fin)
                    .orElseThrow(() -> new ValidationException("Aucune opération payée n'est antérieure à ce remboursement."));
            String origine = "Remboursement du " + DATE_FMT.format(fin) + " – marché " + remboursement.getMarche().getNumero();
            return fiche(a, origine, remboursement.getMontant(), depart.plusDays(1), fin);
        }
        throw new ValidationException("Cet agios n'a pas de fiche de calcul : il n'est ni sur LCN ni sur remboursement.");
    }

    private static AgiosFicheCalculResponseDto fiche(Agios a, String origine, BigDecimal base, LocalDate debut, LocalDate fin) {
        long jours = java.time.temporal.ChronoUnit.DAYS.between(debut, fin) + 1;
        BigDecimal ht = a.getMontantCalculeHt();
        BigDecimal ttc = a.getMontantCalcule();
        BigDecimal tva = ht != null && ttc != null ? ttc.subtract(ht) : null;
        return new AgiosFicheCalculResponseDto(a.getPeriodicite(), origine, debut, fin, jours, base,
                a.getTauxAnnuel(), a.getTauxTvaCalcul(), ht, tva, ttc);
    }

    @Transactional(readOnly = true)
    public Page<AgiosResponseDto> searchAgios(AgiosSearchDto dto, Pageable pageable) {
        log.info("Recherche d'agios — page: {}, taille: {}", pageable.getPageNumber(), pageable.getPageSize());
        Page<Agios> page = agiosRepository.findAll(AgiosSpec.principauxSelonCriteres(dto), pageable);
        Map<Long, BigDecimal> complements = complementsParPrincipal(page.getContent());
        return page.map(a -> agiosMapper.toResponseDto(a, complements.get(a.getId())));
    }

    /** Compléments d'un agios principal, du plus ancien au plus récent. */
    @Transactional(readOnly = true)
    public List<AgiosResponseDto> getComplements(Long principalId) {
        findAgiosOuLeverException(principalId);
        return agiosRepository.findByAgiosPrincipalIdOrderByDateEmissionAscIdAsc(principalId).stream()
                .map(agiosMapper::toResponseDto)
                .toList();
    }

    @Transactional(readOnly = true)
    public byte[] exportAgiosPdf(AgiosSearchDto dto) {
        log.info("Export PDF des agios - Critères: {}", dto);
        return generateAgiosListPdf(chargerPourExport(dto), buildFilterSummary(dto));
    }

    @Transactional(readOnly = true)
    public byte[] exportAgiosExcel(AgiosSearchDto dto) {
        log.info("Export Excel des agios - Critères: {}", dto);
        return generateAgiosListExcel(chargerPourExport(dto), buildFilterSummary(dto));
    }

    // ── Modification ──────────────────────────────────────────────────────────

    @AuditableAction(operation = AuditOperation.UPDATE, entity = Agios.class)
    @Transactional
    public AgiosResponseDto updateAgios(Long id, AgiosRequestDto dto) {
        log.info("Mise à jour de l'agios — id: {}", id);

        Agios agios  = findAgiosOuLeverException(id);
        if (agios.estIndividuel()) {
            throw new AgiosBusinessException(agios.getLcnId() != null
                    ? "Cet agios est lié à une LCN : modifiez la transaction de la LCN pour recalculer son montant, ou rapprochez l'agios pour saisir le montant facturé."
                    : "Cet agios est lié à un remboursement de préfinancement : modifiez la transaction du remboursement pour recalculer son montant, ou rapprochez l'agios pour saisir le montant facturé.");
        }
        if (agios.getStatus() == Status.PAYE) {
            throw new AgiosBusinessException("L'agios " + id + " est déjà payé : annulez d'abord son rapprochement pour le modifier.");
        }
        Banque banque = findBanqueOuLeverException(dto.banqueId());

        exigerUnMontant(dto);

        boolean identiteModifiee = !agios.getBanque().getId().equals(banque.getId())
                || (dto.typeAgios() != null && dto.typeAgios() != agios.getTypeAgios())
                || (dto.periodicite() != null && !dto.periodicite().equals(agios.getPeriodicite()))
                || (dto.periodeNumero() != null && !dto.periodeNumero().equals(agios.getPeriodeNumero()))
                || (dto.annee() != null && !dto.annee().equals(agios.getAnnee()))
                || (dto.montantCalcule() != null && agios.getMontantCalcule() != null
                        && dto.montantCalcule().compareTo(agios.getMontantCalcule()) != 0);
        if (identiteModifiee && agios.estComplement()) {
            throw new AgiosBusinessException("Un complément suit son agios principal : sa banque, son type, sa période et son calculé ne se modifient pas.");
        }
        if (identiteModifiee && agiosRepository.existsByAgiosPrincipalId(id)) {
            throw new AgiosBusinessException("Cet agios a des compléments : sa banque, son type, sa période et son calculé ne se modifient plus.");
        }

        agios.setLibelle(dto.libelle());
        agios.setMontantFacture(dto.montantFacture());
        agios.setBanque(banque);
        agios.setDateEmission(dto.dateEmission());
        agios.setObservation(dto.observation());
        if (dto.typeAgios() != null) agios.setTypeAgios(dto.typeAgios());
        if (dto.periodicite() != null) agios.setPeriodicite(dto.periodicite());
        if (dto.periodeNumero() != null) agios.setPeriodeNumero(dto.periodeNumero());
        if (dto.annee() != null) agios.setAnnee(dto.annee());
        if (dto.montantCalcule() != null) agios.setMontantCalcule(dto.montantCalcule());

        Agios updated = agiosRepository.save(agios);
        log.info("Agios mis à jour — id: {}", updated.getId());
        return versDto(updated);
    }

    // ── Suppression ───────────────────────────────────────────────────────────

    @AuditableAction(operation = AuditOperation.DELETE, entity = Agios.class)
    @Transactional
    public void deleteAgios(Long id) {
        log.info("Suppression de l'agios — id: {}", id);
        Agios agios = findAgiosOuLeverException(id);

        if (agios.estIndividuel()) {
            throw new AgiosBusinessException(agios.getLcnId() != null
                    ? "Cet agios est lié à une LCN : annulez la transaction de la LCN pour le supprimer."
                    : "Cet agios est lié à un remboursement de préfinancement : annulez la transaction du remboursement pour le supprimer.");
        }

        if (agios.getStatus() != Status.PREVU) {
            log.warn("Tentative de suppression d'un agios déjà réglé — id: {}", id);
            throw new AgiosBusinessException("L'agios id: " + id + " est déjà réglé et ne peut plus être supprimé.");
        }

        if (agiosRepository.existsByAgiosPrincipalId(id)) {
            throw new AgiosBusinessException("L'agios id: " + id + " a des compléments : supprimez-les d'abord.");
        }

        // GBAN-42 : jamais de suppression d'une opération déjà liée à une transaction de rapprochement.
        gardeLienTransaction.exigerSansTransaction(Set.of(TransactionSource.AGIOS), id);
        agiosRepository.deleteById(id);
        log.info("Agios supprimé — id: {}", id);
    }

    // ── Toggle statut ─────────────────────────────────────────────────────────

    @AuditableAction(operation = AuditOperation.UPDATE, entity = Agios.class)
    @Transactional
    public AgiosResponseDto toggleStatus(Long id) {
        log.info("Basculement du statut de l'agios — id: {}", id);

        Agios agios     = findAgiosOuLeverException(id);
        if (agios.estIndividuel() && agios.getStatus() != Status.PAYE) {
            throw new AgiosBusinessException("Rapprochez cet agios pour saisir le montant facturé et créer sa transaction.");
        }
        exigerSansComplements(agios, "repasser à payer");
        // Retour « en cours » d'une opération déjà rapprochée : sa transaction est annulée (même effet que l'annulation
        // de la validation) ; sans transaction liée, la bascule reste libre (correction manuelle).
        if (agios.getStatus() == Status.PAYE
                && reverseTransactionService.annulerSiRapproche(Set.of(TransactionSource.AGIOS), id).effectuee()) {
            return versDto(agios);
        }
        if (agios.estIndividuel()) {
            throw new AgiosBusinessException("L'agios est marqué payé mais aucune transaction liée n'a été trouvée. Corrigez cette anomalie avant de changer son statut.");
        }
        Status newStatus = agios.getStatus() == Status.PAYE ? Status.PREVU : Status.PAYE;
        agios.setStatus(newStatus);

        Agios updated = agiosRepository.save(agios);
        log.info("Statut basculé — id: {}, nouveau statut: {}", id, newStatus);
        return versDto(updated);
    }

    // ── Méthodes privées ──────────────────────────────────────────────────────

    /** Un agios payé qui porte des compléments ne revient pas « à payer » : on annule d'abord ses compléments. */
    private void exigerSansComplements(Agios agios, String action) {
        if (agios.getStatus() == Status.PAYE && agiosRepository.existsByAgiosPrincipalId(agios.getId())) {
            throw new AgiosBusinessException("L'agios " + agios.getId() + " a des compléments : annulez ou supprimez-les d'abord pour "
                    + action + ".");
        }
    }

    private AgiosResponseDto versDto(Agios agios) {
        return agiosMapper.toResponseDto(agios, complementsParPrincipal(List.of(agios)).get(agios.getId()));
    }

    /** Somme des facturés des compléments de chacun des agios donnés, par id d'agios principal. */
    private Map<Long, BigDecimal> complementsParPrincipal(List<Agios> agios) {
        if (agios.isEmpty()) return Map.of();
        return agiosRepository.sumFactureComplementsParPrincipal(agios.stream().map(Agios::getId).toList()).stream()
                .collect(Collectors.toMap(ligne -> (Long) ligne[0], ligne -> (BigDecimal) ligne[1]));
    }

    private Agios findAgiosOuLeverException(Long id) {
        return agiosRepository.findById(id)
                .orElseThrow(() -> new AgiosNotFoundException(id));
    }

    private Banque findBanqueOuLeverException(Long banqueId) {
        return banqueService.findOrThrow(banqueId);
    }

    // ── Export PDF ───────────────────────────────────────────────────────────

    /** Colonnes communes au PDF et à l'Excel de la liste des agios (même ordre, mêmes libellés). */
    private static final String[] EXPORT_COLONNES = {
            "Libellé", "Banque", "Type", "Période", "Facturé (MAD)", "Calculé TTC (MAD)", "Écart (MAD)", "Nature de l'écart", "Statut"
    };

    private static String natureEcartLabel(String nature) {
        if (nature == null) return "—";
        return switch (nature) {
            case "RECLAMATION" -> "Réclamation";
            case "BENEFIQUE" -> "Bénéfique";
            case "AUCUN_ECART" -> "Aucun écart";
            default -> nature;
        };
    }

    private static String periodeLabel(AgiosResponseDto a) {
        if (a.annee() == null) return "—";
        if (a.periodeNumero() != null && "TRIMESTRIEL".equals(a.periodicite())) return "T" + a.periodeNumero() + " " + a.annee();
        if (a.periodeNumero() != null && "MENSUEL".equals(a.periodicite())) return "M" + a.periodeNumero() + " " + a.annee();
        return String.valueOf(a.annee());
    }

    private static String typeLabel(AgiosResponseDto a) {
        return a.typeAgios() != null ? a.typeAgios().getLibelle() : "—";
    }

    private static BigDecimal somme(List<AgiosResponseDto> agios, Function<AgiosResponseDto, BigDecimal> champ) {
        return agios.stream().map(champ).filter(Objects::nonNull).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /** Agios répondant aux critères de l'écran, sans pagination, du plus récent au plus ancien. */
    private List<AgiosResponseDto> chargerPourExport(AgiosSearchDto dto) {
        List<Agios> trouves = agiosRepository.findAll(AgiosSpec.searchByCriteria(dto), Sort.by(Sort.Direction.DESC, "dateEmission"));
        Map<Long, BigDecimal> complements = complementsParPrincipal(trouves);
        return trouves.stream()
                .map(a -> agiosMapper.toResponseDto(a, complements.get(a.getId())))
                .toList();
    }

    /**
     * PDF de la liste d'agios (paysage) : libellé, banque, type, période, facturé, calculé TTC,
     * écart et nature de l'écart, statut — plus le résumé des filtres appliqués et les totaux.
     */
    private byte[] generateAgiosListPdf(List<AgiosResponseDto> agios, List<String> filterLines) {
        BigDecimal totalFacture = somme(agios, AgiosResponseDto::montantFacture);
        BigDecimal totalCalcule = somme(agios, AgiosResponseDto::montantCalcule);
        BigDecimal totalEcart = somme(agios, AgiosResponseDto::ecart);

        try {
            return staportPdfReportService.generateReport("Agios", PageSize.A4.rotate(), (doc, writer) -> {
                try {
                    Font titleFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 12, Color.BLACK);
                    Font subFont = FontFactory.getFont(FontFactory.HELVETICA, 8, Color.decode("#374151"));
                    Font hdrFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 8, Color.WHITE);
                    Font cellFont = FontFactory.getFont(FontFactory.HELVETICA, 8, Color.BLACK);
                    Font totalFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 9, Color.decode("#1e3a8a"));

                    doc.add(Chunk.NEWLINE);
                    doc.add(Chunk.NEWLINE);

                    Paragraph titleParagraph = new Paragraph("Agios", titleFont);
                    titleParagraph.setAlignment(Element.ALIGN_CENTER);
                    doc.add(titleParagraph);

                    String exportInfo = "Exporté le " + LocalDate.now().format(DATE_FMT)
                            + "  •  " + agios.size() + " agios";
                    if (!filterLines.isEmpty()) {
                        exportInfo += "  •  Filtres : " + String.join("  |  ", filterLines);
                    }
                    Paragraph sub = new Paragraph(exportInfo, subFont);
                    sub.setAlignment(Element.ALIGN_CENTER);
                    sub.setSpacingAfter(8f);
                    doc.add(sub);

                    float[] colWidths = {22f, 14f, 13f, 8f, 12f, 12f, 11f, 11f, 8f};
                    PdfPTable table = new PdfPTable(colWidths);
                    table.setWidthPercentage(100f);
                    table.setSpacingBefore(8f);
                    table.setHeaderRows(1);

                    for (String h : EXPORT_COLONNES) {
                        PdfPCell c = new PdfPCell(new Phrase(h, hdrFont));
                        c.setBackgroundColor(MED_BLUE);
                        c.setPadding(5f);
                        c.setHorizontalAlignment(Element.ALIGN_CENTER);
                        c.setBorderColor(Color.WHITE);
                        c.setBorderWidth(0.5f);
                        table.addCell(c);
                    }

                    for (int i = 0; i < agios.size(); i++) {
                        AgiosResponseDto a = agios.get(i);
                        Color rowBg = i % 2 == 0 ? Color.WHITE : ROW_ALT;

                        addAgiosPdfCell(table, a.libelle(), cellFont, rowBg, Element.ALIGN_LEFT);
                        addAgiosPdfCell(table, a.banqueNom(), cellFont, rowBg, Element.ALIGN_LEFT);
                        addAgiosPdfCell(table, typeLabel(a), cellFont, rowBg, Element.ALIGN_LEFT);
                        addAgiosPdfCell(table, periodeLabel(a), cellFont, rowBg, Element.ALIGN_CENTER);
                        addAgiosPdfCell(table, MontantFormatter.format(a.montantFacture()), cellFont, rowBg, Element.ALIGN_RIGHT);
                        addAgiosPdfCell(table, MontantFormatter.format(a.montantCalcule()), cellFont, rowBg, Element.ALIGN_RIGHT);
                        addAgiosPdfCell(table, MontantFormatter.format(a.ecart()), cellFont, rowBg, Element.ALIGN_RIGHT);
                        addAgiosPdfCell(table, natureEcartLabel(a.natureEcart()), cellFont, rowBg, Element.ALIGN_CENTER);

                        PdfPCell statusCell = new PdfPCell(new Phrase(
                                a.status() != null ? a.status().name() : "—",
                                FontFactory.getFont(FontFactory.HELVETICA_BOLD, 8, Color.WHITE)));
                        statusCell.setBackgroundColor(a.status() == Status.PAYE ? Color.decode("#16a34a") : Color.decode("#ea580c"));
                        statusCell.setPadding(4f);
                        statusCell.setHorizontalAlignment(Element.ALIGN_CENTER);
                        statusCell.setBorderColor(BORDER_GRAY);
                        statusCell.setBorderWidth(0.5f);
                        table.addCell(statusCell);
                    }

                    PdfPCell totalLabel = new PdfPCell(new Phrase("TOTAL — " + agios.size() + " agios", totalFont));
                    totalLabel.setColspan(4);
                    totalLabel.setBackgroundColor(LIGHT_BLUE);
                    totalLabel.setPadding(5f);
                    totalLabel.setHorizontalAlignment(Element.ALIGN_RIGHT);
                    totalLabel.setBorderColor(MED_BLUE);
                    table.addCell(totalLabel);

                    for (BigDecimal total : new BigDecimal[]{totalFacture, totalCalcule, totalEcart}) {
                        PdfPCell totalVal = new PdfPCell(new Phrase(MontantFormatter.format(total), totalFont));
                        totalVal.setBackgroundColor(LIGHT_BLUE);
                        totalVal.setPadding(5f);
                        totalVal.setHorizontalAlignment(Element.ALIGN_RIGHT);
                        totalVal.setBorderColor(MED_BLUE);
                        table.addCell(totalVal);
                    }

                    PdfPCell empty = new PdfPCell(new Phrase(""));
                    empty.setColspan(2);
                    empty.setBackgroundColor(LIGHT_BLUE);
                    empty.setBorderColor(MED_BLUE);
                    table.addCell(empty);

                    doc.add(table);
                } catch (DocumentException e) {
                    throw new RuntimeException("Erreur lors de la génération du contenu du PDF des agios.", e);
                }
            });
        } catch (DocumentException e) {
            throw new RuntimeException("Erreur lors de la génération du PDF des agios.", e);
        }
    }

    /** Excel de la liste d'agios : mêmes lignes, colonnes et totaux que le PDF, montants numériques. */
    private byte[] generateAgiosListExcel(List<AgiosResponseDto> agios, List<String> filterLines) {
        BigDecimal totalFacture = somme(agios, AgiosResponseDto::montantFacture);
        BigDecimal totalCalcule = somme(agios, AgiosResponseDto::montantCalcule);
        BigDecimal totalEcart = somme(agios, AgiosResponseDto::ecart);
        int lastCol = EXPORT_COLONNES.length - 1;

        return staportExcelReportService.generateReport("Agios", (workbook, sheet) -> {
            short montantFormat = workbook.createDataFormat().getFormat(MontantFormatter.EXCEL_FORMAT);

            org.apache.poi.ss.usermodel.Font titleFont = workbook.createFont();
            titleFont.setBold(true);
            titleFont.setFontHeightInPoints((short) 14);
            CellStyle titleStyle = workbook.createCellStyle();
            titleStyle.setFont(titleFont);
            titleStyle.setAlignment(HorizontalAlignment.CENTER);

            org.apache.poi.ss.usermodel.Font subFont = workbook.createFont();
            subFont.setFontHeightInPoints((short) 9);
            subFont.setColor(IndexedColors.GREY_50_PERCENT.getIndex());
            CellStyle subStyle = workbook.createCellStyle();
            subStyle.setFont(subFont);
            subStyle.setAlignment(HorizontalAlignment.CENTER);

            org.apache.poi.ss.usermodel.Font headerFont = workbook.createFont();
            headerFont.setBold(true);
            headerFont.setColor(IndexedColors.WHITE.getIndex());
            CellStyle headerStyle = workbook.createCellStyle();
            headerStyle.setFont(headerFont);
            headerStyle.setFillForegroundColor(IndexedColors.ROYAL_BLUE.getIndex());
            headerStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            headerStyle.setAlignment(HorizontalAlignment.CENTER);

            CellStyle textStyle = workbook.createCellStyle();
            CellStyle centerStyle = workbook.createCellStyle();
            centerStyle.setAlignment(HorizontalAlignment.CENTER);
            CellStyle numberStyle = workbook.createCellStyle();
            numberStyle.setDataFormat(montantFormat);
            numberStyle.setAlignment(HorizontalAlignment.RIGHT);

            org.apache.poi.ss.usermodel.Font totalFont = workbook.createFont();
            totalFont.setBold(true);
            CellStyle totalLabelStyle = workbook.createCellStyle();
            totalLabelStyle.setFont(totalFont);
            totalLabelStyle.setFillForegroundColor(IndexedColors.PALE_BLUE.getIndex());
            totalLabelStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            totalLabelStyle.setAlignment(HorizontalAlignment.RIGHT);
            CellStyle totalValueStyle = workbook.createCellStyle();
            totalValueStyle.cloneStyleFrom(totalLabelStyle);
            totalValueStyle.setDataFormat(montantFormat);

            int rowIdx = 0;

            Row titleRow = sheet.createRow(rowIdx++);
            Cell titleCell = titleRow.createCell(0);
            titleCell.setCellValue("Agios");
            titleCell.setCellStyle(titleStyle);
            sheet.addMergedRegion(new CellRangeAddress(titleRow.getRowNum(), titleRow.getRowNum(), 0, lastCol));

            String exportInfo = "Exporté le " + LocalDate.now().format(DATE_FMT) + "  •  " + agios.size() + " agios";
            if (!filterLines.isEmpty()) {
                exportInfo += "  •  Filtres : " + String.join("  |  ", filterLines);
            }
            Row subRow = sheet.createRow(rowIdx++);
            Cell subCell = subRow.createCell(0);
            subCell.setCellValue(exportInfo);
            subCell.setCellStyle(subStyle);
            sheet.addMergedRegion(new CellRangeAddress(subRow.getRowNum(), subRow.getRowNum(), 0, lastCol));

            rowIdx++; // ligne vide de séparation

            Row headerRow = sheet.createRow(rowIdx++);
            for (int i = 0; i <= lastCol; i++) {
                Cell cell = headerRow.createCell(i);
                cell.setCellValue(EXPORT_COLONNES[i]);
                cell.setCellStyle(headerStyle);
            }

            for (AgiosResponseDto a : agios) {
                Row row = sheet.createRow(rowIdx++);
                texte(row, 0, a.libelle(), textStyle);
                texte(row, 1, a.banqueNom(), textStyle);
                texte(row, 2, typeLabel(a), textStyle);
                texte(row, 3, periodeLabel(a), centerStyle);
                montant(row, 4, a.montantFacture(), numberStyle);
                montant(row, 5, a.montantCalcule(), numberStyle);
                montant(row, 6, a.ecart(), numberStyle);
                texte(row, 7, natureEcartLabel(a.natureEcart()), centerStyle);
                texte(row, 8, a.status() != null ? a.status().name() : "—", centerStyle);
            }

            Row totalRow = sheet.createRow(rowIdx);
            for (int i = 0; i <= lastCol; i++) {
                totalRow.createCell(i).setCellStyle(i >= 4 && i <= 6 ? totalValueStyle : totalLabelStyle);
            }
            totalRow.getCell(0).setCellValue("TOTAL — " + agios.size() + " agios");
            sheet.addMergedRegion(new CellRangeAddress(totalRow.getRowNum(), totalRow.getRowNum(), 0, 3));
            totalRow.getCell(4).setCellValue(totalFacture.doubleValue());
            totalRow.getCell(5).setCellValue(totalCalcule.doubleValue());
            totalRow.getCell(6).setCellValue(totalEcart.doubleValue());

            for (int i = 0; i <= lastCol; i++) {
                sheet.autoSizeColumn(i);
            }
        });
    }

    private static void texte(Row row, int col, String valeur, CellStyle style) {
        Cell cell = row.createCell(col);
        cell.setCellValue(valeur != null ? valeur : "—");
        cell.setCellStyle(style);
    }

    /** Montant absent → cellule vide (et non 0) : l'absence d'un facturé ne doit pas se lire comme un zéro. */
    private static void montant(Row row, int col, BigDecimal valeur, CellStyle style) {
        Cell cell = row.createCell(col);
        cell.setCellStyle(style);
        if (valeur != null) cell.setCellValue(valeur.doubleValue());
    }

    private List<String> buildFilterSummary(AgiosSearchDto dto) {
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
            lines.add("Date d'émission min : " + dto.dateEmissionDebut().format(DATE_FMT));
        }
        if (dto.dateEmissionFin() != null) {
            lines.add("Date d'émission max : " + dto.dateEmissionFin().format(DATE_FMT));
        }
        if (dto.dateOperationDebut() != null) {
            lines.add("Date d'opération min : " + dto.dateOperationDebut().format(DATE_FMT));
        }
        if (dto.dateOperationFin() != null) {
            lines.add("Date d'opération max : " + dto.dateOperationFin().format(DATE_FMT));
        }
        if (dto.dateValeurDebut() != null) {
            lines.add("Date de valeur min : " + dto.dateValeurDebut().format(DATE_FMT));
        }
        if (dto.dateValeurFin() != null) {
            lines.add("Date de valeur max : " + dto.dateValeurFin().format(DATE_FMT));
        }
        return lines;
    }

    private void addAgiosPdfCell(PdfPTable table, String text, Font font, Color bg, int align) {
        PdfPCell cell = new PdfPCell(new Phrase(text != null ? text : "—", font));
        cell.setBackgroundColor(bg);
        cell.setPadding(4f);
        cell.setHorizontalAlignment(align);
        cell.setBorderColor(BORDER_GRAY);
        cell.setBorderWidth(0.5f);
        table.addCell(cell);
    }
}
