package me.roton.zerotick.lane.engine;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

@ConfigurationProperties("zerotick.lane")
public record LaneProperties(
    Duration openingWindow,
    Duration bidExtension,
    Duration lastChance,
    Duration breakBetweenLots,
    Duration retryDelay,
    Duration replyTimeout
) {
    public Duration round(boolean hasBid, boolean lastChance) {
        if (lastChance) return this.lastChance;
        return hasBid ? bidExtension : openingWindow;
    }
}
