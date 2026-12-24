package me.roton.zerotick.bidding.proxy;

import java.math.BigDecimal;

public record AuctionState(BigDecimal startingBid, BigDecimal reservePrice, BigDecimal currentBid, Long leaderId) {
}
