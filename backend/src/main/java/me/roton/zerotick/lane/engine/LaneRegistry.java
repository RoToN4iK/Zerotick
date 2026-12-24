package me.roton.zerotick.lane.engine;

import jakarta.annotation.PreDestroy;
import me.roton.zerotick.bidding.BidSteps;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

@Component
@EnableConfigurationProperties(LaneProperties.class)
public class LaneRegistry {
    private final LiveLotStore store;
    private final BidSteps steps;
    private final LaneProperties props;
    private final LaneTimer timer;
    private final Clock clock;
    private final ApplicationEventPublisher events;

    private final Map<Long, LaneEngine> engines = new ConcurrentHashMap<>();

    public LaneRegistry(LiveLotStore store, BidSteps steps, LaneProperties props, LaneTimer timer, Clock clock, ApplicationEventPublisher events) {
        this.store = store;
        this.steps = steps;
        this.props = props;
        this.timer = timer;
        this.clock = clock;
        this.events = events;
    }


    public void start(long laneId) {
        LaneEngine engine = new LaneEngine(laneId, store, steps, props, timer, clock, events::publishEvent);

        if (engines.putIfAbsent(laneId, engine) != null) {
            return;
        }

        engine.submit(new LaneCommand.Start());
        Thread.ofVirtual().name("lane-" + laneId).start(() -> {
            engine.run();
            engines.remove(laneId);
        });
    }

    public Optional<LaneEngine> find(long laneId) {
        LaneEngine laneEngine = engines.get(laneId);
        return Optional.ofNullable(laneEngine);
    }

    @PreDestroy
    void stopAll() {
        engines.values().forEach(it -> it.submit(new LaneCommand.Shutdown()));
    }
}
