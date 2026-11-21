package staport.finance.gBanque.Agios.service;

import java.util.Set;
import staport.finance.gBanque.transactions.enums.TransactionSource;
import staport.finance.gBanque.validation.services.ReverseTransactionService;
import com.lowagie.text.Chunk;
import com.lowagie.text.DocumentException;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.FontFactory;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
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
import java.util.stream.Collectors;

@Service
public class AgiosService implements IAgiosService {

    private static final Logger log = LoggerFactory.getLogger(AgiosService.class);
    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final Color MED_BLUE = Color.decode("#2563eb");
    private static final Color LIGHT_BLUE = Color.decode("#dbeafe");
    private static final Color ROW_ALT = Color.decode("#f8fafc");
    private static final Color BORDER_GRAY = Color.decode("#e5e7eb");

    private final AgiosRepository agiosRepository;
    private final AgiosJournalierRepository agiosJournalierRepository;
    private final AgiosCalculatorMapper agiosCalculatorMapper;
    private final LcnReader lcnReader;
    private final PrefinancementReader prefinancementReader;
    private final IBanqueService banqueService;
    private final AgiosMapper agiosMapper;
    private final StaportPdfReportService staportPdfReportService;
    private final ReverseTransactionService reverseTransactionService;

    public AgiosService(AgiosRepository agiosRepository,
                        AgiosJournalierRepository agiosJournalierRepository,
                        AgiosCalculatorMapper agiosCalculatorMapper,
                        LcnReader lcnReader,
                        PrefinancementReader prefinancementReader,
                        IBanqueService banqueService,
                        AgiosMapper agiosMapper,
                        StaportPdfReportService staportPdfReportService,
                        ReverseTransactionService reverseTransactionService) {
        this.reverseTransactionService = reverseTransactionService;
        this.agiosRepository = agiosRepository;
        this.agiosJournalierRepository = agiosJournalierRepository;
        this.agiosCalculatorMapper = agiosCalculatorMapper;
        this.lcnReader = lcnReader;
        this.prefinancementReader = prefinancementReader;
        this.banqueService   = banqueService;
        this.agiosMapper     = agiosMapper;
        this.staportPdfReportService = staportPdfReportService;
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
        Page<Agios> page = agiosRepository.findAll(AgiosSpec.searchByCriteria(dto), pageable);
        Map<Long, BigDecimal> complements = complementsParPrincipal(page.getContent());
        return page.map(a -> agiosMapper.toResponseDto(a, complements.get(a.getId())));
    }

    @Transactional(readOnly = true)
    public byte[] exportAgiosPdf(AgiosSearchDto dto) {
        log.info("Export PDF des agios ponctuels - Critères: {}", dto);

        List<Agios> trouves = agiosRepository.findAll(AgiosSpec.searchByCriteria(dto), Sort.by(Sort.Direction.DESC, "dateEmission"));
        Map<Long, BigDecimal> complements = complementsParPrincipal(trouves);
        List<AgiosResponseDto> agios = trouves.stream()
                .map(a -> agiosMapper.toResponseDto(a, complements.get(a.getId())))
                .toList();

        return generateAgiosListPdf("Agios", agios, buildFilterSummary(dto), null);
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
        Banque banque = findBanqueOuLeverException(dto.banqueId());

        exigerUnMontant(dto);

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

    /**
     * Génère le PDF partagé par la liste d'agios ponctuels et l'encours d'une banque — mêmes
     * colonnes que l'écran (Libellé, Banque, Montant, Date d'émission, Statut), plus un résumé des
     * filtres appliqués et le montant total.
     *
     * @param scopeLabel {@code "encours"} pour libeller le total en conséquence, {@code null} sinon
     */
    /** Montant d'un agios dans les listes et exports : le facturé s'il existe, sinon le calculé. */
    private static BigDecimal montantAffiche(AgiosResponseDto a) {
        return a.montantFacture() != null ? a.montantFacture() : a.montantCalcule();
    }

    private byte[] generateAgiosListPdf(String title, List<AgiosResponseDto> agios,
                                        List<String> filterLines, String scopeLabel) {
        BigDecimal totalMontant = agios.stream()
                .map(AgiosService::montantAffiche)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        try {
            return staportPdfReportService.generateReport(title, (doc, writer) -> {
                try {
                    Font titleFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 12, Color.BLACK);
                    Font subFont = FontFactory.getFont(FontFactory.HELVETICA, 8, Color.decode("#374151"));
                    Font hdrFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 8, Color.WHITE);
                    Font cellFont = FontFactory.getFont(FontFactory.HELVETICA, 8, Color.BLACK);
                    Font totalFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 9, Color.decode("#1e3a8a"));

                    doc.add(Chunk.NEWLINE);
                    doc.add(Chunk.NEWLINE);

                    Paragraph titleParagraph = new Paragraph(title, titleFont);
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

                    float[] colWidths = {26f, 20f, 16f, 16f, 14f};
                    PdfPTable table = new PdfPTable(colWidths);
                    table.setWidthPercentage(100f);
                    table.setSpacingBefore(8f);
                    table.setHeaderRows(1);

                    for (String h : new String[]{"Libellé", "Banque", "Montant (MAD)", "Date d'émission", "Statut"}) {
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
                        addAgiosPdfCell(table, MontantFormatter.format(montantAffiche(a)), cellFont, rowBg, Element.ALIGN_RIGHT);
                        addAgiosPdfCell(table, a.dateEmission() != null ? a.dateEmission().format(DATE_FMT) : "—", cellFont, rowBg, Element.ALIGN_CENTER);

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

                    String totalLabelText = "encours".equals(scopeLabel)
                            ? "TOTAL DES ENCOURS — " + agios.size() + " agios"
                            : "TOTAL — " + agios.size() + " agios";

                    PdfPCell totalLabel = new PdfPCell(new Phrase(totalLabelText, totalFont));
                    totalLabel.setColspan(2);
                    totalLabel.setBackgroundColor(LIGHT_BLUE);
                    totalLabel.setPadding(5f);
                    totalLabel.setHorizontalAlignment(Element.ALIGN_RIGHT);
                    totalLabel.setBorderColor(MED_BLUE);
                    table.addCell(totalLabel);

                    PdfPCell totalVal = new PdfPCell(new Phrase(MontantFormatter.format(totalMontant) + " MAD", totalFont));
                    totalVal.setBackgroundColor(LIGHT_BLUE);
                    totalVal.setPadding(5f);
                    totalVal.setHorizontalAlignment(Element.ALIGN_RIGHT);
                    totalVal.setBorderColor(MED_BLUE);
                    table.addCell(totalVal);

                    for (int j = 0; j < 2; j++) {
                        PdfPCell empty = new PdfPCell(new Phrase(""));
                        empty.setBackgroundColor(LIGHT_BLUE);
                        empty.setBorderColor(MED_BLUE);
                        table.addCell(empty);
                    }

                    doc.add(table);
                } catch (DocumentException e) {
                    throw new RuntimeException("Erreur lors de la génération du contenu du PDF des agios.", e);
                }
            });
        } catch (DocumentException e) {
            throw new RuntimeException("Erreur lors de la génération du PDF des agios.", e);
        }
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
