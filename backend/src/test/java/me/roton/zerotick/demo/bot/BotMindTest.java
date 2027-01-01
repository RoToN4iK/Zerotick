package me.roton.zerotick.demo.bot;

import me.roton.zerotick.bidding.BidSteps;
import me.roton.zerotick.bidding.BiddingProperties;
import me.roton.zerotick.demo.bot.BotProperties.Bot;
import me.roton.zerotick.lane.engine.store.LiveLot;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class BotMindTest {
    private static final long BOT = 7;
    private static final long SOMEONE = 8;

    private final Bot nina = new Bot("Nina", new BigDecimal("0.7"), Set.of("PORSCHE"), new BigDecimal("1.5"), Duration.ofSeconds(1));
    private final BotMind mind = new BotMind(new BidSteps(new BiddingProperties(
        List.of(new BiddingProperties.Step(BigDecimal.ZERO, new BigDecimal("100"))),
        Duration.ofHours(24)
    )));

    @Test
    void ordinaryCarHasOrdinaryLimit() {
        assertThat(mind.limit(nina, "FORD", new BigDecimal("10000"))).isEqualByComparingTo("7000");
    }

    @Test
    void lovedCarHasHigherLimit() {
        assertThat(mind.limit(nina, "PORSCHE", new BigDecimal("10000"))).isEqualByComparingTo("15000");
    }

    @Test
    void opensWithStartingBid() {
        assertThat(mind.nextBid(nina, BOT, "FORD", lot(null, null))).hasValue(new BigDecimal("5000"));
    }

    @Test
    void outbidsSomeoneByOneStep() {
        assertThat(mind.nextBid(nina, BOT, "FORD", lot("6000", SOMEONE))).hasValue(new BigDecimal("6100"));
    }

    @Test
    void doesNotOutbidItself() {
        assertThat(mind.nextBid(nina, BOT, "FORD", lot("6000", BOT))).isEmpty();
    }

    @Test
    void bidsExactlyUpToTheLimit() {
        assertThat(mind.nextBid(nina, BOT, "FORD", lot("6900", SOMEONE))).hasValue(new BigDecimal("7000"));
    }

    @Test
    void givesUpAboveTheLimit() {
        assertThat(mind.nextBid(nina, BOT, "FORD", lot("6901", SOMEONE))).isEmpty();
    }

    @Test
    void goesFurtherForLovedCar() {
        assertThat(mind.nextBid(nina, BOT, "PORSCHE", lot("9000", SOMEONE))).hasValue(new BigDecimal("9100"));
    }

    @Test
    void skipsLotWithoutReserve() {
        assertThat(mind.nextBid(nina, BOT, "FORD", lot(null, null, null))).isEmpty();
    }

    @Test
    void jumpsOnCheapCar() {
        assertThat(mind.pause(nina, lot(null, null))).isEqualTo(Duration.ofMillis(150));
        assertThat(mind.pause(nina, lot("5000", SOMEONE))).isEqualTo(Duration.ofMillis(150));
    }

    @Test
    void slowsDownAsPriceGrows() {
        Duration early = mind.pause(nina, lot("6000", SOMEONE));
        Duration middle = mind.pause(nina, lot("7500", SOMEONE));
        Duration late = mind.pause(nina, lot("9000", SOMEONE));

        assertThat(early).isLessThan(middle);
        assertThat(middle).isLessThan(late);
    }

    @Test
    void thinksLongestAroundReserveAndAbove() {
        assertThat(mind.pause(nina, lot("10000", SOMEONE))).isEqualTo(Duration.ofMillis(1600));
        assertThat(mind.pause(nina, lot("14000", SOMEONE))).isEqualTo(Duration.ofMillis(1600));
    }

    @Test
    void thinksLongestWhenReserveEqualsStartingBid() {
        assertThat(mind.pause(nina, lot("5000", SOMEONE, new BigDecimal("5000")))).isEqualTo(Duration.ofMillis(1600));
    }

    private static LiveLot lot(String currentBid, Long leaderId) {
        return lot(currentBid, leaderId, new BigDecimal("10000"));
    }

    private static LiveLot lot(String currentBid, Long leaderId, BigDecimal reservePrice) {
        return new LiveLot(
            1, 2, new BigDecimal("5000"), reservePrice,
            currentBid == null ? null : new BigDecimal(currentBid), leaderId, Instant.EPOCH, false, 0
        );
    }
}
