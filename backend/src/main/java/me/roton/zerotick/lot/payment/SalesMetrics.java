package me.roton.zerotick.lot.payment;

import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class SalesMetrics {
    private final MeterRegistry metrics;

    public SalesMetrics(MeterRegistry metrics) {
        this.metrics = metrics;
    }

    @TransactionalEventListener
    void onLotPaid(LotPaid paid) {
        metrics.summary("zerotick.sales", "damage", paid.damage().name())
            .record(paid.amount().doubleValue());
    }
}
