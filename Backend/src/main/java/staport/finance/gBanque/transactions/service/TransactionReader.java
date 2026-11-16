package staport.finance.gBanque.transactions.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import staport.finance.gBanque.transactions.enums.TransactionSource;
import staport.finance.gBanque.transactions.repositories.TransactionRepository;

import java.util.Set;

/** Façade de lecture sans dépendance vers les services de validation. */
@Service
public class TransactionReader {
    private final TransactionRepository repository;

    public TransactionReader(TransactionRepository repository) { this.repository = repository; }

    @Transactional(readOnly = true)
    public boolean existe(TransactionSource source, Long referent) {
        return !repository.findByTransactionSourceInAndReferent(Set.of(source), referent).isEmpty();
    }
}
