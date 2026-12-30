package me.roton.zerotick.lane.runtime;

import jakarta.annotation.PreDestroy;
import me.roton.zerotick.bidding.BidSteps;
import me.roton.zerotick.lane.engine.LaneCommand;
import me.roton.zerotick.lane.engine.LaneEngine;
import me.roton.zerotick.lane.engine.LaneProperties;
import me.roton.zerotick.lane.engine.store.LiveLotStore;
import me.roton.zerotick.lane.engine.timer.LaneTimer;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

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
    private final ExecutorService threads = Executors.newVirtualThreadPerTaskExecutor();

    public LaneRegistry(LiveLotStore store, BidSteps steps, LaneProperties props, LaneTimer timer, Clock clock, ApplicationEventPublisher events) {
        this.store = store;
        this.steps = steps;
        this.props = props;
        this.timer = timer;
        this.clock = clock;
        this.events = events;
    }


    public void start(long laneId) {
        launch(laneId, new LaneCommand.Start());
    }

    public void startPaused(long laneId) {
        launch(laneId, new LaneCommand.StartPaused());
    }

    private void launch(long laneId, LaneCommand first) {
        LaneEngine engine = new LaneEngine(laneId, store, steps, props, timer, clock, events::publishEvent);

        if (engines.putIfAbsent(laneId, engine) != null) {
            return;
        }

        engine.submit(first);
        threads.execute(() -> {
            try {
                engine.run();
            } finally {
                engines.remove(laneId);
            }
        });
    }

    public Optional<LaneEngine> find(long laneId) {
        LaneEngine laneEngine = engines.get(laneId);
        return Optional.ofNullable(laneEngine);
    }

    public int running() {
        return engines.size();
    }

    public int queued() {
        return engines.values().stream().mapToInt(LaneEngine::queued).sum();
    }

    @PreDestroy
    void stopAll() {
        engines.values().forEach(it -> it.submit(new LaneCommand.Shutdown()));
        threads.shutdown();

        try {
            threads.awaitTermination(5, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
