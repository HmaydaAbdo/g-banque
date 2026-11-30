package staport.finance.gBanque.Agios.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.format.DateTimeFormatter;
import java.util.Collection;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import staport.finance.gBanque.Agios.entities.Agios;
import staport.finance.gBanque.Agios.enums.PeriodeCalculAgios;
import staport.finance.gBanque.Agios.enums.TypeAgios;
import staport.finance.gBanque.Agios.repository.AgiosRepository;
import staport.finance.gBanque.Agios.service.calculateurs.CreditSpotAgiosCalcul;
import staport.finance.gBanque.Agios.service.calculateurs.EscompteLcnCalcul;
import staport.finance.gBanque.Bank.entities.Banque;
import staport.finance.gBanque.audit.AuditOperation;
import staport.finance.gBanque.audit.AuditableAction;
import staport.finance.gBanque.exception.customExceptions.ValidationException;
import staport.finance.gBanque.prefinancement.enums.Status;
import staport.finance.gBanque.reports.utils.MontantFormatter;
import staport.finance.gBanque.transactions.enums.TransactionSource;
import staport.finance.gBanque.transactions.service.TransactionReader;

/**
 * Agios individuels des remboursements de crédit spot (GBAN-70, GBAN-87). Le crédit spot fournit le calcul de chaque
 * remboursement, payé ou prévu ({@link CreditSpotAgiosCalcul}) ; ce service crée l'agios qui manque (« À payer » dès le
 * remboursement prévu : c'est l'agios prévisionnel, daté de l'émission du remboursement), recalcule celui qui n'est pas
 * encore rapproché et laisse figé celui qui l'est. La TVA réelle est saisie au rapprochement de l'agios, comme pour
 * l'escompte de LCN ; ce rapprochement attend le paiement du remboursement.
 */
@Service
public class AgiosCreditSpotService {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final int LIBELLE_MAX = 150;
    private static final int OBSERVATION_MAX = 500;

    /** Calcul d'un remboursement (payé ou prévu), avec la banque et le taux de son crédit. */
    public record Donnees(Long creditId, Banque banque, BigDecimal tauxAnnuel, CreditSpotAgiosCalcul.Resultat calcul) { }

    /** Remboursement dont l'agios doit disparaître (suppression du remboursement, annulation de sa transaction). */
    public record ReferenceRemboursement(Long id) { }

    /** Agios d'un remboursement tel qu'affiché dans la liste des remboursements. */
    public record AgiosRemboursement(Long agiosId, BigDecimal montantTtc, boolean rapproche) { }

    private final AgiosRepository repository;
    private final TransactionReader transactionReader;

    public AgiosCreditSpotService(AgiosRepository repository, TransactionReader transactionReader) {
        this.repository = repository;
        this.transactionReader = transactionReader;
    }

    /** Vrai si le remboursement a déjà son agios. */
    @Transactional(readOnly = true)
    public boolean existe(Long remboursementId) {
        return repository.existsByRemboursementCreditSpotId(remboursementId);
    }

    @Transactional
    @AuditableAction(operation = AuditOperation.CREATE, entity = Agios.class)
    public Long creer(Donnees d) {
        Agios a = new Agios();
        a.setRemboursementCreditSpotId(d.calcul().remboursement().id());
        a.setTypeAgios(TypeAgios.CREDIT_SPOT);
        a.setPeriodicite(PeriodeCalculAgios.PAR_REMBOURSEMENT.name());
        a.setTauxTvaCalcul(EscompteLcnCalcul.TVA_PAR_DEFAUT);
        a.setStatus(Status.PREVU);
        appliquer(a, d);
        return repository.save(a).getId();
    }

    /**
     * Recalcule l'agios d'un remboursement tant qu'il n'est pas rapproché ; un agios rapproché reste figé. Renvoie l'agios
     * modifié, ou {@code null} s'il est figé ou que le calcul ne change rien.
     */
    @Transactional
    @AuditableAction(operation = AuditOperation.UPDATE, entity = Agios.class)
    public Long recalculer(Donnees d) {
        var existant = repository.findByRemboursementCreditSpotIdForUpdate(d.calcul().remboursement().id());
        if (existant.isEmpty()) {
            return null;
        }
        Agios a = existant.get();
        if (rapproche(a)) {
            return null;
        }
        BigDecimal ttcAvant = a.getMontantCalcule();
        BigDecimal tauxAvant = a.getTauxAnnuel();
        String libelleAvant = a.getLibelle();
        String observationAvant = a.getObservation();
        appliquer(a, d);
        if (Objects.equals(ttcAvant, a.getMontantCalcule()) && Objects.equals(tauxAvant, a.getTauxAnnuel())
                && Objects.equals(libelleAvant, a.getLibelle()) && Objects.equals(observationAvant, a.getObservation())) {
            return null;
        }
        repository.save(a);
        return a.getId();
    }

    /**
     * Supprime l'agios d'un remboursement dont la transaction est annulée. Refusé si l'agios est rapproché ou a des
     * compléments : leurs transactions s'annulent d'abord.
     */
    @Transactional
    @AuditableAction(operation = AuditOperation.DELETE, entity = Agios.class)
    public Long supprimerSiNonFacture(ReferenceRemboursement reference) {
        var existant = repository.findByRemboursementCreditSpotIdForUpdate(reference.id());
        if (existant.isEmpty()) {
            return null;
        }
        Agios a = existant.get();
        if (rapproche(a)) {
            throw new ValidationException("Ce remboursement possède un agios déjà rapproché. Annulez d'abord la transaction de l'agios "
                    + a.getId() + ", puis annulez la transaction du remboursement.");
        }
        if (repository.existsByAgiosPrincipalId(a.getId())) {
            throw new ValidationException("L'agios " + a.getId() + " de ce remboursement a des compléments : supprimez-les d'abord, "
                    + "puis annulez la transaction du remboursement.");
        }
        repository.delete(a);
        return a.getId();
    }

    /** Agios des remboursements donnés : montant TTC facturé s'il est rapproché, calculé sinon. */
    @Transactional(readOnly = true)
    public Map<Long, AgiosRemboursement> parRemboursement(Collection<Long> remboursementIds) {
        if (remboursementIds.isEmpty()) {
            return Map.of();
        }
        return repository.findByRemboursementCreditSpotIdIn(remboursementIds).stream()
                .collect(Collectors.toMap(Agios::getRemboursementCreditSpotId, a -> new AgiosRemboursement(a.getId(),
                        a.getMontantFacture() != null ? a.getMontantFacture() : a.getMontantCalcule(),
                        a.getStatus() == Status.PAYE)));
    }

    private boolean rapproche(Agios a) {
        return a.getStatus() == Status.PAYE || a.getMontantFacture() != null
                || transactionReader.existe(TransactionSource.AGIOS, a.getId());
    }

    private static void appliquer(Agios a, Donnees d) {
        CreditSpotAgiosCalcul.Resultat calcul = d.calcul();
        var remboursement = calcul.remboursement();
        BigDecimal tva = calcul.interetsHt().multiply(a.getTauxTvaCalcul()).divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
        a.setBanque(d.banque());
        a.setTauxAnnuel(d.tauxAnnuel());
        a.setAnnee(remboursement.date().getYear());
        a.setDateEmission(remboursement.date());
        a.setMontantCalculeHt(calcul.interetsHt());
        a.setMontantCalcule(calcul.interetsHt().add(tva));
        a.setLibelle(tronquer("Agios crédit spot " + d.banque().getNom() + " – remboursement du "
                + DATE.format(remboursement.date()) + " – crédit n° " + d.creditId(), LIBELLE_MAX));
        a.setObservation(tronquer(observation(d), OBSERVATION_MAX));
    }

    private static String observation(Donnees d) {
        var remboursement = d.calcul().remboursement();
        String parts = d.calcul().parts().stream()
                .map(p -> MontantFormatter.format(p.montant()) + " DH du déblocage du " + DATE.format(p.dateDeblocage())
                        + " sur " + p.jours() + " jours")
                .collect(Collectors.joining(" ; "));
        return "Agios du remboursement de crédit spot du " + DATE.format(remboursement.date()) + " ("
                + MontantFormatter.format(remboursement.montant()) + " DH, crédit n° " + d.creditId() + ", taux "
                + d.tauxAnnuel().stripTrailingZeros().toPlainString().replace('.', ',') + " %) : " + parts;
    }

    private static String tronquer(String texte, int max) {
        return texte.length() <= max ? texte : texte.substring(0, max);
    }
}
