package me.roton.zerotick.lane.engine;

import me.roton.zerotick.common.error.ApiException;
import me.roton.zerotick.lane.LaneRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@Timeout(10)
class LaneGatewayTest {
    private static final long LANE = 7;

    private final LaneProperties props = new LaneProperties(
        Duration.ofSeconds(20), Duration.ofSeconds(10), Duration.ofSeconds(3), Duration.ofSeconds(1), Duration.ofMillis(100));
    private final LiveLotStore store = mock(LiveLotStore.class);
    private final LaneRegistry registry = mock(LaneRegistry.class);
    private final LaneGateway gateway = new LaneGateway(registry, mock(LaneRepository.class), props);
    private final LaneEngine engine = new LaneEngine(
        LANE, store, null, props, (delay, task) -> {
    }, Clock.systemUTC(), event -> {
    });

    @BeforeEach
    void laneIsRunning() {
        when(registry.find(LANE)).thenReturn(Optional.of(engine));
    }

    @Test
    void silentLaneMeansUnknownResult() {
        assertUnknown();

        assertThat(engine.poll()).isInstanceOfSatisfying(
            LaneCommand.PlaceBid.class, bid -> assertThat(bid.reply()).isDone());
    }

    @Test
    void unexpectedErrorMeansUnknownResult() {
        Thread.ofVirtual().start(() -> {
            LaneCommand command;
            while ((command = engine.poll()) == null) {
                Thread.onSpinWait();
            }
            ((LaneCommand.PlaceBid) command).reply().completeExceptionally(new IllegalStateException("database is down"));
        });

        assertUnknown();
    }

    private void assertUnknown() {
        assertThatThrownBy(() -> gateway.placeBid(LANE, 10, 1, new BigDecimal("500")))
            .isInstanceOfSatisfying(ApiException.class, e -> {
                assertThat(e.getStatus().value()).isEqualTo(504);
                assertThat(e.getCode()).hasToString("RESULT_UNKNOWN");
            });
    }
}
