package me.roton.zerotick.lane.runtime;

import me.roton.zerotick.lane.LaneRepository;
import me.roton.zerotick.lane.LaneStatus;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

@Component
public class LaneRecovery implements ApplicationRunner {
    private final LaneRepository lanes;
    private final LaneRegistry registry;

    public LaneRecovery(LaneRepository lanes, LaneRegistry registry) {
        this.lanes = lanes;
        this.registry = registry;
    }

    @Override
    public void run(ApplicationArguments args) {
        lanes.findByStatus(LaneStatus.RUNNING).forEach(it -> registry.start(it.getId()));
        lanes.findByStatus(LaneStatus.PAUSED).forEach(it -> registry.startPaused(it.getId()));
    }
}
