package staport.finance.gBanque.transactions.service;

import org.springframework.stereotype.Component;
import staport.finance.gBanque.exception.customExceptions.ValidationException;
import staport.finance.gBanque.transactions.enums.TransactionSource;
import staport.finance.gBanque.transactions.repositories.TransactionRepository;

import java.util.Set;

/**
 * Intégrité du lien opération ↔ transaction (GBAN-42) : une opération à laquelle une transaction de rapprochement est
 * rattachée ne se supprime pas, quel que soit son statut. Le lien est porté par {@code (source, référent)} et ne peut pas
 * être une clé étrangère (le référent désigne une vingtaine de tables) : cette garde est donc la seule protection côté
 * application, l'index unique de la base garantissant en plus qu'une opération n'a jamais deux transactions.
 */
@Component
public class GardeLienTransactionService {

    private final TransactionRepository transactionRepository;

    public GardeLienTransactionService(TransactionRepository transactionRepository) {
        this.transactionRepository = transactionRepository;
    }

    /**
     * @param sources    sources de transaction possibles de l'opération (plusieurs pour les LCN)
     * @param referentId identifiant de l'opération
     */
    public void exigerSansTransaction(Set<TransactionSource> sources, Long referentId) {
        if (transactionRepository.existsByTransactionSourceInAndReferent(sources, referentId)) {
            throw new ValidationException("Suppression interdite : une transaction de rapprochement est liée à cette opération. "
                    + "Annulez d'abord la transaction depuis le rapprochement.");
        }
    }
}
