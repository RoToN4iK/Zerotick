package me.roton.zerotick.lane.runtime;

import me.roton.zerotick.lane.LaneRepository;
import me.roton.zerotick.lane.LaneStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Clock;

@Component
public class LaneScheduler {
    private final LaneRepository lanes;
    private final LaneRegistry registry;
    private final Clock clock;

    public LaneScheduler(LaneRepository lanes, LaneRegistry registry, Clock clock) {
        this.lanes = lanes;
        this.registry = registry;
        this.clock = clock;
    }

    @Scheduled(fixedDelayString = "${zerotick.lane.start-check}")
    void startDueLanes() {
        lanes.findByStatusAndStartsAtLessThanEqual(LaneStatus.SCHEDULED, clock.instant()).forEach(it -> {
            if (lanes.markRunning(it.getId()) == 1) {
                registry.start(it.getId());
            }
        });
    }
}
