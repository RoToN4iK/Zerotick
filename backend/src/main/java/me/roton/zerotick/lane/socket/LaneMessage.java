package me.roton.zerotick.lane.socket;

import com.fasterxml.jackson.annotation.JsonInclude;
import me.roton.zerotick.lot.LotStatus;

import java.math.BigDecimal;
import java.time.Instant;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record LaneMessage(
    Type type, long seq, long laneId, Instant serverTime,
    Long lotId, BigDecimal amount, BigDecimal nextBid, String leader, Instant closesAt, Long roundSeconds,
    LotStatus lotStatus
) {
    public enum Type {
        LOT_OPENED, BID_PLACED, LAST_CHANCE, LOT_CLOSED, LOT_RESUMED, LANE_PAUSED, LANE_FINISHED
    }
}
