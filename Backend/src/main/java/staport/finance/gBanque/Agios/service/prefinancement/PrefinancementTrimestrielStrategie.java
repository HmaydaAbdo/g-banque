package staport.finance.gBanque.Agios.service.prefinancement;

import org.springframework.stereotype.Component;
import staport.finance.gBanque.Bank.enums.ModeAgiosPrefinancement;
import staport.finance.gBanque.prefinancement.entities.Prefinancement;

/** Mode trimestriel : les intérêts sont calculés jour par jour par le module Agios ; un remboursement ne crée aucun agios. */
@Component
public class PrefinancementTrimestrielStrategie implements PrefinancementAgiosStrategie {

    @Override
    public ModeAgiosPrefinancement mode() {
        return ModeAgiosPrefinancement.TRIMESTRIEL;
    }

    @Override
    public boolean calculTrimestriel() {
        return true;
    }

    @Override
    public Long remboursementValide(Prefinancement remboursement) {
        return null;
    }

    @Override
    public Long remboursementModifie(Prefinancement remboursement) {
        return null;
    }

    @Override
    public Long remboursementAnnule(Prefinancement remboursement) {
        return null;
    }
}
