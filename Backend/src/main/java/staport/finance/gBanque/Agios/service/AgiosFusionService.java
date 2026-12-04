package staport.finance.gBanque.Agios.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import staport.finance.gBanque.Agios.entities.Agios;
import staport.finance.gBanque.Agios.enums.PeriodeCalculAgios;
import staport.finance.gBanque.Agios.exceptions.AgiosBusinessException;
import staport.finance.gBanque.Agios.exceptions.AgiosNotFoundException;
import staport.finance.gBanque.Agios.repository.AgiosRepository;
import staport.finance.gBanque.audit.AuditOperation;
import staport.finance.gBanque.audit.AuditableAction;
import staport.finance.gBanque.prefinancement.enums.Status;
import staport.finance.gBanque.transactions.enums.TransactionSource;
import staport.finance.gBanque.transactions.service.GardeLienTransactionService;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Fusion d'agios de marché (GBAN-93, décision HMAYDA du 03/12/2026) : des agios à payer du préfinancement trimestriel,
 * des droits constatés ou du factoring, de la même banque, du même type et de la même période, sont regroupés sous un
 * agios « groupe » sans marché. Le groupe est payé au rapprochement par une seule transaction, avec un seul facturé ;
 * son calculé est la somme des calculés de ses membres, qui restent visibles et gardent leur détail. La défusion libère
 * les membres tant que le groupe n'est pas payé.
 */
@Service
public class AgiosFusionService {

    private static final Logger log = LoggerFactory.getLogger(AgiosFusionService.class);
    private static final int LIBELLE_MAX = 150;

    private final AgiosRepository agiosRepository;
    private final GardeLienTransactionService gardeLienTransaction;

    public AgiosFusionService(AgiosRepository agiosRepository, GardeLienTransactionService gardeLienTransaction) {
        this.agiosRepository = agiosRepository;
        this.gardeLienTransaction = gardeLienTransaction;
    }

    /** Fusionne les agios de marché donnés dans un nouveau groupe et renvoie ce groupe. */
    @AuditableAction(operation = AuditOperation.CREATE, entity = Agios.class)
    @Transactional
    public Agios fusionner(Collection<Long> ids) {
        Set<Long> distincts = new LinkedHashSet<>(ids == null ? List.of() : ids);
        distincts.remove(null);
        if (distincts.size() < 2) {
            throw new AgiosBusinessException("Choisissez au moins deux agios de marché à fusionner.");
        }
        List<Agios> membres = agiosRepository.findAllByIdForUpdate(distincts);
        if (membres.size() != distincts.size()) {
            Set<Long> trouves = membres.stream().map(Agios::getId).collect(Collectors.toSet());
            distincts.removeAll(trouves);
            throw new AgiosNotFoundException(distincts.iterator().next());
        }
        for (Agios a : membres) {
            if (a.getMarche() == null || a.estComplement()) {
                throw new AgiosBusinessException("L'agios " + a.getId() + " n'est pas un agios de marché : seuls les agios de "
                        + "marché du préfinancement, des droits constatés et du factoring se fusionnent.");
            }
            if (a.getStatus() != Status.PREVU) {
                throw new AgiosBusinessException("L'agios " + a.getId() + " est déjà payé : seuls des agios à payer se fusionnent.");
            }
            if (a.estMembreDUnGroupe()) {
                throw new AgiosBusinessException("L'agios " + a.getId() + " est déjà fusionné dans l'agios " + a.getAgiosGroupeId()
                        + " : défusionnez-le d'abord.");
            }
        }
        Agios reference = membres.get(0);
        boolean memePeriode = membres.stream().allMatch(a ->
                a.getBanque().getId().equals(reference.getBanque().getId())
                        && a.getTypeAgios() == reference.getTypeAgios()
                        && Objects.equals(a.getPeriodeNumero(), reference.getPeriodeNumero())
                        && Objects.equals(a.getAnnee(), reference.getAnnee()));
        if (!memePeriode) {
            throw new AgiosBusinessException("Seuls des agios de la même banque, du même type et de la même période se fusionnent.");
        }

        List<Agios> parMarche = membres.stream()
                .sorted(Comparator.comparing((Agios a) -> a.getMarche().getNumero()).thenComparing(Agios::getId))
                .toList();
        Agios groupe = new Agios();
        groupe.setGroupe(true);
        groupe.setBanque(reference.getBanque());
        groupe.setTypeAgios(reference.getTypeAgios());
        groupe.setPeriodicite(reference.getPeriodicite());
        groupe.setPeriodeNumero(reference.getPeriodeNumero());
        groupe.setAnnee(reference.getAnnee());
        groupe.setStatus(Status.PREVU);
        groupe.setDateEmission(parMarche.stream().map(Agios::getDateEmission).filter(Objects::nonNull)
                .min(LocalDate::compareTo).orElse(null));
        String libelle = libelleGroupe(reference, parMarche.stream().map(a -> a.getMarche().getNumero()).toList());
        groupe.setLibelle(libelle);
        groupe.setObservation(ObservationAgiosMarche.pour(reference.getTypeAgios(), reference.getPeriodicite(),
                reference.getPeriodeNumero(), reference.getAnnee(), parMarche.stream().map(a -> a.getMarche().getNumero()).toList()));
        groupe.setMontantCalcule(sommeCalcules(parMarche));
        Agios enregistre = agiosRepository.save(groupe);

        parMarche.forEach(a -> a.setAgiosGroupeId(enregistre.getId()));
        agiosRepository.saveAll(parMarche);
        log.info("Agios {} : fusion des agios {}", enregistre.getId(), distincts);
        return enregistre;
    }

    /** Défusionne un groupe à payer : ses agios de marché redeviennent indépendants et le groupe est supprimé. */
    @AuditableAction(operation = AuditOperation.DELETE, entity = Agios.class)
    @Transactional
    public void defusionner(Long groupeId) {
        Agios groupe = agiosRepository.findByIdForUpdate(groupeId).orElseThrow(() -> new AgiosNotFoundException(groupeId));
        if (!groupe.isGroupe()) {
            throw new AgiosBusinessException("L'agios " + groupeId + " n'est pas une fusion d'agios.");
        }
        if (groupe.getStatus() == Status.PAYE) {
            throw new AgiosBusinessException("La fusion " + groupeId + " est payée : annulez d'abord son rapprochement pour la défusionner.");
        }
        if (agiosRepository.existsByAgiosPrincipalId(groupeId)) {
            throw new AgiosBusinessException("La fusion " + groupeId + " a des compléments : supprimez-les d'abord.");
        }
        gardeLienTransaction.exigerSansTransaction(Set.of(TransactionSource.AGIOS), groupeId);
        List<Agios> membres = agiosRepository.findMembresDuGroupe(groupeId);
        membres.forEach(a -> a.setAgiosGroupeId(null));
        agiosRepository.saveAll(membres);
        agiosRepository.flush();
        agiosRepository.delete(groupe);
        log.info("Agios {} : fusion défaite, agios libérés {}", groupeId, membres.stream().map(Agios::getId).toList());
    }

    /**
     * Groupes d'agios de marché qui peuvent être fusionnés (décision HMAYDA du 04/12/2026) : agios à payer, ni fusionnés
     * ni compléments, d'une même banque, d'un même type et d'une même période, au moins deux par groupe ; période la plus
     * récente d'abord, puis par banque. Un agios seul dans sa période n'y figure pas.
     */
    @Transactional(readOnly = true)
    public List<List<Agios>> candidats() {
        Map<String, List<Agios>> parPeriode = agiosRepository.findAgiosDeMarcheFusionnables(Status.PREVU).stream()
                .collect(Collectors.groupingBy(a -> a.getBanque().getId() + "|" + a.getTypeAgios() + "|" + a.getAnnee()
                        + "|" + a.getPeriodeNumero(), LinkedHashMap::new, Collectors.toList()));
        return parPeriode.values().stream()
                .filter(agios -> agios.size() > 1)
                .sorted(Comparator.comparing((List<Agios> g) -> g.get(0).getAnnee(), Comparator.reverseOrder())
                        .thenComparing(g -> g.get(0).getPeriodeNumero(), Comparator.reverseOrder())
                        .thenComparing(g -> g.get(0).getBanque().getNom())
                        .thenComparing(g -> g.get(0).getTypeAgios()))
                .toList();
    }

    /** Agios de marché fusionnés dans un groupe, par numéro de marché. */
    @Transactional(readOnly = true)
    public List<Agios> membres(Long groupeId) {
        return agiosRepository.findMembresDuGroupe(groupeId);
    }

    /** Recalcule le calculé d'un groupe à payer : somme des calculés de ses membres (après le calcul de nuit). */
    @Transactional
    public void actualiserCalcule(Long groupeId) {
        agiosRepository.findById(groupeId).ifPresent(groupe -> {
            if (groupe.getStatus() == Status.PAYE) return;
            groupe.setMontantCalcule(sommeCalcules(agiosRepository.findMembresDuGroupe(groupeId)));
            agiosRepository.save(groupe);
        });
    }

    /**
     * Répercute sur les membres le paiement, l'annulation ou la correction des dates de la transaction du groupe : statut
     * et dates de valeur et d'opération ; le facturé reste porté par le groupe.
     */
    @Transactional
    public void repercuterSurLesMembres(Agios groupe) {
        if (!groupe.isGroupe()) return;
        List<Agios> membres = agiosRepository.findMembresDuGroupe(groupe.getId());
        membres.forEach(a -> {
            a.setStatus(groupe.getStatus());
            a.setDateValeur(groupe.getDateValeur());
            a.setDateOperation(groupe.getDateOperation());
        });
        agiosRepository.saveAll(membres);
    }

    private static BigDecimal sommeCalcules(List<Agios> agios) {
        return agios.stream().map(Agios::getMontantCalcule).filter(Objects::nonNull).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /** « AGIOS / DROITS CONSTATÉS T4 2026 – FUSION HZ/18/2025, M-B », tronqué à la longueur du libellé. */
    private static String libelleGroupe(Agios reference, List<String> numerosMarches) {
        String periode = PeriodeCalculAgios.MENSUEL.name().equals(reference.getPeriodicite())
                ? String.format("%02d/%d", reference.getPeriodeNumero(), reference.getAnnee())
                : "T" + reference.getPeriodeNumero() + " " + reference.getAnnee();
        String libelle = "AGIOS / " + reference.getTypeAgios().getLibelle().toUpperCase(Locale.FRANCE) + " " + periode
                + " – FUSION " + String.join(", ", numerosMarches);
        return libelle.length() <= LIBELLE_MAX ? libelle : libelle.substring(0, LIBELLE_MAX - 1) + "…";
    }
}
