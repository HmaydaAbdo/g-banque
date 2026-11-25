package staport.finance.gBanque.factoring.service;

import org.springframework.stereotype.Component;
import staport.finance.gBanque.marches.entities.Marche;
import staport.finance.gBanque.factoring.entities.Factoring;
import staport.finance.gBanque.factoring.repository.FactoringRepository;
import staport.finance.gBanque.prefinancement.enums.Status;
import staport.finance.gBanque.prefinancement.enums.Type;
import staport.finance.gBanque.transactions.enums.TransactionSource;
import staport.finance.gBanque.validation.services.cumul.CumulRemboursementSource;
import staport.finance.gBanque.validation.services.cumul.LigneRemboursement;
import staport.finance.gBanque.validation.services.cumul.RemboursementPrevu;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Cumuls déblocages/remboursements de Factoring pour le calcul du dépassement (GBAN-40). */
@Component
public class FactoringCumulSource implements CumulRemboursementSource {

    private final FactoringRepository factoringRepository;

    public FactoringCumulSource(FactoringRepository factoringRepository) {
        this.factoringRepository = factoringRepository;
    }

    @Override
    public TransactionSource source() {
        return TransactionSource.FACTORING;
    }

    @Override
    public BigDecimal deblocagesPayes(Marche marche) {
        return factoringRepository.sumMontantPayeTotal(marche, Type.DEBLOCAGE);
    }

    @Override
    public List<LigneRemboursement> remboursementsPayes(Marche marche) {
        return factoringRepository.findByMarcheAndTypeAndStatusOrderByDateValeurAscIdAsc(marche, Type.REMBOURSEMENT, Status.PAYE).stream()
                .map(l -> new LigneRemboursement(l.getId(), l.getDateValeur(), l.getMontant()))
                .toList();
    }

    @Override
    public Map<Long, RemboursementPrevu> remboursementsPrevus(Collection<Long> ids) {
        return factoringRepository.findAllById(ids).stream()
                .filter(l -> l.getType() == Type.REMBOURSEMENT && l.getStatus() == Status.PREVU)
                .collect(Collectors.toMap(Factoring::getId, l -> new RemboursementPrevu(l.getId(), l.getMarche(), l.getMontant())));
    }
}
