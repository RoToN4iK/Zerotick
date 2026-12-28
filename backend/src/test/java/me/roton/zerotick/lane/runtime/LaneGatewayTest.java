package me.roton.zerotick.lane.runtime;

import me.roton.zerotick.common.error.ApiException;
import me.roton.zerotick.lane.LaneRepository;
import me.roton.zerotick.lane.engine.LaneCommand.PlaceBid;
import me.roton.zerotick.lane.engine.LaneEngine;
import me.roton.zerotick.lane.engine.LaneProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@Timeout(10)
class LaneGatewayTest {
    private static final long LANE = 7;

    private final LaneProperties props = new LaneProperties(
        Duration.ofSeconds(20), Duration.ofSeconds(10), Duration.ofSeconds(7), Duration.ofSeconds(3), Duration.ofSeconds(1), Duration.ofMillis(100));
    private final LaneEngine engine = mock(LaneEngine.class);
    private final LaneRegistry registry = mock(LaneRegistry.class);
    private final LaneGateway gateway = new LaneGateway(registry, mock(LaneRepository.class), props);

    @BeforeEach
    void laneIsRunning() {
        when(registry.find(LANE)).thenReturn(Optional.of(engine));
    }

    @Test
    void silentLaneMeansUnknownResult() {
        assertUnknown();

        ArgumentCaptor<PlaceBid> bid = ArgumentCaptor.forClass(PlaceBid.class);
        verify(engine).submit(bid.capture());
        assertThat(bid.getValue().reply()).isDone();
    }

    @Test
    void unexpectedErrorMeansUnknownResult() {
        doAnswer(call -> {
            PlaceBid bid = call.getArgument(0);
            bid.reply().completeExceptionally(new IllegalStateException("database is down"));
            return null;
        }).when(engine).submit(any());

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
