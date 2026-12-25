package me.roton.zerotick.lane.engine;

import java.math.BigDecimal;
import java.time.Instant;

public record BidResult(long lotId, BigDecimal amount, BigDecimal currentBid, boolean leading, Instant closesAt) {
}
