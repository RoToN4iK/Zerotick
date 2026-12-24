package me.roton.zerotick.bidding.proxy;

import java.math.BigDecimal;

public record ProxyBid(long bidderId, BigDecimal maxAmount, BigDecimal available) {
    public BigDecimal ceiling() {
        return maxAmount.min(available);
    }
}
