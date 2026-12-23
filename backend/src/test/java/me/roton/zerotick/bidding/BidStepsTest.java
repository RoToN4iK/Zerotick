package me.roton.zerotick.bidding;

import me.roton.zerotick.bidding.BiddingProperties.Step;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class BidStepsTest {
    private final BidSteps steps = new BidSteps(new BiddingProperties(
        List.of(step("0", "25"), step("1000", "50"), step("5000", "100"), step("15000", "250")),
        Duration.ofHours(24)
    ));

    @ParameterizedTest
    @CsvSource({
        "1, 26",
        "999, 1024",
        "999.99, 1024.99",
        "1000, 1050",
        "1000.00, 1050",
        "4999, 5049",
        "5000, 5100",
        "14999, 15099",
        "15000, 15250",
        "900000, 900250"
    })
    void stepDependsOnCurrentBid(BigDecimal current, BigDecimal expected) {
        assertThat(steps.minimumNext(BigDecimal.ONE, current)).isEqualByComparingTo(expected);
    }

    @Test
    void firstBidStartsFromStartingBid() {
        assertThat(steps.minimumNext(new BigDecimal("500"), null)).isEqualByComparingTo("500");
    }

    private static Step step(String from, String step) {
        return new Step(new BigDecimal(from), new BigDecimal(step));
    }
}
