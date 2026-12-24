package me.roton.zerotick.bidding.proxy;

import me.roton.zerotick.bidding.BidSteps;
import me.roton.zerotick.bidding.BiddingProperties;
import me.roton.zerotick.bidding.BiddingProperties.Step;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;

class ProxyResolverTest {
    private static final long ANNA = 1;
    private static final long BORIS = 2;
    private static final long CYRIL = 3;
    private static final int RICH = 1_000_000;

    private final BidSteps steps = new BidSteps(new BiddingProperties(
        List.of(step(0, 25), step(1000, 50), step(5000, 100), step(15000, 250)), Duration.ofHours(24)));
    private final ProxyResolver resolver = new ProxyResolver(steps);

    @Nested
    class Winner {
        @Test
        void nobodyBids() {
            Resolution result = resolver.resolve(fresh(500), List.of());

            assertThat(result.currentBid()).isNull();
            assertThat(result.leaderId()).isNull();
        }

        @Test
        void singleProxyPaysStartingBid() {
            assertResult(resolver.resolve(fresh(500), List.of(proxy(ANNA, 3000))), ANNA, 500);
        }

        @Test
        void winnerPaysOneStepAboveSecond() {
            assertResult(resolver.resolve(fresh(500), List.of(proxy(ANNA, 1000), proxy(BORIS, 3000))), BORIS, 1050);
            assertResult(resolver.resolve(fresh(500), List.of(proxy(ANNA, 3000), proxy(BORIS, 1000))), ANNA, 1050);
        }

        @Test
        void priceNeverExceedsMaximum() {
            assertResult(resolver.resolve(fresh(500), List.of(proxy(ANNA, 1000), proxy(BORIS, 1010))), BORIS, 1010);
        }

        @Test
        void earlierProxyWinsTie() {
            assertResult(resolver.resolve(fresh(500), List.of(proxy(BORIS, 2000), proxy(ANNA, 2000))), BORIS, 2000);
        }

        @Test
        void thirdBidderDoesNotMatter() {
            assertResult(
                resolver.resolve(fresh(500), List.of(proxy(ANNA, 800), proxy(BORIS, 3000), proxy(CYRIL, 2000))), BORIS, 2050);
        }

        @Test
        void leaderWithoutChallengersKeepsPrice() {
            assertResult(resolver.resolve(led(ANNA, 700), List.of()), ANNA, 700);
            assertResult(resolver.resolve(led(ANNA, 700), List.of(proxy(ANNA, 5000))), ANNA, 700);
        }

        @Test
        void proxyAnswersManualBid() {
            assertResult(resolver.resolve(led(BORIS, 1200), List.of(proxy(ANNA, 3000))), ANNA, 1250);
        }

        @Test
        void proxyEqualToManualBidWins() {
            assertResult(resolver.resolve(led(BORIS, 3000), List.of(proxy(ANNA, 3000))), ANNA, 3000);
        }

        @Test
        void proxyBelowManualBidLoses() {
            assertResult(resolver.resolve(led(BORIS, 3100), List.of(proxy(ANNA, 3000))), BORIS, 3100);
        }

        @Test
        void manualBidderIsDefendedByOwnProxy() {
            assertResult(
                resolver.resolve(led(BORIS, 1200), List.of(proxy(ANNA, 2000), proxy(BORIS, 4000))), BORIS, 2050);
        }

        @Test
        void buyingPowerLimitsProxy() {
            assertResult(
                resolver.resolve(fresh(500), List.of(proxy(ANNA, 5000, 2000), proxy(BORIS, 3000))), BORIS, 2050);
        }
    }

    @Nested
    class Reserve {
        @Test
        void priceJumpsToReserve() {
            assertResult(resolver.resolve(reserved(500, 2500), List.of(proxy(ANNA, 3000))), ANNA, 2500);
            assertResult(resolver.resolve(reserved(500, 2500), List.of(proxy(ANNA, 2500))), ANNA, 2500);
        }

        @Test
        void lowMaximumDoesNotReachReserve() {
            assertResult(resolver.resolve(reserved(500, 2500), List.of(proxy(ANNA, 2499))), ANNA, 500);
        }

        @Test
        void competitionAboveReserveIsNotTouched() {
            assertResult(
                resolver.resolve(reserved(500, 2500), List.of(proxy(ANNA, 3000), proxy(BORIS, 4000))), BORIS, 3050);
        }

        @Test
        void buyingPowerLimitsReserveToo() {
            assertResult(resolver.resolve(reserved(500, 2500), List.of(proxy(ANNA, 3000, 2000))), ANNA, 500);
        }

        @Test
        void leaderRaisesMaximumOverReserve() {
            AuctionState state = new AuctionState(money(500), money(2500), money(700), ANNA);

            assertResult(resolver.resolve(state, List.of(proxy(ANNA, 3000))), ANNA, 2500);
        }
    }

    @Nested
    class History {
        @Test
        void unchangedPriceLeavesNoTrace() {
            assertThat(resolver.resolve(led(ANNA, 700), List.of(proxy(ANNA, 5000))).bids()).isEmpty();
            assertThat(resolver.resolve(led(BORIS, 3100), List.of(proxy(ANNA, 3000))).bids()).isEmpty();
        }

        @Test
        void firstProxyLeavesOneBid() {
            assertBids(resolver.resolve(fresh(500), List.of(proxy(ANNA, 3000))), ANNA + ": 500");
            assertBids(resolver.resolve(reserved(500, 2500), List.of(proxy(ANNA, 3000))), ANNA + ": 2500");
        }

        @Test
        void duelShowsLastBidOfLoser() {
            assertBids(
                resolver.resolve(fresh(500), List.of(proxy(ANNA, 1000), proxy(BORIS, 3000))),
                ANNA + ": 1000", BORIS + ": 1050");
            assertBids(
                resolver.resolve(led(ANNA, 700), List.of(proxy(ANNA, 3000), proxy(BORIS, 1000))),
                BORIS + ": 1000", ANNA + ": 1050");
        }

        @Test
        void answerToManualBidIsSingle() {
            assertBids(resolver.resolve(led(BORIS, 1200), List.of(proxy(ANNA, 3000))), ANNA + ": 1250");
            assertBids(resolver.resolve(led(BORIS, 3000), List.of(proxy(ANNA, 3000))), ANNA + ": 3000");
        }
    }

    @Nested
    class Losers {
        @Test
        void loserIsOutbid() {
            Resolution result = resolver.resolve(fresh(500), List.of(proxy(ANNA, 1000), proxy(BORIS, 3000), proxy(CYRIL, 3000)));

            assertThat(result.leaderId()).isEqualTo(BORIS);
            assertThat(result.outbid()).containsExactlyInAnyOrder(ANNA, CYRIL);
            assertThat(result.exhausted()).isEmpty();
        }

        @Test
        void loserWithoutMoneyIsExhausted() {
            Resolution result = resolver.resolve(fresh(500), List.of(proxy(ANNA, 5000, 2000), proxy(BORIS, 3000)));

            assertThat(result.exhausted()).containsExactly(ANNA);
            assertThat(result.outbid()).isEmpty();
        }

        @Test
        void poorLoserWithLowMaximumIsJustOutbid() {
            Resolution result = resolver.resolve(led(BORIS, 3000), List.of(proxy(ANNA, 2500, 100)));

            assertThat(result.outbid()).containsExactly(ANNA);
            assertThat(result.exhausted()).isEmpty();
        }

        @Test
        void proxyWithoutMoneyForStartIsExhausted() {
            Resolution result = resolver.resolve(fresh(500), List.of(proxy(ANNA, 3000, 100)));

            assertThat(result.leaderId()).isNull();
            assertThat(result.currentBid()).isNull();
            assertThat(result.exhausted()).containsExactly(ANNA);
        }

        @Test
        void winnerIsNotLoser() {
            Resolution result = resolver.resolve(fresh(500), List.of(proxy(ANNA, 3000)));

            assertThat(result.outbid()).isEmpty();
            assertThat(result.exhausted()).isEmpty();
        }
    }

    @Test
    void rulesHoldForRandomAuctions() {
        Random random = new Random(24);
        for (int round = 0; round < 2000; round++) {
            boolean started = random.nextBoolean();
            BigDecimal current = started ? money(500 + random.nextInt(60) * 25) : null;
            Long leader = started ? (long) 1 + random.nextInt(5) : null;
            BigDecimal reserve = random.nextBoolean() ? money(500 + random.nextInt(80) * 25) : null;
            AuctionState state = new AuctionState(money(500), reserve, current, leader);
            BigDecimal floor = started ? current : money(500);

            List<ProxyBid> proxies = new ArrayList<>();
            for (long bidder = 1; bidder <= 5; bidder++) {
                if (random.nextInt(3) > 0) {
                    int max = floor.intValue() + random.nextInt(80) * 25;
                    proxies.add(proxy(bidder, max, Math.max(floor.intValue(), random.nextInt(4) == 0 ? max - 200 : max + 200)));
                }
            }

            assertRules(state, proxies, resolver.resolve(state, proxies));
        }
    }

    private static void assertRules(AuctionState state, List<ProxyBid> proxies, Resolution result) {
        String situation = state + " " + proxies + " -> " + result;
        if (proxies.isEmpty()) {
            assertThat(result.currentBid()).as(situation).isEqualTo(state.currentBid());
            return;
        }

        BigDecimal highest = state.currentBid() == null ? BigDecimal.ZERO : state.currentBid();
        BigDecimal winnerCeiling = result.leaderId().equals(state.leaderId()) ? state.currentBid() : BigDecimal.ZERO;
        Set<Long> losers = new HashSet<>();
        for (ProxyBid proxy : proxies) {
            highest = highest.max(proxy.ceiling());
            if (result.leaderId() == proxy.bidderId()) {
                winnerCeiling = winnerCeiling.max(proxy.ceiling());
            } else {
                losers.add(proxy.bidderId());
            }
        }

        assertThat(winnerCeiling).as(situation).isEqualByComparingTo(highest);
        assertThat(result.currentBid()).as(situation).isBetween(
            state.currentBid() == null ? state.startingBid() : state.currentBid(), winnerCeiling);
        assertThat(result.bids().stream().map(AutoBid::amount).toList()).as(situation).isSorted();
        if (!result.bids().isEmpty()) {
            assertThat(result.bids().getLast().bidderId()).as(situation).isEqualTo(result.leaderId());
            assertThat(result.bids().getLast().amount()).as(situation).isEqualByComparingTo(result.currentBid());
        }
        Set<Long> reported = new HashSet<>(result.outbid());
        reported.addAll(result.exhausted());
        assertThat(reported).as(situation).isEqualTo(losers).hasSize(result.outbid().size() + result.exhausted().size());
    }

    private static void assertResult(Resolution result, long leader, int price) {
        assertThat(result.leaderId()).isEqualTo(leader);
        assertThat(result.currentBid()).isEqualByComparingTo(money(price));
    }

    private static void assertBids(Resolution result, String... expected) {
        assertThat(result.bids().stream().map(b -> b.bidderId() + ": " + b.amount().stripTrailingZeros().toPlainString()))
            .containsExactly(expected);
    }

    private static AuctionState fresh(int startingBid) {
        return new AuctionState(money(startingBid), null, null, null);
    }

    private static AuctionState reserved(int startingBid, int reservePrice) {
        return new AuctionState(money(startingBid), money(reservePrice), null, null);
    }

    private static AuctionState led(long leader, int currentBid) {
        return new AuctionState(money(500), null, money(currentBid), leader);
    }

    private static ProxyBid proxy(long bidder, int max) {
        return proxy(bidder, max, RICH);
    }

    private static ProxyBid proxy(long bidder, int max, int available) {
        return new ProxyBid(bidder, money(max), money(available));
    }

    private static Step step(int from, int step) {
        return new Step(money(from), money(step));
    }

    private static BigDecimal money(int amount) {
        return new BigDecimal(amount);
    }
}
