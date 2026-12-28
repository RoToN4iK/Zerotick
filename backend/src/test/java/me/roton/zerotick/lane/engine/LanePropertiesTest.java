package me.roton.zerotick.lane.engine;

import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;

class LanePropertiesTest {
    private static final Duration OPENING = Duration.ofSeconds(20);
    private static final Duration EXTENSION = Duration.ofSeconds(10);
    private static final Duration LAST_CHANCE = Duration.ofSeconds(7);

    private final LaneProperties props = new LaneProperties(
        OPENING, EXTENSION, LAST_CHANCE, Duration.ofSeconds(3), Duration.ofSeconds(1), Duration.ofSeconds(3));

    @Test
    void lotWithoutBidsHasOpeningWindow() {
        assertThat(props.round(false, false)).isEqualTo(OPENING);
    }

    @Test
    void everyBidGivesExtension() {
        assertThat(props.round(true, false)).isEqualTo(EXTENSION);
    }

    @Test
    void lastChanceIsShort() {
        assertThat(props.round(true, true)).isEqualTo(LAST_CHANCE);
    }
}
