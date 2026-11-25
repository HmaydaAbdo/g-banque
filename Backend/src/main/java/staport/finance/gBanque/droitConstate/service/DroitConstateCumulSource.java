package staport.finance.gBanque.droitConstate.service;

import org.springframework.stereotype.Component;
import staport.finance.gBanque.marches.entities.Marche;
import staport.finance.gBanque.droitConstate.entities.DroitConstate;
import staport.finance.gBanque.droitConstate.repositories.DroitConstateRepository;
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

/** Cumuls déblocages/remboursements de DroitConstate pour le calcul du dépassement (GBAN-40). */
@Component
public class DroitConstateCumulSource implements CumulRemboursementSource {

    private final DroitConstateRepository droitConstateRepository;

    public DroitConstateCumulSource(DroitConstateRepository droitConstateRepository) {
        this.droitConstateRepository = droitConstateRepository;
    }

    @Override
    public TransactionSource source() {
        return TransactionSource.DROIT_CONSTATE;
    }

    @Override
    public BigDecimal deblocagesPayes(Marche marche) {
        return droitConstateRepository.sumMontantPayeTotal(marche, Type.DEBLOCAGE);
    }

    @Override
    public List<LigneRemboursement> remboursementsPayes(Marche marche) {
        return droitConstateRepository.findByMarcheAndTypeAndStatusOrderByDateValeurAscIdAsc(marche, Type.REMBOURSEMENT, Status.PAYE).stream()
                .map(l -> new LigneRemboursement(l.getId(), l.getDateValeur(), l.getMontant()))
                .toList();
    }

    @Override
    public Map<Long, RemboursementPrevu> remboursementsPrevus(Collection<Long> ids) {
        return droitConstateRepository.findAllById(ids).stream()
                .filter(l -> l.getType() == Type.REMBOURSEMENT && l.getStatus() == Status.PREVU)
                .collect(Collectors.toMap(DroitConstate::getId, l -> new RemboursementPrevu(l.getId(), l.getMarche(), l.getMontant())));
    }
}
