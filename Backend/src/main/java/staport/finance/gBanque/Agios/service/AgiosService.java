package staport.finance.gBanque.Agios.service;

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
import staport.finance.gBanque.Agios.dtos.AgiosComplementRequestDto;
import staport.finance.gBanque.Agios.dtos.AgiosFicheCalculResponseDto;
import staport.finance.gBanque.Agios.dtos.AgiosFusionCandidatDto;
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
import staport.finance.gBanque.marches.service.IMarcheService;
import staport.finance.gBanque.moyensDePaiements.lcn.services.LcnReader;
import staport.finance.gBanque.prefinancement.services.PrefinancementReader;
import staport.finance.gBanque.creditspot.services.CreditSpotAgiosReader;
import staport.finance.gBanque.Agios.spec.AgiosSpec;
import staport.finance.gBanque.Bank.entities.Banque;
import staport.finance.gBanque.Bank.services.IBanqueService;
import staport.finance.gBanque.audit.AuditableAction;
import staport.finance.gBanque.audit.AuditOperation;
import staport.finance.gBanque.exception.customExceptions.ResourceNotFoundException;
import staport.finance.gBanque.exception.customExceptions.ValidationException;
import staport.finance.gBanque.prefinancement.enums.Status;
import staport.finance.gBanque.reports.utils.MontantFormatter;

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

    private final GardeLienTransactionService gardeLienTransaction;
    private final AgiosRepository agiosRepository;
    private final AgiosJournalierRepository agiosJournalierRepository;
    private final AgiosCalculatorMapper agiosCalculatorMapper;
    private final LcnReader lcnReader;
    private final PrefinancementReader prefinancementReader;
    private final CreditSpotAgiosReader creditSpotAgiosReader;
    private final IBanqueService banqueService;
    private final AgiosMapper agiosMapper;
    private final TableauExportService tableauExportService;
    private final AgiosFusionService fusionService;
    private final IMarcheService marcheService;

    public AgiosService(AgiosRepository agiosRepository,
                        AgiosJournalierRepository agiosJournalierRepository,
                        AgiosCalculatorMapper agiosCalculatorMapper,
                        LcnReader lcnReader,
                        PrefinancementReader prefinancementReader,
                        CreditSpotAgiosReader creditSpotAgiosReader,
                        IBanqueService banqueService,
                        AgiosMapper agiosMapper,
                        TableauExportService tableauExportService,
            GardeLienTransactionService gardeLienTransaction,
            AgiosFusionService fusionService,
            IMarcheService marcheService) {
        this.gardeLienTransaction = gardeLienTransaction;
        this.fusionService = fusionService;
        this.marcheService = marcheService;
        this.agiosRepository = agiosRepository;
        this.agiosJournalierRepository = agiosJournalierRepository;
        this.agiosCalculatorMapper = agiosCalculatorMapper;
        this.lcnReader = lcnReader;
        this.prefinancementReader = prefinancementReader;
        this.creditSpotAgiosReader = creditSpotAgiosReader;
        this.banqueService   = banqueService;
        this.agiosMapper     = agiosMapper;
        this.tableauExportService = tableauExportService;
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
        if (principal.estMembreDUnGroupe()) {
            throw new AgiosBusinessException("L'agios " + principalId + " est fusionné : ajoutez le complément à sa fusion ("
                    + principal.getAgiosGroupeId() + ").");
        }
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
        complement.setMarche(principal.getMarche());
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
        Agios agios = findAgiosOuLeverException(id);
        // Une fusion (GBAN-93) n'a pas de détail propre : c'est celui de ses agios de marché.
        return (agios.isGroupe() ? agiosJournalierRepository.findDetailDuGroupe(id) : agiosJournalierRepository.findDetailByAgiosId(id)).stream()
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
        if (a.getRemboursementCreditSpotId() != null) {
            var fiche = creditSpotAgiosReader.fiche(a.getRemboursementCreditSpotId()).orElseThrow(() -> new ValidationException(
                    "Le remboursement de crédit spot de cet agios n'existe plus : sa fiche de calcul n'est pas disponible."));
            var calcul = fiche.calcul();
            var parts = calcul.parts().stream().map(p -> new AgiosFicheCalculResponseDto.Part(
                    p.dateDeblocage(), p.montant(), p.jours())).toList();
            LocalDate fin = calcul.remboursement().date();
            // Un remboursement prévu qu'aucun déblocage ne couvre encore n'a pas de part : période réduite à sa date, 0 jour.
            LocalDate debut = calcul.parts().isEmpty() ? fin : calcul.parts().get(0).dateDeblocage().plusDays(1);
            long jours = calcul.parts().isEmpty() ? 0 : calcul.parts().get(0).jours();
            BigDecimal ht = a.getMontantCalculeHt();
            BigDecimal ttc = a.getMontantCalcule();
            return new AgiosFicheCalculResponseDto(a.getPeriodicite(), fiche.origine(), debut,
                    fin, jours, calcul.remboursement().montant(), a.getTauxAnnuel(), a.getTauxTvaCalcul(), ht,
                    ht != null && ttc != null ? ttc.subtract(ht) : null, ttc, parts);
        }
        throw new ValidationException("Cet agios n'a pas de fiche de calcul : il n'est ni sur LCN ni sur remboursement.");
    }

    private static AgiosFicheCalculResponseDto fiche(Agios a, String origine, BigDecimal base, LocalDate debut, LocalDate fin) {
        long jours = java.time.temporal.ChronoUnit.DAYS.between(debut, fin) + 1;
        BigDecimal ht = a.getMontantCalculeHt();
        BigDecimal ttc = a.getMontantCalcule();
        BigDecimal tva = ht != null && ttc != null ? ttc.subtract(ht) : null;
        return new AgiosFicheCalculResponseDto(a.getPeriodicite(), origine, debut, fin, jours, base,
                a.getTauxAnnuel(), a.getTauxTvaCalcul(), ht, tva, ttc, List.of());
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

    // ── Fusion (GBAN-93) ──────────────────────────────────────────────────────

    /** Fusionne des agios de marché à payer de la même banque, du même type et de la même période ; renvoie la fusion. */
    @Transactional
    public AgiosResponseDto fusionner(List<Long> ids) {
        log.info("Fusion des agios {}", ids);
        return versDto(fusionService.fusionner(ids));
    }

    /** Défusionne une fusion à payer : ses agios de marché redeviennent indépendants. */
    @Transactional
    public void defusionner(Long id) {
        log.info("Défusion de l'agios {}", id);
        fusionService.defusionner(id);
    }

    /** Groupes d'agios de marché fusionnables, proposés par la fenêtre « Fusionner des agios ». */
    @Transactional(readOnly = true)
    public List<AgiosFusionCandidatDto> getCandidatsFusion() {
        return fusionService.candidats().stream().map(groupe -> {
            Agios ref = groupe.get(0);
            BigDecimal total = groupe.stream().map(Agios::getMontantCalcule).filter(Objects::nonNull)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            return new AgiosFusionCandidatDto(ref.getBanque().getId(), ref.getBanque().getNom(), ref.getTypeAgios(),
                    ref.getPeriodicite(), ref.getPeriodeNumero(), ref.getAnnee(), total,
                    groupe.stream().map(agiosMapper::toResponseDto).toList());
        }).toList();
    }

    /** Agios de marché d'une fusion, par numéro de marché. */
    @Transactional(readOnly = true)
    public List<AgiosResponseDto> getMembres(Long id) {
        findAgiosOuLeverException(id);
        return fusionService.membres(id).stream().map(agiosMapper::toResponseDto).toList();
    }

    /** Colonnes exportables, dans l'ordre de la liste ; clés alignées sur {@code AGIOS_COLONNES_EXPORT} du frontend. */
    static final List<ColonneExport<AgiosResponseDto>> COLONNES_EXPORT = List.of(
            ColonneExport.texte("libelle", "Libellé", 20f, AgiosResponseDto::libelle),
            ColonneExport.texte("banque", "Banque", 12f, AgiosResponseDto::banqueNom),
            ColonneExport.texte("type", "Type", 12f, a -> a.typeAgios() != null ? a.typeAgios().getLibelle() : null),
            ColonneExport.texte("marche", "Marché", 10f, AgiosResponseDto::marcheNumero),
            ColonneExport.centre("periode", "Période", 8f, a -> a.annee() == null ? null : periodeLabel(a)),
            ColonneExport.montant("montantFacture", "Facturé (MAD)", 11f, AgiosResponseDto::montantFacture),
            ColonneExport.montant("montantCalcule", "Calculé TTC (MAD)", 11f, AgiosResponseDto::montantCalcule),
            ColonneExport.montant("ecart", "Écart (MAD)", 10f, AgiosResponseDto::ecart,
                    a -> "RECLAMATION".equals(a.natureEcart()) ? Ton.ROUGE : "BENEFIQUE".equals(a.natureEcart()) ? Ton.VERT : Ton.NOIR),
            ColonneExport.centre("natureEcart", "Nature de l'écart", 10f, a -> a.natureEcart() == null ? null : natureEcartLabel(a.natureEcart())),
            ColonneExport.statut("statut", "Statut", 7f, a -> a.status() == null ? null : a.status() == Status.PAYE ? "Payé" : "Prévu",
                    a -> a.status() == Status.PAYE ? Ton.VERT : Ton.ROUGE));

    /**
     * Exporte, en PDF ou en Excel, les agios répondant aux critères de l'écran (sans pagination), avec les
     * colonnes demandées ({@code null} : toutes).
     */
    @Transactional(readOnly = true)
    public byte[] exporter(AgiosSearchDto dto, FormatExport format, List<String> colonnes) {
        log.info("Export {} des agios — critères: {}, colonnes: {}", format, dto, colonnes);
        TableauExport<AgiosResponseDto> export = new TableauExport<>("Agios", "Agios", "agios",
                buildFilterSummary(dto), chargerPourExport(dto));
        return tableauExportService.exporter(format, export, TableauExportService.selectionner(COLONNES_EXPORT, colonnes));
    }

    // ── Modification ──────────────────────────────────────────────────────────

    @AuditableAction(operation = AuditOperation.UPDATE, entity = Agios.class)
    @Transactional
    public AgiosResponseDto updateAgios(Long id, AgiosRequestDto dto) {
        log.info("Mise à jour de l'agios — id: {}", id);

        Agios agios  = findAgiosOuLeverException(id);
        if (agios.estIndividuel()) {
            throw new AgiosBusinessException("Cet agios est lié à " + operationLiee(agios) + " : modifiez sa transaction pour "
                    + "recalculer son montant, ou rapprochez l'agios pour saisir le montant facturé.");
        }
        if (agios.getStatus() == Status.PAYE) {
            throw new AgiosBusinessException("L'agios " + id + " est déjà payé : annulez d'abord son rapprochement pour le modifier.");
        }
        if (agios.estMembreDUnGroupe()) {
            throw new AgiosBusinessException("L'agios " + id + " est fusionné dans l'agios " + agios.getAgiosGroupeId()
                    + " : défusionnez-le d'abord pour le modifier.");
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
        if (identiteModifiee && agios.isGroupe()) {
            throw new AgiosBusinessException("Cet agios est une fusion d'agios de marché : sa banque, son type, sa période et son "
                    + "calculé ne se modifient pas.");
        }
        if (identiteModifiee && agios.getMarche() != null) {
            throw new AgiosBusinessException("Cet agios est calculé pour le marché " + agios.getMarche().getNumero()
                    + " : sa banque, son type, sa période et son calculé ne se modifient pas.");
        }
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
            throw new AgiosBusinessException("Cet agios est lié à " + operationLiee(agios)
                    + " : annulez sa transaction pour le supprimer.");
        }

        if (agios.isGroupe() || agios.estMembreDUnGroupe()) {
            throw new AgiosBusinessException("L'agios " + id + (agios.isGroupe() ? " est une fusion : défusionnez-la" : " est fusionné : défusionnez-le")
                    + " d'abord.");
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

    // ── Méthodes privées ──────────────────────────────────────────────────────

    /** Opération à l'origine d'un agios individuel, pour les messages de refus. */
    private static String operationLiee(Agios agios) {
        if (agios.getLcnId() != null) return "une LCN";
        if (agios.getPrefinancementId() != null) return "un remboursement de préfinancement";
        return "un remboursement de crédit spot";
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

    /** Agios répondant aux critères de l'écran, sans pagination, du plus récent au plus ancien. */
    private List<AgiosResponseDto> chargerPourExport(AgiosSearchDto dto) {
        List<Agios> trouves = agiosRepository.findAll(AgiosSpec.searchByCriteria(dto), Sort.by(Sort.Direction.DESC, "dateEmission").and(Sort.by("id")));
        Map<Long, BigDecimal> complements = complementsParPrincipal(trouves);
        return trouves.stream()
                .map(a -> agiosMapper.toResponseDto(a, complements.get(a.getId())))
                .toList();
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
        if (dto.marcheId() != null) {
            try {
                lines.add("Marché : " + marcheService.findOrThrow(dto.marcheId()).getNumero());
            } catch (ResourceNotFoundException e) {
                log.debug("Marché id={} introuvable pour le résumé de filtre export — ignoré", dto.marcheId());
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

}
