package staport.finance.gBanque.Agios.service.prefinancement;

import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import staport.finance.gBanque.Agios.entities.Agios;
import staport.finance.gBanque.Agios.enums.TypeAgios;
import staport.finance.gBanque.Agios.repository.AgiosRepository;
import staport.finance.gBanque.Agios.service.calculateurs.EscompteLcnCalcul;
import staport.finance.gBanque.Agios.service.calculateurs.PrefinancementTauxResolver;
import staport.finance.gBanque.Bank.enums.ModeAgiosPrefinancement;
import staport.finance.gBanque.audit.AuditOperation;
import staport.finance.gBanque.audit.AuditableAction;
import staport.finance.gBanque.exception.customExceptions.ValidationException;
import staport.finance.gBanque.marches.entities.Marche;
import staport.finance.gBanque.prefinancement.entities.Prefinancement;
import staport.finance.gBanque.prefinancement.enums.Status;
import staport.finance.gBanque.prefinancement.enums.Type;
import staport.finance.gBanque.prefinancement.services.PrefinancementReader;
import staport.finance.gBanque.transactions.enums.TransactionSource;
import staport.finance.gBanque.transactions.service.TransactionReader;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.Locale;

/**
 * Mode « par remboursement » (BMCI) : la banque facture les intérêts à l'arrivée de chaque remboursement. Un agios
 * individuel est créé à la validation du remboursement, avec son propre calcul.
 *
 * <p>Calcul : {@code montant remboursé × taux annuel × jours / 36000}, où les jours vont de la date de la dernière
 * opération payée du marché (déblocage ou remboursement antérieur, jour exclu) jusqu'à la date du remboursement
 * (jour inclus). La TVA est saisie au rapprochement, comme pour l'escompte LCN.</p>
 */
@Component
public class PrefinancementParRemboursementStrategie implements PrefinancementAgiosStrategie {

    public static final String PERIODICITE = "PAR_REMBOURSEMENT";
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final int LIBELLE_MAX = 150;

    private final AgiosRepository repository;
    private final TransactionReader transactionReader;
    private final PrefinancementReader prefinancementReader;
    private final PrefinancementTauxResolver tauxResolver;

    public PrefinancementParRemboursementStrategie(AgiosRepository repository, TransactionReader transactionReader,
                                                   PrefinancementReader prefinancementReader,
                                                   @Lazy PrefinancementTauxResolver tauxResolver) {
        this.repository = repository;
        this.transactionReader = transactionReader;
        this.prefinancementReader = prefinancementReader;
        this.tauxResolver = tauxResolver;
    }

    @Override
    public ModeAgiosPrefinancement mode() {
        return ModeAgiosPrefinancement.PAR_REMBOURSEMENT;
    }

    @Override
    public boolean calculTrimestriel() {
        return false;
    }

    @Override
    @Transactional
    @AuditableAction(operation = AuditOperation.CREATE, entity = Agios.class)
    public Long remboursementValide(Prefinancement remboursement) {
        if (remboursement.getType() != Type.REMBOURSEMENT) {
            return null;
        }
        if (repository.findByPrefinancementId(remboursement.getId()).isPresent()) {
            throw new ValidationException("Un agios est déjà lié à ce remboursement ; aucun doublon ne peut être créé.");
        }
        Marche marche = remboursement.getMarche();
        BigDecimal taux = tauxResolver.resoudre(marche).orElseThrow(() -> new ValidationException(
                "Aucune ligne de préfinancement active pour le marché " + marche.getNom()
                        + " : renseignez-la avant de valider ce remboursement."));

        Agios a = new Agios();
        a.setPrefinancementId(remboursement.getId());
        a.setBanque(marche.getBanque());
        a.setTypeAgios(TypeAgios.PREFINANCEMENT);
        a.setPeriodicite(PERIODICITE);
        a.setTauxAnnuel(taux);
        a.setStatus(Status.PREVU);
        appliquerCalcul(a, remboursement, marche);
        return repository.save(a).getId();
    }

    @Override
    @Transactional
    @AuditableAction(operation = AuditOperation.UPDATE, entity = Agios.class)
    public Long remboursementModifie(Prefinancement remboursement) {
        if (remboursement.getType() != Type.REMBOURSEMENT) {
            return null;
        }
        var existant = repository.findByPrefinancementIdForUpdate(remboursement.getId());
        if (existant.isEmpty()) {
            return null;
        }
        Agios a = existant.get();
        boolean transactionLiee = transactionReader.existe(TransactionSource.AGIOS, a.getId());
        boolean facture = a.getStatus() == Status.PAYE && a.getMontantFacture() != null;
        boolean enAttente = a.getStatus() == Status.PREVU && a.getMontantFacture() == null;
        if ((!facture && !enAttente) || transactionLiee != facture) {
            throw new ValidationException("L'agios " + a.getId() + " et sa transaction sont incohérents. Corrigez cette anomalie avant de modifier le remboursement.");
        }
        appliquerCalcul(a, remboursement, remboursement.getMarche());
        repository.save(a);
        return a.getId();
    }

    @Override
    @Transactional
    @AuditableAction(operation = AuditOperation.DELETE, entity = Agios.class)
    public Long remboursementAnnule(Prefinancement remboursement) {
        var existant = repository.findByPrefinancementIdForUpdate(remboursement.getId());
        if (existant.isEmpty()) {
            return null;
        }
        Agios a = existant.get();
        if (a.getStatus() == Status.PAYE || a.getMontantFacture() != null
                || transactionReader.existe(TransactionSource.AGIOS, a.getId())) {
            throw new ValidationException("Ce remboursement possède un agios déjà rapproché. Annulez d'abord la transaction de l'agios " + a.getId() + ", puis annulez la transaction du remboursement.");
        }
        if (repository.existsByAgiosPrincipalId(a.getId())) {
            throw new ValidationException("L'agios " + a.getId() + " de ce remboursement a des compléments : supprimez-les d'abord, puis annulez la transaction du remboursement.");
        }
        repository.delete(a);
        return a.getId();
    }

    /** Recalcule l'agios d'après la date de valeur du remboursement ; libellé et observation suivent tant qu'il n'est pas facturé. */
    private void appliquerCalcul(Agios a, Prefinancement remboursement, Marche marche) {
        LocalDate date = remboursement.getDateValeur();
        BigDecimal montant = remboursement.getMontant();
        if (date == null) {
            throw new ValidationException("La date de valeur du remboursement est obligatoire pour calculer ses agios.");
        }
        if (montant == null || montant.signum() <= 0) {
            throw new ValidationException("Le montant du remboursement doit être supérieur à zéro.");
        }
        LocalDate depart = prefinancementReader.dernierePaiementAvant(marche, date).orElseThrow(() -> new ValidationException(
                "Aucune opération payée n'est antérieure à ce remboursement sur le marché " + marche.getNom()
                        + " : impossible de déterminer la période des intérêts."));

        if (a.getTauxTvaCalcul() == null) {
            a.setTauxTvaCalcul(EscompteLcnCalcul.TVA_PAR_DEFAUT);
        }
        // jours = date du remboursement − date de départ (départ exclu, remboursement inclus)
        var resultat = EscompteLcnCalcul.calculer(montant, a.getTauxAnnuel(), a.getTauxTvaCalcul(), depart.plusDays(1), date);

        a.setAnnee(date.getYear());
        a.setDateEmission(date);
        a.setMontantCalculeHt(resultat.interetsHt());
        a.setMontantCalcule(resultat.totalTtc());
        if (a.getMontantFacture() == null) {
            a.setLibelle(libelle(a, marche, date));
            a.setObservation(String.format(Locale.FRANCE,
                    "Agios du remboursement de préfinancement du %s (%.2f DH, marché %s – %s, %d jours du %s au %s)",
                    DATE.format(date), montant, marche.getNumero(), marche.getNom(), ChronoUnit.DAYS.between(depart, date),
                    DATE.format(depart.plusDays(1)), DATE.format(date)));
        }
    }

    private static String libelle(Agios a, Marche marche, LocalDate date) {
        String libelle = "Agios préfinancement " + a.getBanque().getNom() + " – remboursement du " + DATE.format(date)
                + " – " + marche.getNom();
        return libelle.length() <= LIBELLE_MAX ? libelle : libelle.substring(0, LIBELLE_MAX);
    }
}
