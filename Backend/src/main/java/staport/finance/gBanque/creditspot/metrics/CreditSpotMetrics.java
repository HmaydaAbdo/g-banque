package staport.finance.gBanque.creditspot.metrics;

import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import jakarta.annotation.PostConstruct;
import org.springframework.stereotype.Component;
import staport.finance.gBanque.creditspot.enums.StatutCreditSpot;
import staport.finance.gBanque.creditspot.repositories.CreditSpotRepository;

/** Métriques du module Crédit spot. Convention de nommage : gbanque.creditspot.objet.mesure. */
@Component
public class CreditSpotMetrics {

    private final MeterRegistry registry;
    private final CreditSpotRepository repository;

    public CreditSpotMetrics(MeterRegistry registry, CreditSpotRepository repository) {
        this.registry = registry;
        this.repository = repository;
    }

    @PostConstruct
    public void registerMetrics() {
        Gauge.builder("gbanque.creditspot.actif.count", repository, r -> (double) r.countByStatut(StatutCreditSpot.ACTIF))
                .description("Nombre de crédits spot actifs")
                .register(registry);
        Gauge.builder("gbanque.creditspot.archive.count", repository, r -> (double) r.countByStatut(StatutCreditSpot.ARCHIVE))
                .description("Nombre de crédits spot archivés")
                .register(registry);
    }
}
