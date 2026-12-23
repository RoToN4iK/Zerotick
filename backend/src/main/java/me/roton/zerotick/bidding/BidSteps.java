package me.roton.zerotick.bidding;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

@Component
@EnableConfigurationProperties(BiddingProperties.class)
public class BidSteps {
    private final BiddingProperties props;

    public BidSteps(BiddingProperties props) {
        this.props = props;
    }

    public BigDecimal minimumNext(BigDecimal startingBid, BigDecimal currentBid) {
        if (currentBid == null) {
            return startingBid;
        }

        BigDecimal step = BigDecimal.ZERO;

        for (BiddingProperties.Step s : props.steps()) {
            if (currentBid.compareTo(s.from()) >= 0) {
                step = s.step();
            }
        }

        return currentBid.add(step);
    }
}
