package me.roton.zerotick.demo.cleanup;

import me.roton.zerotick.demo.start.DemoRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.util.List;

@Component
@ConditionalOnBooleanProperty("zerotick.demo.enabled")
public class DemoCleaner {
    private static final Logger log = LoggerFactory.getLogger(DemoCleaner.class);
    private static final Duration KEEP = Duration.ofDays(1);

    private final DemoRepository demos;
    private final DemoEraser eraser;
    private final Clock clock;

    public DemoCleaner(DemoRepository demos, DemoEraser eraser, Clock clock) {
        this.demos = demos;
        this.eraser = eraser;
        this.clock = clock;
    }

    @Scheduled(fixedDelayString = "${zerotick.demo.clean-check}")
    void cleanUp() {
        List<Long> finished = demos.findFinished(clock.instant().minus(KEEP));

        for (Long demoId : finished) {
            try {
                eraser.erase(demoId);
            } catch (Exception e) {
                log.error("Demo {} failed to erase", demoId, e);
            }
        }
    }
}
