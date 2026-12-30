package me.roton.zerotick.lane.runtime;

import me.roton.zerotick.bidding.BidSteps;
import me.roton.zerotick.lane.engine.LaneCommand;
import me.roton.zerotick.lane.engine.LaneProperties;
import me.roton.zerotick.lane.engine.store.LiveLotStore;
import me.roton.zerotick.lane.engine.timer.LaneTimer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@Timeout(10)
class LaneRegistryTest {
    private final CountDownLatch opening = new CountDownLatch(2);
    private final CountDownLatch release = new CountDownLatch(1);
    private final LiveLotStore store = mock(LiveLotStore.class);
    private final LaneProperties props = new LaneProperties(
        Duration.ofSeconds(20), Duration.ofSeconds(10), Duration.ofSeconds(7), Duration.ofSeconds(3), Duration.ofSeconds(1), Duration.ofMillis(100));
    private final LaneRegistry registry = new LaneRegistry(
        store, mock(BidSteps.class), props, mock(LaneTimer.class), Clock.systemUTC(), event -> {
    });

    @BeforeEach
    void lanesHangWhileTheyOpen() {
        when(store.resumeLane(anyLong(), any())).thenAnswer(call -> {
            opening.countDown();
            release.await();
            return Optional.empty();
        });
        when(store.openNext(anyLong(), any())).thenReturn(Optional.empty());
    }

    @AfterEach
    void stop() {
        release.countDown();
        registry.stopAll();
    }

    @Test
    void countsLanesAndWaitingCommands() throws Exception {
        assertThat(registry.running()).isZero();
        assertThat(registry.queued()).isZero();

        registry.start(1);
        registry.start(2);
        registry.start(2);
        opening.await();
        assertThat(registry.running()).isEqualTo(2);
        assertThat(registry.queued()).isZero();

        bid(1);
        bid(1);
        bid(2);
        assertThat(registry.queued()).isEqualTo(3);

        release.countDown();
        registry.stopAll();
        assertThat(registry.running()).isZero();
        assertThat(registry.queued()).isZero();
    }

    private void bid(long lane) {
        registry.find(lane).orElseThrow()
            .submit(new LaneCommand.PlaceBid(10, 1, BigDecimal.TEN, new CompletableFuture<>()));
    }
}
