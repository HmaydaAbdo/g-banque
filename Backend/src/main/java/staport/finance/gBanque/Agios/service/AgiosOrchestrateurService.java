package staport.finance.gBanque.Agios.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import staport.finance.gBanque.Agios.entities.Agios;
import staport.finance.gBanque.Agios.entities.AgiosJournalier;
import staport.finance.gBanque.Agios.enums.PeriodeCalculAgios;
import staport.finance.gBanque.Agios.enums.TypeAgios;
import staport.finance.gBanque.Agios.repository.AgiosJournalierRepository;
import staport.finance.gBanque.Agios.repository.AgiosRepository;
import staport.finance.gBanque.Agios.service.calculateurs.AgiosCalculateur;
import staport.finance.gBanque.Agios.service.calculateurs.AgiosCalculateur.ResultatJournalier;
import staport.finance.gBanque.Agios.service.calculateurs.AgiosCalculateurMultiMarche;
import staport.finance.gBanque.Agios.service.calculateurs.DroitConstateAgiosCalculateur;
import staport.finance.gBanque.Agios.service.calculateurs.FactoringAgiosCalculateur;
import staport.finance.gBanque.Agios.service.calculateurs.PrefinancementAgiosCalculateur;
import staport.finance.gBanque.Bank.entities.Banque;
import staport.finance.gBanque.Bank.services.IBanqueService;
import staport.finance.gBanque.exception.customExceptions.ResourceNotFoundException;
import staport.finance.gBanque.marches.entities.Marche;
import staport.finance.gBanque.prefinancement.enums.Status;
import staport.finance.gBanque.rapprochement.entities.Rapprochement;
import staport.finance.gBanque.rapprochement.repository.RapprochementRepository;
import staport.finance.gBanque.transactions.entities.Transaction;
import staport.finance.gBanque.transactions.repositories.TransactionRepository;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Calcul des agios. Chaque période (mois ou trimestre selon le type) est portée par un agios de la liste des agios,
 * qui porte son détail journalier ({@code agios_journalier.agios_id}) et dont le calcul alimente le montant calculé.
 * Le calcul de nuit crée l'agios prévu d'une période qui n'en a pas encore ; un agios payé n'est plus recalculé.
 */
@Service
public class AgiosOrchestrateurService {

    private static final Logger log = LoggerFactory.getLogger(AgiosOrchestrateurService.class);
    private static final BigDecimal TAUX_TVA = new BigDecimal("10");
    private static final int SCALE = 2;
    private static final RoundingMode ROUNDING = RoundingMode.HALF_UP;

    /**
     * Fuseau horaire du Maroc : UTC+1 permanent (Africa/Casablanca).
     * Utilisé pour convertir les dateValeur (OffsetDateTime) en date locale
     * et pour l'horloge du scheduler.
     */
    private static final ZoneId ZONE_MAROC = ZoneId.of("Africa/Casablanca");

    private final List<AgiosCalculateur> calculateurs;
    private final TransactionRepository transactionRepository;
    private final IBanqueService banqueService;
    private final AgiosJournalierRepository agiosJournalierRepository;
    private final AgiosRepository agiosRepository;
    private final RapprochementRepository rapprochementRepository;
    private final AgiosFusionService fusionService;

    public AgiosOrchestrateurService(List<AgiosCalculateur> calculateurs,
                                     TransactionRepository transactionRepository,
                                     IBanqueService banqueService,
                                     AgiosJournalierRepository agiosJournalierRepository,
                                     AgiosRepository agiosRepository,
                                     RapprochementRepository rapprochementRepository,
                                     AgiosFusionService fusionService) {
        this.calculateurs = calculateurs;
        this.transactionRepository = transactionRepository;
        this.banqueService = banqueService;
        this.agiosJournalierRepository = agiosJournalierRepository;
        this.agiosRepository = agiosRepository;
        this.rapprochementRepository = rapprochementRepository;
        this.fusionService = fusionService;

        log.info("Orchestrateur agios initialisé avec {} calculateur(s) : {}",
                calculateurs.size(),
                calculateurs.stream().map(c -> c.getType().name()).collect(Collectors.joining(", ")));
    }

    // ═══════════════════════════════════════════════════════════════
    //  SCHEDULER — Chaque nuit à 02h00 heure de Casablanca
    // ═══════════════════════════════════════════════════════════════

    /**
     * Calcul de nuit, aussi déclenché par le bouton « Recalculer » de la liste des agios : pour chaque type et chaque
     * banque éligible, recalcule la période courante puis les périodes passées de l'année en cours (de la première,
     * janvier ou 1er trimestre, à la veille de la période courante). Un agios payé n'est jamais recalculé ; une période
     * sans agios en reçoit un, conservé seulement si elle a de l'encours.
     *
     * <p>Chaque période est isolée : un échec (ex. rapprochement manquant pour un mois) n'empêche jamais le recalcul
     * des autres périodes de la même banque.</p>
     */
    @Scheduled(cron = "0 0 2 * * *", zone = "Africa/Casablanca")
    public void calculQuotidienAutomatique() {
        LocalDate aujourdhui = LocalDate.now(ZONE_MAROC);
        int anneeActuelle = aujourdhui.getYear();

        log.info("══════ Calcul quotidien des agios — {} — {} type(s) actif(s) ══════",
                aujourdhui, calculateurs.size());

        List<Banque> banques = banqueService.getAllBanqueEntities();

        for (AgiosCalculateur calculateur : calculateurs) {
            log.info("── Type : {} ──", calculateur.getType().getLibelle());

            TypeAgios type = calculateur.getType();
            int periodeActuelleCalc = periodeActuelle(type, aujourdhui);

            int succes = 0, nonEligibles = 0, erreurs = 0;

            for (Banque banque : banques) {

                viderCacheTaux(calculateur);

                try {
                    if (!calculateur.estEligible(banque)) {
                        nonEligibles++;
                        continue;
                    }

                    int erreursPeriodes = recalculerPeriodeSansInterrompre(banque, calculateur, periodeActuelleCalc, anneeActuelle) ? 0 : 1;
                    for (int num = 1; num < periodeActuelleCalc; num++) {
                        erreursPeriodes += recalculerPeriodeSansInterrompre(banque, calculateur, num, anneeActuelle) ? 0 : 1;
                    }

                    if (erreursPeriodes == 0) {
                        succes++;
                    } else {
                        erreurs++;
                    }

                } catch (Exception e) {
                    erreurs++;
                    log.error("{} — Banque {} (ID:{}) : {}",
                            type, banque.getNom(), banque.getId(), e.getMessage(), e);
                }
            }

            log.info("{} : {} OK, {} non éligibles, {} erreurs", type, succes, nonEligibles, erreurs);
        }

        log.info("══════ Fin du calcul quotidien ══════");
    }

    /** Vide le cache de taux du calculateur avant chaque banque pour éviter des données périmées. */
    private void viderCacheTaux(AgiosCalculateur calculateur) {
        if (calculateur instanceof PrefinancementAgiosCalculateur prefiCalc) {
            prefiCalc.viderCache();
        }
        if (calculateur instanceof DroitConstateAgiosCalculateur dcCalc) {
            dcCalc.viderCache();
        }
        if (calculateur instanceof FactoringAgiosCalculateur factoringCalc) {
            factoringCalc.viderCache();
        }
    }

    /**
     * Répercute immédiatement la correction d'une date de valeur de transaction (décision HMAYDA, 17/10/2026) :
     * pour chaque date fournie (ancienne et nouvelle), recalcule les agios qui portent la période contenant cette date
     * (un par marché pour les types multi-marchés), pour tous les types éligibles de la banque. Une période sans agios
     * n'est pas créée (le calcul de nuit s'en charge) ; une période qui en a déjà peut recevoir l'agios d'un marché qui
     * n'en avait pas. Un agios payé n'est jamais recalculé : la modification passe quand même et l'écart est signalé.
     *
     * @return un avertissement par agios payé concerné (liste vide si aucun)
     */
    @Transactional
    public List<String> recalculerPeriodesDesDates(Banque banque, Collection<LocalDate> dates) {
        Set<String> avertissements = new LinkedHashSet<>();
        Set<String> dejaTraitees = new HashSet<>();
        for (AgiosCalculateur calculateur : calculateurs) {
            TypeAgios type = calculateur.getType();
            boolean cacheVide = false;
            for (LocalDate date : dates) {
                if (date == null) {
                    continue;
                }
                int num = periodeActuelle(type, date);
                int annee = date.getYear();
                if (!dejaTraitees.add(type + "-" + num + "-" + annee)) {
                    continue;
                }
                // Un agios par marché pour les types multi-marchés (GBAN-92), un seul pour la facilité de caisse.
                List<Agios> agiosPeriode = agiosRepository
                        .findByBanqueIdAndTypeAgiosAndPeriodeNumeroAndAnneeAndAgiosPrincipalIdIsNullOrderByIdAsc(banque.getId(), type, num, annee);
                if (agiosPeriode.isEmpty()) {
                    continue;
                }
                for (Agios paye : agiosPeriode) {
                    if (paye.getStatus() == Status.PAYE && !paye.isGroupe()) {
                        avertissements.add("Agios " + type.getLibelle() + " " + libellePeriode(type, num, annee)
                                + (paye.getMarche() != null ? " marché " + paye.getMarche().getNumero() : "")
                                + " : agios payé, non recalculé — à vérifier.");
                    }
                }
                if (agiosPeriode.stream().anyMatch(a -> a.getStatus() != Status.PAYE) && calculateur.estEligible(banque)) {
                    if (!cacheVide) {
                        viderCacheTaux(calculateur);
                        cacheVide = true;
                    }
                    recalculerPeriodeSansInterrompre(banque, calculateur, num, annee);
                }
            }
        }
        return new ArrayList<>(avertissements);
    }

    /**
     * Recalcule une période en isolant tout échec : l'erreur est loguée avec la
     * période exacte en cause, et le traitement des autres périodes continue.
     *
     * @return {@code true} si le recalcul a abouti, {@code false} en cas d'erreur
     */
    private boolean recalculerPeriodeSansInterrompre(Banque banque, AgiosCalculateur calculateur,
                                                     int num, int annee) {
        try {
            recalculerPeriode(banque, calculateur, num, annee);
            return true;
        } catch (Exception e) {
            log.error("{} — Banque {} (ID:{}) période {}/{} : {}",
                    calculateur.getType(), banque.getNom(), banque.getId(), num, annee, e.getMessage(), e);
            return false;
        }
    }

    // ═══════════════════════════════════════════════════════════════
    //  RECALCUL COMPLET D'UNE PÉRIODE
    // ═══════════════════════════════════════════════════════════════

    /**
     * Recalcule intégralement une période (numéro + année) pour une banque et un calculateur : détail journalier et
     * montant calculé de l'agios qui la porte.
     *
     * <p>Principe de calcul bancaire :<br>
     * – Le solde de départ est le {@code soldeDebut} du premier rapprochement
     *   mensuel de la période (solde comptable au 1er jour de la période).<br>
     * – Les transactions sont chargées depuis les rapprochements des mois
     *   de la période, puis appliquées jour par jour selon leur {@code dateValeur}
     *   (date à partir de laquelle la transaction produit un effet financier réel),
     *   convertie en heure locale marocaine (Africa/Casablanca).
     * </p>
     */
    @Transactional
    public void recalculerPeriode(Banque banque, AgiosCalculateur calculateur, int trimNum, int annee) {
        TypeAgios type = calculateur.getType();
        PeriodeCalculAgios periodeType = type.getPeriodeCalcul();
        LocalDate debutTrim = debutDePeriode(trimNum, annee, periodeType);
        LocalDate finTrim   = finDePeriode(trimNum, annee, periodeType);

        // On ne calcule pas au-delà d'hier (on ne prédit pas le futur)
        LocalDate aujourdhui = LocalDate.now(ZONE_MAROC);
        LocalDate finCalcul  = finTrim.isAfter(aujourdhui) ? aujourdhui.minusDays(1) : finTrim;

        if (finCalcul.isBefore(debutTrim)) return;

        long nbJours = ChronoUnit.DAYS.between(debutTrim, finCalcul) + 1;

        if (calculateur instanceof AgiosCalculateurMultiMarche multiCalculateur) {
            recalculerPeriodeParMarche(banque, multiCalculateur, trimNum, annee, debutTrim, nbJours);
            return;
        }

        Agios agios = agiosRepository
                .findFirstByBanqueIdAndTypeAgiosAndPeriodeNumeroAndAnneeAndAgiosPrincipalIdIsNullOrderByIdAsc(banque.getId(), type, trimNum, annee)
                .orElse(null);
        // Un agios déjà payé n'est plus recalculé : son calculé est figé au rapprochement (décision HMAYDA, 16/11/2026).
        if (agios != null && agios.getStatus() == Status.PAYE) {
            log.debug("{} période {}/{} banque {} : agios {} payé, calcul interne arrêté", type, trimNum, annee, banque.getNom(), agios.getId());
            return;
        }
        // Période sans agios : le calcul crée lui-même l'agios PREVU qui la portera (GBAN-19). Il n'est conservé que
        // si la période a de l'encours (voir persisterTotaux).
        boolean agiosCree = false;
        if (agios == null) {
            agios = creerAgiosPrevu(banque, type, trimNum, annee, null);
            agiosCree = true;
        }

        BigDecimal totalHT = BigDecimal.ZERO, totalTVA = BigDecimal.ZERO, totalTTC = BigDecimal.ZERO;
        int nbJoursCalcules = 0;

        // ════════════════════════════════════════════════════════════
        //  FLUX SOLDE COMPTABLE (Facilité de Caisse et autres)
        //  L'encours est reconstitué depuis le solde du rapprochement.
        // ════════════════════════════════════════════════════════════

        // ── Solde comptable de départ ──────────────────────────────────
        BigDecimal soldeInitial = getSoldeDebutTrimestre(banque.getId(), trimNum, annee);

        // ── Transactions du trimestre ──────────────────────────────────
        List<Transaction> transactions = chargerTransactionsParRapprochement(banque.getId(), trimNum, annee);

        // ── Transactions antérieures au trimestre → ajustement solde ──
        for (Transaction tx : transactions) {
            if (tx.getDateValeur() == null) continue;
            LocalDate dv = tx.getDateValeur();
            if (dv.isBefore(debutTrim)) {
                BigDecimal credit = tx.getCredit() != null ? tx.getCredit() : BigDecimal.ZERO;
                BigDecimal debit  = tx.getDebit()  != null ? tx.getDebit()  : BigDecimal.ZERO;
                soldeInitial = soldeInitial.add(credit).subtract(debit);
                log.debug("Tx id={} dateValeur={} antérieure au trimestre → ajustement soldeInitial",
                        tx.getId(), dv);
            }
        }

        // ── Groupement par dateValeur ──────────────────────────────────
        Map<LocalDate, List<Transaction>> txParJour = transactions.stream()
                .filter(t -> t.getDateValeur() != null)
                .filter(t -> {
                    LocalDate dv = t.getDateValeur();
                    return !dv.isBefore(debutTrim) && !dv.isAfter(finCalcul);
                })
                .collect(Collectors.groupingBy(Transaction::getDateValeur));

        // ── Calcul jour par jour ───────────────────────────────────────
        BigDecimal soldeCourant    = soldeInitial;
        BigDecimal totalDecouvert  = BigDecimal.ZERO; // cumul découvert sur le trimestre
        BigDecimal tauxFC          = BigDecimal.ZERO; // taux retenu (constant pour une banque)

        for (long i = 0; i < nbJours; i++) {
            LocalDate jour = debutTrim.plusDays(i);

            for (Transaction tx : txParJour.getOrDefault(jour, Collections.emptyList())) {
                BigDecimal credit = tx.getCredit() != null ? tx.getCredit() : BigDecimal.ZERO;
                BigDecimal debit  = tx.getDebit()  != null ? tx.getDebit()  : BigDecimal.ZERO;
                soldeCourant = soldeCourant.add(credit).subtract(debit);
            }

            ResultatJournalier resultat = calculateur.calculerJour(banque, jour, soldeCourant);

            BigDecimal tvaJour = resultat.agiosHT()
                    .multiply(TAUX_TVA)
                    .divide(BigDecimal.valueOf(100), SCALE, ROUNDING);
            BigDecimal ttcJour = resultat.agiosHT().add(tvaJour);

            enregistrerJournalier(jour, banque, type, agios,
                    soldeCourant, resultat, tvaJour, ttcJour, null);

            totalHT  = totalHT.add(resultat.agiosHT());
            totalTVA = totalTVA.add(tvaJour);
            totalTTC = totalTTC.add(ttcJour);
            if (resultat.baseCalcul().compareTo(BigDecimal.ZERO) > 0) {
                nbJoursCalcules++;
                totalDecouvert = totalDecouvert.add(resultat.baseCalcul());
                if (tauxFC.compareTo(BigDecimal.ZERO) == 0) tauxFC = resultat.tauxApplique();
            }
        }

        // Persistance
        persisterTotaux(agios, agiosCree, totalHT, totalTVA, totalTTC, nbJoursCalcules);

        BigDecimal decouvertMoyen = nbJoursCalcules > 0
                ? totalDecouvert.divide(BigDecimal.valueOf(nbJoursCalcules), SCALE, ROUNDING)
                : BigDecimal.ZERO;

        log.info("FC — {} T{}/{} : HT={} TVA={} TTC={}" +
                        " | {}/{} jours découvert | taux={}% | cumul découvert={} | moy/jour={}",
                banque.getNom(), trimNum, annee,
                totalHT, totalTVA, totalTTC,
                nbJoursCalcules, nbJours,
                tauxFC, totalDecouvert.setScale(SCALE, ROUNDING), decouvertMoyen);
    }

    /** Jour calculé pour un marché, en attente d'enregistrement sur l'agios de ce marché. */
    private record JourMarche(LocalDate jour, ResultatJournalier resultat, BigDecimal tva, BigDecimal ttc) {}

    /**
     * Flux multi-marché (préfinancement trimestriel, droits constatés, factoring ; GBAN-92) : un agios par banque, marché
     * et période. L'encours de chaque marché est reconstitué depuis ses opérations payées, indépendamment du solde
     * comptable. Pour chaque marché : l'agios payé n'est jamais recalculé (ses lignes journalières restent figées) ;
     * l'agios à payer est recalculé ; un marché sans agios en reçoit un s'il a au moins un jour d'encours ou un montant.
     *
     * <p>Une période encore portée par un agios sans marché (antérieure à la division par marché) n'est pas calculée par
     * marché : payé, il est figé ; à payer, il aurait dû être divisé par la migration V110 et il est signalé.</p>
     */
    private void recalculerPeriodeParMarche(Banque banque, AgiosCalculateurMultiMarche calculateur, int num, int annee,
                                            LocalDate debut, long nbJours) {
        TypeAgios type = calculateur.getType();
        List<Agios> existants = agiosRepository
                .findByBanqueIdAndTypeAgiosAndPeriodeNumeroAndAnneeAndAgiosPrincipalIdIsNullOrderByIdAsc(banque.getId(), type, num, annee);

        // Un groupe (fusion, GBAN-93) est sans marché mais n'est pas un agios historique : ses membres sont calculés.
        Optional<Agios> sansMarche = existants.stream().filter(a -> a.getMarche() == null && !a.isGroupe()).findFirst();
        if (sansMarche.isPresent()) {
            Agios historique = sansMarche.get();
            if (historique.getStatus() == Status.PAYE) {
                log.debug("{} période {}/{} banque {} : agios {} payé sans marché, période figée",
                        type, num, annee, banque.getNom(), historique.getId());
            } else {
                log.warn("{} période {}/{} banque {} : agios {} à payer sans marché (non divisé par V110), période non recalculée",
                        type, num, annee, banque.getNom(), historique.getId());
            }
            return;
        }

        Map<Long, Agios> agiosParMarche = new HashMap<>();
        existants.stream().filter(a -> a.getMarche() != null).forEach(a -> agiosParMarche.put(a.getMarche().getId(), a));
        Set<Long> groupesARafraichir = new LinkedHashSet<>();

        // 1. Calcul jour par jour, en mémoire, regroupé par marché.
        Map<Long, Marche> marches = new LinkedHashMap<>();
        Map<Long, List<JourMarche>> joursParMarche = new LinkedHashMap<>();
        for (long i = 0; i < nbJours; i++) {
            LocalDate jour = debut.plusDays(i);
            for (AgiosCalculateurMultiMarche.ResultatParMarche r : calculateur.calculerJourParMarche(banque, jour)) {
                ResultatJournalier res = r.resultat();
                BigDecimal tvaJour = res.agiosHT().multiply(TAUX_TVA).divide(BigDecimal.valueOf(100), SCALE, ROUNDING);
                marches.putIfAbsent(r.marche().getId(), r.marche());
                joursParMarche.computeIfAbsent(r.marche().getId(), k -> new ArrayList<>())
                        .add(new JourMarche(jour, res, tvaJour, res.agiosHT().add(tvaJour)));
            }
        }

        // 2. Enregistrement sur l'agios de chaque marché.
        for (Map.Entry<Long, List<JourMarche>> entree : joursParMarche.entrySet()) {
            Marche marche = marches.get(entree.getKey());
            Agios agios = agiosParMarche.get(entree.getKey());
            if (agios != null && agios.getStatus() == Status.PAYE) {
                log.debug("{} période {}/{} banque {} marché {} : agios {} payé, calcul arrêté",
                        type, num, annee, banque.getNom(), marche.getNumero(), agios.getId());
                continue;
            }

            BigDecimal totalHT = BigDecimal.ZERO, totalTVA = BigDecimal.ZERO, totalTTC = BigDecimal.ZERO;
            int joursAvecEncours = 0;
            for (JourMarche j : entree.getValue()) {
                totalHT  = totalHT.add(j.resultat().agiosHT());
                totalTVA = totalTVA.add(j.tva());
                totalTTC = totalTTC.add(j.ttc());
                if (j.resultat().baseCalcul().signum() > 0) joursAvecEncours++;
            }
            if (agios == null) {
                if (joursAvecEncours == 0 && totalTTC.signum() == 0) {
                    continue; // marché sans encours sur la période : pas d'agios
                }
                agios = creerAgiosPrevu(banque, type, num, annee, marche);
            }

            for (JourMarche j : entree.getValue()) {
                enregistrerJournalier(j.jour(), banque, type, agios, j.resultat().baseCalcul(), j.resultat(), j.tva(), j.ttc(), marche);
            }
            persisterTotaux(agios, false, totalHT, totalTVA, totalTTC, joursAvecEncours);
            if (agios.estMembreDUnGroupe()) {
                groupesARafraichir.add(agios.getAgiosGroupeId());
            }

            log.info("{} — {} {}/{} marché {} : HT={} TVA={} TTC={} | {}/{} jours avec encours",
                    type, banque.getNom(), num, annee, marche.getNumero(), totalHT, totalTVA, totalTTC, joursAvecEncours, nbJours);
        }
        // Le calculé d'une fusion à payer suit celui de ses agios de marché.
        groupesARafraichir.forEach(fusionService::actualiserCalcule);
    }

    /**
     * Retourne le solde de départ du trimestre = {@code soldeDebut} du premier
     * rapprochement mensuel du trimestre (solde comptable avant toute transaction
     * du trimestre).
     */
    private BigDecimal getSoldeDebutTrimestre(Long banqueId, int trimNum, int annee) {
        int premierMois = (trimNum - 1) * 3 + 1;
        YearMonth moisDebut = YearMonth.of(annee, premierMois);
        return rapprochementRepository
                .findByBanqueIdAndDateRapprochement(banqueId, moisDebut)
                .map(Rapprochement::getSoldeDebut)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Rapprochement introuvable pour la banque " + banqueId
                        + " — période : " + moisDebut));
    }

    /**
     * Charge toutes les transactions appartenant aux rapprochements
     * des 3 mois du trimestre. L'application par dateValeur reste
     * à la charge de la boucle journalière.
     */
    private List<Transaction> chargerTransactionsParRapprochement(Long banqueId, int trimNum, int annee) {
        List<Long> rapprochementIds = getMoisDuTrimestre(trimNum, annee).stream()
                .map(mois -> rapprochementRepository.findByBanqueIdAndDateRapprochement(banqueId, mois))
                .filter(Optional::isPresent)
                .map(opt -> opt.get().getId())
                .collect(Collectors.toList());

        if (rapprochementIds.isEmpty()) {
            log.warn("Aucun rapprochement trouvé pour banque {} T{}/{}", banqueId, trimNum, annee);
            return Collections.emptyList();
        }

        return transactionRepository.findAll(
                (root, query, cb) -> root.get("rapprochement").get("id").in(rapprochementIds));
    }

    /**
     * Retourne les 3 YearMonth correspondant au trimestre donné.
     * T1=[Jan,Fév,Mar] | T2=[Avr,Mai,Jun] | T3=[Jul,Aoû,Sep] | T4=[Oct,Nov,Déc]
     */
    private List<YearMonth> getMoisDuTrimestre(int trimNum, int annee) {
        int premierMois = (trimNum - 1) * 3 + 1;
        return List.of(
                YearMonth.of(annee, premierMois),
                YearMonth.of(annee, premierMois + 1),
                YearMonth.of(annee, premierMois + 2)
        );
    }

    /**
     * Crée ou met à jour un enregistrement journalier.
     *
     * @param solde   solde comptable (flux FC) ou encours préfinancement (flux multi-marché)
     * @param marche  marché rattaché (null pour FC, non-null pour préfinancement)
     */
    private void enregistrerJournalier(LocalDate jour, Banque banque, TypeAgios type, Agios agios, BigDecimal solde,
                                       ResultatJournalier resultat, BigDecimal tva, BigDecimal ttc,
                                       Marche marche) {

        AgiosJournalier aj = (marche == null)
                ? agiosJournalierRepository
                        .findByDateValeurAndBanqueIdAndTypeAgiosAndMarcheIsNull(jour, banque.getId(), type)
                        .orElse(new AgiosJournalier())
                : agiosJournalierRepository
                        .findByDateValeurAndBanqueIdAndTypeAgiosAndMarcheId(jour, banque.getId(), type, marche.getId())
                        .orElse(new AgiosJournalier());

        aj.setDateValeur(jour);
        aj.setBanque(banque);
        aj.setTypeAgios(type);
        aj.setAgios(agios);
        aj.setMarche(marche);
        aj.setSoldeJournalier(solde);
        aj.setBaseCalcul(resultat.baseCalcul());
        aj.setTauxApplique(resultat.tauxApplique());
        aj.setAgiosHT(resultat.agiosHT());
        aj.setTva(tva);
        aj.setAgiosTTC(ttc);
        aj.setDateCalcul(OffsetDateTime.now(ZONE_MAROC));
        aj.setNbRecalculs(aj.getNbRecalculs() + 1);
        aj.setMetadata(resultat.metadata());

        agiosJournalierRepository.save(aj);
    }


    /**
     * Crée l'agios PREVU qui porte une période sans agios ni période calculée (GBAN-19, décision HMAYDA 21/11/2026) :
     * « AGIOS / FACILITÉ DE CAISSE T4 2026 », ou pour un marché (GBAN-92, décision HMAYDA 03/12/2026)
     * « AGIOS / DROITS CONSTATÉS T4 2026 – HZ/18/2025 » ou « AGIOS / FACTORING 11/2026 – M-12 », sans facturé, calculé à
     * zéro jusqu'au premier calcul.
     */
    private Agios creerAgiosPrevu(Banque banque, TypeAgios type, int trimNum, int annee, Marche marche) {
        boolean mensuel = type.getPeriodeCalcul() == PeriodeCalculAgios.MENSUEL;
        String periode = mensuel ? String.format("%02d/%d", trimNum, annee) : "T" + trimNum + " " + annee;
        String libelle = "AGIOS / " + type.getLibelle().toUpperCase(Locale.FRANCE) + " " + periode
                + (marche != null ? " – " + marche.getNumero() : "");
        Agios agios = new Agios();
        agios.setBanque(banque);
        agios.setMarche(marche);
        agios.setStatus(Status.PREVU);
        agios.setTypeAgios(type);
        agios.setPeriodicite(mensuel ? "MENSUEL" : "TRIMESTRIEL");
        agios.setPeriodeNumero(trimNum);
        agios.setAnnee(annee);
        agios.setLibelle(libelle);
        agios.setObservation(marche == null ? libelle
                : ObservationAgiosMarche.pour(type, agios.getPeriodicite(), trimNum, annee, List.of(marche.getNumero())));
        agios.setDateEmission(LocalDate.now(ZONE_MAROC));
        agios.setMontantCalcule(BigDecimal.ZERO);
        return agiosRepository.save(agios);
    }

    /**
     * Enregistre le montant calculé de l'agios : seul le calculé évolue, le facturé est saisi au rapprochement. Un agios
     * créé par le calcul dont la période est vide (aucun jour avec encours, 0 DH) n'est pas conservé.
     */
    private void persisterTotaux(Agios agios, boolean agiosCree, BigDecimal totalHT, BigDecimal totalTVA,
                                 BigDecimal totalTTC, int nbJoursCalcules) {
        if (agiosCree && nbJoursCalcules == 0 && totalTTC.signum() == 0) {
            agiosJournalierRepository.deleteAll(agiosJournalierRepository.findByAgiosId(agios.getId()));
            agiosRepository.delete(agios);
            log.info("{} — banque {} période {}/{} vide : agios non conservé",
                    agios.getTypeAgios(), agios.getBanque().getNom(), agios.getPeriodeNumero(), agios.getAnnee());
            return;
        }
        agios.setMontantCalcule(totalTTC);
        agiosRepository.save(agios);
    }


    // --- Utilitaires trimestre / période ---

    private int trimestreDeLaDate(LocalDate d) { return (d.getMonthValue() - 1) / 3 + 1; }
    private LocalDate debutDuTrimestrePourNumero(int t, int a) { return LocalDate.of(a, (t - 1) * 3 + 1, 1); }
    private LocalDate finDuTrimestrePourNumero(int t, int a)   { return LocalDate.of(a, t * 3, 1).plusMonths(1).minusDays(1); }

    /**
     * Retourne le numéro de période courante selon la périodicité du type :
     * – TRIMESTRIEL → numéro de trimestre (1–4)
     * – MENSUEL     → numéro de mois (1–12)
     */
    private int periodeActuelle(TypeAgios type, LocalDate date) {
        return type.getPeriodeCalcul() == PeriodeCalculAgios.MENSUEL
                ? date.getMonthValue()
                : trimestreDeLaDate(date);
    }

    /**
     * Date de début de période selon la périodicité :
     * – TRIMESTRIEL → 1er jour du trimestre
     * – MENSUEL     → 1er jour du mois
     */
    private LocalDate debutDePeriode(int num, int annee, PeriodeCalculAgios periode) {
        return periode == PeriodeCalculAgios.MENSUEL
                ? LocalDate.of(annee, num, 1)
                : debutDuTrimestrePourNumero(num, annee);
    }

    /**
     * Date de fin de période selon la périodicité :
     * – TRIMESTRIEL → dernier jour du trimestre
     * – MENSUEL     → dernier jour du mois
     */
    private LocalDate finDePeriode(int num, int annee, PeriodeCalculAgios periode) {
        return periode == PeriodeCalculAgios.MENSUEL
                ? YearMonth.of(annee, num).atEndOfMonth()
                : finDuTrimestrePourNumero(num, annee);
    }

    /**
     * Libellé d'une période — "M9/2026" pour {@link TypeAgios#FACTORING} (mensuel : numéro de mois 1-12),
     * "T3/2026" pour les autres types (trimestriel). Ne jamais préfixer "T" pour Factoring, sous peine d'afficher des
     * valeurs impossibles comme "T9".
     */
    private String libellePeriode(TypeAgios type, int trimestreOuMois, int annee) {
        if (type == TypeAgios.FACTORING) {
            return "M" + trimestreOuMois + "/" + annee;
        }
        return "T" + trimestreOuMois + "/" + annee;
    }
}
