package me.roton.zerotick.bidding.proxy;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;

public record Resolution(
    BigDecimal currentBid, Long leaderId, List<AutoBid> bids, Set<Long> outbid, Set<Long> exhausted
) {
}
