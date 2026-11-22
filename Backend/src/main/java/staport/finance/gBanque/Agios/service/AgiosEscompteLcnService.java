package staport.finance.gBanque.Agios.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import staport.finance.gBanque.Agios.entities.Agios;
import staport.finance.gBanque.Agios.enums.TypeAgios;
import staport.finance.gBanque.Agios.repository.AgiosRepository;
import staport.finance.gBanque.Agios.service.calculateurs.EscompteLcnCalcul;
import staport.finance.gBanque.Bank.entities.Banque;
import staport.finance.gBanque.exception.customExceptions.ValidationException;
import staport.finance.gBanque.prefinancement.enums.Status;
import staport.finance.gBanque.transactions.enums.TransactionSource;
import staport.finance.gBanque.transactions.service.TransactionReader;
import staport.finance.gBanque.audit.AuditableAction;
import staport.finance.gBanque.audit.AuditOperation;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Gestion de l'agios individuel créé par le rapprochement d'une LCN escomptée. */
@Service
public class AgiosEscompteLcnService {
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    public record Donnees(Long lcnId, String numero, Banque banque, BigDecimal montant,
                          BigDecimal taux, LocalDate dateValeur, LocalDate echeance) { }
    public record ReferenceLcn(Long id) { }

    private final AgiosRepository repository;
    private final TransactionReader transactionReader;

    public AgiosEscompteLcnService(AgiosRepository repository, TransactionReader transactionReader) {
        this.repository = repository;
        this.transactionReader = transactionReader;
    }

    @Transactional
    @AuditableAction(operation = AuditOperation.CREATE, entity = Agios.class)
    public Long creer(Donnees d) {
        verifierDonnees(d);
        if (repository.findByLcnId(d.lcnId()).isPresent()) {
            throw new ValidationException("Un agios est déjà lié à cette LCN ; aucun doublon ne peut être créé.");
        }
        Agios a = new Agios();
        a.setLcnId(d.lcnId());
        a.setBanque(d.banque());
        a.setTypeAgios(TypeAgios.ESCOMPTE_LCN);
        a.setPeriodicite("PAR_LCN");
        a.setTauxAnnuel(d.taux());
        a.setLibelle("Agios escompte LCN n° " + d.numero() + " – " + d.banque().getNom());
        a.setObservation(String.format(Locale.FRANCE, "Agios de l'escompte de la LCN n° %s (%,.2f DH, du %s au %s)",
                d.numero(), d.montant(), DATE.format(d.dateValeur()), DATE.format(d.echeance())));
        a.setStatus(Status.PREVU);
        appliquerCalcul(a, d);
        return repository.save(a).getId();
    }

    @Transactional
    @AuditableAction(operation = AuditOperation.UPDATE, entity = Agios.class)
    public Long synchroniser(Donnees d) {
        var existant = repository.findByLcnIdForUpdate(d.lcnId());
        if (existant.isEmpty()) return null;
        Agios a = existant.get();
            boolean transactionLiee = transactionReader.existe(TransactionSource.AGIOS, a.getId());
            boolean facture = a.getStatus() == Status.PAYE && a.getMontantFacture() != null;
            boolean enAttente = a.getStatus() == Status.PREVU && a.getMontantFacture() == null;
            if ((!facture && !enAttente) || transactionLiee != facture) {
                throw new ValidationException("L'agios " + a.getId() + " et sa transaction sont incohérents. Corrigez cette anomalie avant de modifier la LCN.");
            }
            Donnees originales = new Donnees(d.lcnId(), d.numero(), d.banque(), d.montant(),
                    a.getTauxAnnuel(), d.dateValeur(), d.echeance());
            verifierDonnees(originales);
            appliquerCalcul(a, originales);
            repository.save(a);
        return a.getId();
    }

    @Transactional
    @AuditableAction(operation = AuditOperation.DELETE, entity = Agios.class)
    public Long supprimerSiNonFacture(ReferenceLcn reference) {
        var existant = repository.findByLcnIdForUpdate(reference.id());
        if (existant.isEmpty()) return null;
        Agios a = existant.get();
            if (a.getStatus() == Status.PAYE || a.getMontantFacture() != null
                    || transactionReader.existe(TransactionSource.AGIOS, a.getId())) {
                throw new ValidationException("Cette LCN possède un agios déjà rapproché. Annulez d'abord la transaction de l'agios " + a.getId() + ", puis annulez la transaction de la LCN.");
            }
            if (repository.existsByAgiosPrincipalId(a.getId())) {
                throw new ValidationException("L'agios " + a.getId() + " de cette LCN a des compléments : supprimez-les d'abord, puis annulez la transaction de la LCN.");
            }
            repository.delete(a);
        return a.getId();
    }

    private static void verifierDonnees(Donnees d) {
        if (d.taux() == null) throw new ValidationException("Le taux de la ligne d'escompte est manquant : renseignez-le avant de rapprocher la LCN.");
        if (d.taux().signum() < 0) throw new ValidationException("Le taux d'escompte ne peut pas être négatif.");
        if (d.dateValeur() == null) throw new ValidationException("La date de valeur de la LCN est obligatoire pour calculer ses agios.");
        if (d.echeance() == null) throw new ValidationException("La date d'échéance de la LCN est obligatoire pour calculer ses agios.");
        if (d.echeance().isBefore(d.dateValeur())) throw new ValidationException("La date de valeur de la LCN ne peut pas dépasser sa date d'échéance.");
        if (d.montant() == null || d.montant().signum() <= 0) throw new ValidationException("Le montant de la LCN doit être supérieur à zéro.");
    }

    private static void appliquerCalcul(Agios a, Donnees d) {
        BigDecimal taux = a.getTauxAnnuel();
        if (a.getTauxTvaCalcul() == null) {
            a.setTauxTvaCalcul(EscompteLcnCalcul.TVA_PAR_DEFAUT);
        }
        var resultat = EscompteLcnCalcul.calculer(d.montant(), taux, a.getTauxTvaCalcul(), d.dateValeur(), d.echeance());
        a.setAnnee(d.dateValeur().getYear());
        a.setDateEmission(d.dateValeur());
        a.setMontantCalculeHt(resultat.interetsHt());
        a.setMontantCalcule(resultat.totalTtc());
    }
}
