package me.roton.zerotick.bidding;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;

@ConfigurationProperties("zerotick.bidding")
public record BiddingProperties(List<Step> steps, Duration approvalWindow) {
    public record Step(BigDecimal from, BigDecimal step) { }
}
