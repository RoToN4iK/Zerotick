package me.roton.zerotick.lot.catalog;

import java.math.BigDecimal;
import java.time.Instant;

public record BidView(BigDecimal amount, String bidder, Instant createdAt) {
}
