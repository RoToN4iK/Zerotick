package me.roton.zerotick.lane.runtime;

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import me.roton.zerotick.ApiIT;
import me.roton.zerotick.common.error.ApiException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class BidMetricsIT extends ApiIT {
    @Autowired
    LaneGateway gateway;

    @Autowired
    MeterRegistry metrics;

    @Test
    void bidsAreMeasured() {
        long before = refused();

        assertThatThrownBy(() -> gateway.placeBid(-1, -1, -1, BigDecimal.TEN)).isInstanceOf(ApiException.class);

        assertThat(refused()).isEqualTo(before + 1);
    }

    @Test
    void lanesAreMeasured() {
        assertThat(metrics.find("zerotick.lanes.live").gauge()).isNotNull();
        assertThat(metrics.find("zerotick.lanes.queue").gauge()).isNotNull();
    }

    private long refused() {
        Timer timer = metrics.find("zerotick.bids").tag("result", "LOT_NOT_LIVE").timer();
        return timer == null ? 0 : timer.count();
    }
}
