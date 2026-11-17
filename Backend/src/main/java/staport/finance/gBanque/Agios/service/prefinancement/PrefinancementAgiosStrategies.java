package staport.finance.gBanque.Agios.service.prefinancement;

import org.springframework.stereotype.Component;
import staport.finance.gBanque.Bank.entities.Banque;
import staport.finance.gBanque.Bank.enums.ModeAgiosPrefinancement;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** Registre des {@link PrefinancementAgiosStrategie} : choisit celle de la banque selon son mode de facturation. */
@Component
public class PrefinancementAgiosStrategies {

    private final Map<ModeAgiosPrefinancement, PrefinancementAgiosStrategie> parMode =
            new EnumMap<>(ModeAgiosPrefinancement.class);

    public PrefinancementAgiosStrategies(List<PrefinancementAgiosStrategie> strategies) {
        for (PrefinancementAgiosStrategie s : strategies) {
            if (parMode.put(s.mode(), s) != null) {
                throw new IllegalStateException("Plusieurs stratégies d'agios de préfinancement pour le mode " + s.mode());
            }
        }
        for (ModeAgiosPrefinancement mode : ModeAgiosPrefinancement.values()) {
            if (!parMode.containsKey(mode)) {
                throw new IllegalStateException("Aucune stratégie d'agios de préfinancement pour le mode " + mode);
            }
        }
    }

    public PrefinancementAgiosStrategie pour(Banque banque) {
        return parMode.get(banque.getModeAgiosPrefinancement());
    }
}
