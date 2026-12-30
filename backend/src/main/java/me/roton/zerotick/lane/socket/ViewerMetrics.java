package me.roton.zerotick.lane.socket;

import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.binder.MeterBinder;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.config.WebSocketMessageBrokerStats;

@Component
public class ViewerMetrics implements MeterBinder {
    private final WebSocketMessageBrokerStats stats;

    public ViewerMetrics(WebSocketMessageBrokerStats stats) {
        this.stats = stats;
    }

    @Override
    public void bindTo(MeterRegistry metrics) {
        Gauge.builder("zerotick.viewers", this, ViewerMetrics::online).register(metrics);
    }

    private int online() {
        var sessions = stats.getWebSocketSessionStats();
        return sessions == null ? 0 : sessions.getWebSocketSessions();
    }
}
