package me.roton.zerotick.lane.runtime;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class LaneMetricsTest {
    private final LaneRegistry lanes = mock(LaneRegistry.class);
    private final SimpleMeterRegistry metrics = new SimpleMeterRegistry();

    @Test
    void showsLanesAndTheirQueueRightNow() {
        new LaneMetrics(lanes).bindTo(metrics);
        assertThat(gauge("zerotick.lanes.live")).isZero();
        assertThat(gauge("zerotick.lanes.queue")).isZero();

        when(lanes.running()).thenReturn(2);
        when(lanes.queued()).thenReturn(7);
        assertThat(gauge("zerotick.lanes.live")).isEqualTo(2);
        assertThat(gauge("zerotick.lanes.queue")).isEqualTo(7);

        when(lanes.running()).thenReturn(1);
        when(lanes.queued()).thenReturn(0);
        assertThat(gauge("zerotick.lanes.live")).isEqualTo(1);
        assertThat(gauge("zerotick.lanes.queue")).isZero();
    }

    private double gauge(String name) {
        return metrics.get(name).gauge().value();
    }
}
