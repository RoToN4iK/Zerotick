package me.roton.zerotick.lane.runtime;

import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.binder.MeterBinder;
import org.springframework.stereotype.Component;

@Component
public class LaneMetrics implements MeterBinder {
    private final LaneRegistry lanes;

    public LaneMetrics(LaneRegistry lanes) {
        this.lanes = lanes;
    }

    @Override
    public void bindTo(MeterRegistry metrics) {
        Gauge.builder("zerotick.lanes.live", lanes, LaneRegistry::running).register(metrics);
        Gauge.builder("zerotick.lanes.queue", lanes, LaneRegistry::queued).register(metrics);
    }
}
