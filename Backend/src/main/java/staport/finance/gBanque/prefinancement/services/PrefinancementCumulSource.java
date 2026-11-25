package staport.finance.gBanque.prefinancement.services;

import org.springframework.stereotype.Component;
import staport.finance.gBanque.marches.entities.Marche;
import staport.finance.gBanque.prefinancement.entities.Prefinancement;
import staport.finance.gBanque.prefinancement.repository.PrefinancementRepository;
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

/** Cumuls déblocages/remboursements de Prefinancement pour le calcul du dépassement (GBAN-40). */
@Component
public class PrefinancementCumulSource implements CumulRemboursementSource {

    private final PrefinancementRepository prefinancementRepository;

    public PrefinancementCumulSource(PrefinancementRepository prefinancementRepository) {
        this.prefinancementRepository = prefinancementRepository;
    }

    @Override
    public TransactionSource source() {
        return TransactionSource.PREFINANCEMENT;
    }

    @Override
    public BigDecimal deblocagesPayes(Marche marche) {
        return prefinancementRepository.sumMontantPayeTotal(marche, Type.DEBLOCAGE);
    }

    @Override
    public List<LigneRemboursement> remboursementsPayes(Marche marche) {
        return prefinancementRepository.findByMarcheAndTypeAndStatusOrderByDateValeurAscIdAsc(marche, Type.REMBOURSEMENT, Status.PAYE).stream()
                .map(l -> new LigneRemboursement(l.getId(), l.getDateValeur(), l.getMontant()))
                .toList();
    }

    @Override
    public Map<Long, RemboursementPrevu> remboursementsPrevus(Collection<Long> ids) {
        return prefinancementRepository.findAllById(ids).stream()
                .filter(l -> l.getType() == Type.REMBOURSEMENT && l.getStatus() == Status.PREVU)
                .collect(Collectors.toMap(Prefinancement::getId, l -> new RemboursementPrevu(l.getId(), l.getMarche(), l.getMontant())));
    }
}
