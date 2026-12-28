package me.roton.zerotick.lane.engine;

import me.roton.zerotick.bidding.BidSteps;
import me.roton.zerotick.bidding.BiddingProperties;
import me.roton.zerotick.bidding.BiddingProperties.Step;
import me.roton.zerotick.common.error.ApiException;
import me.roton.zerotick.common.error.ErrorCode;
import me.roton.zerotick.lane.engine.LaneCommand.*;
import me.roton.zerotick.lane.engine.LaneCommand.Shutdown;
import me.roton.zerotick.lane.engine.LaneEvent.*;
import me.roton.zerotick.lane.engine.store.LiveLot;
import me.roton.zerotick.lane.engine.store.LiveLotStore;
import me.roton.zerotick.lane.engine.timer.LaneTimer;
import me.roton.zerotick.lot.LotStatus;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.springframework.http.HttpStatus;

import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.Consumer;
import java.util.stream.LongStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

@Timeout(10)
class LaneEngineTest {
    private static final long LANE = 7;
    private static final long SELLER = 100;
    private static final long ANNA = 1;
    private static final long BORIS = 2;
    private static final Instant START = Instant.parse("2026-12-23T18:00:00Z");

    private final FakeClock clock = new FakeClock();
    private final FakeTimer timer = new FakeTimer();
    private final FakeStore store = new FakeStore();
    private final List<LaneEvent> events = new ArrayList<>();
    private LaneEngine engine = engine(events::add);

    @Nested
    class Timeline {
        @Test
        void firstLotOpensOnStart() {
            store.queue(10, 11);

            engine.handle(new Start());

            assertThat(events).singleElement().isInstanceOfSatisfying(LotOpened.class, e -> {
                assertThat(e.laneId()).isEqualTo(LANE);
                assertThat(e.seq()).isEqualTo(1);
                assertThat(e.serverTime()).isEqualTo(START);
                assertThat(e.lot().id()).isEqualTo(10);
                assertThat(e.lot().closesAt()).isEqualTo(START.plusSeconds(20));
            });
            assertThat(timer.delay()).isEqualTo(Duration.ofSeconds(20));
        }

        @Test
        void lotClosesThenNextOpensAfterBreak() {
            store.queue(10, 11);
            engine.handle(new Start());

            fireTimer();
            assertThat(last()).isInstanceOfSatisfying(LotClosed.class, e -> {
                assertThat(e.lot().id()).isEqualTo(10);
                assertThat(e.status()).isEqualTo(LotStatus.NOT_SOLD);
                assertThat(e.serverTime()).isEqualTo(START.plusSeconds(20));
            });
            assertThat(timer.delay()).isEqualTo(Duration.ofSeconds(3));

            fireTimer();
            assertThat(last()).isInstanceOfSatisfying(LotOpened.class, e -> {
                assertThat(e.lot().id()).isEqualTo(11);
                assertThat(e.lot().closesAt()).isEqualTo(START.plusSeconds(43));
            });
        }

        @Test
        void laneFinishesAfterLastLot() {
            store.queue(10);
            engine.handle(new Start());

            fireTimer();
            Runnable lastTimer = timer.peek();
            fireTimer();

            assertThat(last()).isInstanceOf(LaneFinished.class);
            assertThat(store.finished).isTrue();
            assertThat(timer.peek()).isSameAs(lastTimer);
            assertThat(events).extracting(LaneEvent::seq).containsExactly(1L, 2L, 3L);
        }

        @Test
        void startContinuesLotThatIsAlreadyLive() {
            store.live = lot(10, "700", ANNA, START.minusSeconds(60));

            engine.handle(new Start());

            assertThat(events).singleElement().isInstanceOfSatisfying(LotResumed.class, e -> {
                assertThat(e.lot().currentBid()).isEqualByComparingTo("700");
                assertThat(e.lot().leaderId()).isEqualTo(ANNA);
                assertThat(e.lot().closesAt()).isEqualTo(START.plusSeconds(20));
            });
            assertThat(timer.delay()).isEqualTo(Duration.ofSeconds(20));
        }

        @Test
        void staleTimerIsIgnored() {
            store.queue(10, 11);
            engine.handle(new Start());
            Runnable old = timer.peek();
            fireTimer();
            fireTimer();
            int before = events.size();

            old.run();
            engine.handle(engine.poll());

            assertThat(events).hasSize(before);
            assertThat(store.live.id()).isEqualTo(11);
        }
    }

    @Nested
    class Bids {
        @Test
        void acceptedBidIsAnsweredAndAnnounced() {
            open();
            clock.advance(5);

            BidResult result = accepted(bid(ANNA, "500"));

            assertThat(result).isEqualTo(new BidResult(10, new BigDecimal("500"), new BigDecimal("500"), true, START.plusSeconds(20)));
            assertThat(last()).isInstanceOfSatisfying(BidPlaced.class, e -> {
                assertThat(e.seq()).isEqualTo(2);
                assertThat(e.serverTime()).isEqualTo(START.plusSeconds(5));
                assertThat(e.lot().leaderId()).isEqualTo(ANNA);
                assertThat(e.lot().currentBid()).isEqualByComparingTo("500");
            });
        }

        @Test
        void earlyBidKeepsClosingTime() {
            open();
            clock.advance(10);

            assertThat(accepted(bid(ANNA, "500")).closesAt()).isEqualTo(START.plusSeconds(20));
            assertThat(timer.delay()).isEqualTo(Duration.ofSeconds(10));
        }

        @Test
        void lateBidExtendsLot() {
            open();
            clock.advance(17);

            assertThat(accepted(bid(ANNA, "500")).closesAt()).isEqualTo(START.plusSeconds(27));
            assertThat(timer.delay()).isEqualTo(Duration.ofSeconds(10));
        }

        @Test
        void bidBeatsTimerThatFiredRightAfterIt() {
            open();
            Runnable oldTimer = timer.peek();
            clock.advance(19);
            accepted(bid(ANNA, "500"));

            clock.advance(1);
            oldTimer.run();
            engine.handle(engine.poll());
            assertThat(store.closed).isEmpty();

            accepted(bid(BORIS, "525"));
            fireTimer();
            fireTimer();
            assertThat(last()).isInstanceOfSatisfying(LotClosed.class, e -> {
                assertThat(e.status()).isEqualTo(LotStatus.SOLD);
                assertThat(e.lot().leaderId()).isEqualTo(BORIS);
            });
        }

        @Test
        void bidAtClosingTimeIsTooLate() {
            open();
            clock.advance(20);

            assertRejected(bid(ANNA, "500"), "LOT_NOT_LIVE");
        }

        @Test
        void bidNeedsCurrentLot() {
            assertRejected(bid(ANNA, "500"), "LOT_NOT_LIVE");
            open();
            assertRejected(bid(11, ANNA, "500"), "LOT_NOT_LIVE");
            fireTimer();
            assertRejected(bid(ANNA, "500"), "LOT_NOT_LIVE");
        }

        @Test
        void amountMustReachMinimum() {
            open();

            assertRejected(bid(ANNA, "499.99"), "BID_TOO_LOW");
            accepted(bid(ANNA, "500"));
            assertRejected(bid(BORIS, "524.99"), "BID_TOO_LOW");
            accepted(bid(BORIS, "525"));
            accepted(bid(ANNA, "9000"));
            assertRejected(bid(BORIS, "9099"), "BID_TOO_LOW");
        }

        @Test
        void sellerAndLeaderCannotBid() {
            open();

            assertRejected(bid(SELLER, "500"), "OWN_LOT");
            accepted(bid(ANNA, "500"));
            assertRejected(bid(ANNA, "600"), "ALREADY_LEADING");
        }

        @Test
        void rejectedBidDoesNotTouchStoreOrTimer() {
            open();
            Runnable before = timer.peek();
            int calls = store.calls;

            bid(ANNA, "1");
            bid(SELLER, "500");
            bid(11, ANNA, "500");

            assertThat(store.calls).isEqualTo(calls);
            assertThat(timer.peek()).isSameAs(before);
            assertThat(events).hasSize(1);
        }

        @Test
        void insufficientBuyingPowerKeepsLotOpen() {
            open();
            accepted(bid(ANNA, "500"));
            store.failure = new ApiException(HttpStatus.CONFLICT, ErrorCode.INSUFFICIENT_BUYING_POWER, "No money");

            assertRejected(bid(BORIS, "600"), "INSUFFICIENT_BUYING_POWER");

            assertThat(events).hasSize(2);
            assertRejected(bid(ANNA, "700"), "ALREADY_LEADING");
            accepted(bid(BORIS, "525"));
        }

        @Test
        void abandonedBidIsSkipped() {
            open();
            CompletableFuture<BidResult> reply = new CompletableFuture<>();
            reply.cancel(false);

            engine.handle(new PlaceBid(10, ANNA, new BigDecimal("500"), reply));

            assertThat(store.live.leaderId()).isNull();
            assertThat(events).hasSize(1);
        }
    }

    @Nested
    class LastChances {
        @Test
        void soldLotGetsLastChanceFirst() {
            open();
            accepted(bid(ANNA, "500"));

            fireTimer();

            assertThat(store.closed).isEmpty();
            assertThat(last()).isInstanceOfSatisfying(LastChance.class, e -> {
                assertThat(e.seq()).isEqualTo(3);
                assertThat(e.serverTime()).isEqualTo(START.plusSeconds(20));
                assertThat(e.lot().leaderId()).isEqualTo(ANNA);
                assertThat(e.lot().closesAt()).isEqualTo(START.plusSeconds(27));
                assertThat(e.lot().lastChance()).isTrue();
            });
            assertThat(timer.delay()).isEqualTo(Duration.ofSeconds(7));
        }

        @Test
        void silenceInLastChanceSellsLot() {
            open();
            accepted(bid(ANNA, "500"));

            fireTimer();
            fireTimer();

            assertThat(last()).isInstanceOfSatisfying(LotClosed.class, e -> {
                assertThat(e.serverTime()).isEqualTo(START.plusSeconds(27));
                assertThat(e.status()).isEqualTo(LotStatus.SOLD);
                assertThat(e.lot().leaderId()).isEqualTo(ANNA);
            });
            assertThat(timer.delay()).isEqualTo(Duration.ofSeconds(3));
        }

        @Test
        void lotWithoutBidsClosesAtOnce() {
            open();

            fireTimer();

            assertThat(last()).isInstanceOf(LotClosed.class);
            assertThat(events).noneMatch(LastChance.class::isInstance);
        }

        @Test
        void bidInLastChanceStartsNormalRound() {
            open();
            accepted(bid(ANNA, "500"));
            fireTimer();
            clock.advance(6);

            assertThat(accepted(bid(BORIS, "525")).closesAt()).isEqualTo(START.plusSeconds(36));

            assertThat(timer.delay()).isEqualTo(Duration.ofSeconds(10));
            assertThat(store.live.lastChance()).isFalse();
            fireTimer();
            assertThat(last()).isInstanceOfSatisfying(LastChance.class, e -> assertThat(e.lot().leaderId()).isEqualTo(BORIS));
            fireTimer();
            assertThat(last()).isInstanceOfSatisfying(LotClosed.class, e -> assertThat(e.lot().leaderId()).isEqualTo(BORIS));
        }

        @Test
        void leaderWhoRaisesTheirMaximumDoesNotProlongLastChance() {
            open();
            accepted(bid(ANNA, "500"));
            fireTimer();

            assertThat(setMax(ANNA, "3000")).isCompleted();

            fireTimer();
            assertThat(last()).isInstanceOf(LotClosed.class);
        }

        @Test
        void pauseGivesWholeRoundBack() {
            open();
            accepted(bid(ANNA, "500"));
            fireTimer();
            pause();
            resume();

            assertThat(timer.delay()).isEqualTo(Duration.ofSeconds(20));
            fireTimer();
            assertThat(last()).isInstanceOf(LastChance.class);
        }

        @Test
        void failedLastChanceIsRepairedFromStore() {
            open();
            accepted(bid(ANNA, "500"));
            store.failure = new IllegalStateException("database is down");

            fireTimer();
            assertThat(timer.delay()).isEqualTo(Duration.ofSeconds(1));

            fireTimer();
            assertThat(last()).isInstanceOf(LotResumed.class);
            fireTimer();
            assertThat(last()).isInstanceOf(LastChance.class);
        }
    }

    @Nested
    class MaxBids {
        @Test
        void newPriceIsAnnouncedAndExtendsLot() {
            open();
            clock.advance(15);
            store.autoPrice = new BigDecimal("500");

            assertThat(setMax(ANNA, "3000")).isCompleted();

            assertThat(last()).isInstanceOfSatisfying(BidPlaced.class, e -> {
                assertThat(e.lot().leaderId()).isEqualTo(ANNA);
                assertThat(e.lot().currentBid()).isEqualByComparingTo("500");
                assertThat(e.lot().closesAt()).isEqualTo(START.plusSeconds(25));
            });
            assertThat(timer.delay()).isEqualTo(Duration.ofSeconds(10));
        }

        @Test
        void samePriceIsSilent() {
            open();
            accepted(bid(ANNA, "500"));
            Runnable before = timer.peek();
            int announced = events.size();
            clock.advance(15);

            assertThat(setMax(ANNA, "3000")).isCompleted();

            assertThat(events).hasSize(announced);
            assertThat(timer.peek()).isSameAs(before);
            accepted(bid(BORIS, "525"));
        }

        @Test
        void maxNeedsLiveLot() {
            assertRejected(setMax(ANNA, "3000"), "LOT_NOT_LIVE");
            open();
            pause();
            assertRejected(setMax(ANNA, "3000"), "LANE_PAUSED");
            assertRejected(cancelMax(ANNA), "LANE_PAUSED");
            resume();
            clock.advance(20);
            assertRejected(setMax(ANNA, "3000"), "LOT_NOT_LIVE");
            assertRejected(cancelMax(ANNA), "LOT_NOT_LIVE");
        }

        @Test
        void refusalKeepsLotOpen() {
            open();
            store.failure = new ApiException(HttpStatus.CONFLICT, ErrorCode.BID_TOO_LOW, "Too low");
            assertRejected(setMax(ANNA, "1"), "BID_TOO_LOW");
            store.failure = new ApiException(HttpStatus.CONFLICT, ErrorCode.MAX_BID_NOT_FOUND, "None");
            assertRejected(cancelMax(ANNA), "MAX_BID_NOT_FOUND");

            assertThat(cancelMax(ANNA)).isCompleted();
            assertThat(events).hasSize(1);
            accepted(bid(ANNA, "500"));
        }

        @Test
        void abandonedMaxIsSkipped() {
            open();
            CompletableFuture<Void> reply = new CompletableFuture<>();
            reply.cancel(false);
            int calls = store.calls;

            engine.handle(new SetMaxBid(10, ANNA, new BigDecimal("3000"), reply));

            assertThat(store.calls).isEqualTo(calls);
        }

        @Test
        void bidderLearnsThatProxyAnswered() {
            open();
            accepted(bid(ANNA, "500"));
            store.proxyLeader = ANNA;
            store.autoPrice = new BigDecimal("650");

            BidResult result = accepted(bid(BORIS, "600"));

            assertThat(result.amount()).isEqualByComparingTo("600");
            assertThat(result.currentBid()).isEqualByComparingTo("650");
            assertThat(result.leading()).isFalse();
            assertRejected(bid(ANNA, "700"), "ALREADY_LEADING");
        }
    }

    @Nested
    class Failures {
        @Test
        void failedCloseIsRepairedFromStore() {
            open();
            accepted(bid(ANNA, "500"));
            fireTimer();
            store.failure = new IllegalStateException("database is down");

            fireTimer();
            assertThat(timer.delay()).isEqualTo(Duration.ofSeconds(1));
            assertRejected(bid(BORIS, "600"), "LOT_NOT_LIVE");

            fireTimer();
            assertThat(last()).isInstanceOfSatisfying(LotResumed.class, e -> assertThat(e.lot().leaderId()).isEqualTo(ANNA));
            assertThat(timer.delay()).isEqualTo(Duration.ofSeconds(20));

            fireTimer();
            fireTimer();
            assertThat(last()).isInstanceOfSatisfying(LotClosed.class, e -> assertThat(e.status()).isEqualTo(LotStatus.SOLD));
        }

        @Test
        void failedBidIsReportedAndLaneRecovers() {
            open();
            store.failure = new IllegalStateException("connection lost");

            CompletableFuture<BidResult> reply = bid(ANNA, "500");

            assertThat(reply).isCompletedExceptionally();
            assertThat(failure(reply)).isInstanceOf(IllegalStateException.class);
            fireTimer();
            assertThat(last()).isInstanceOf(LotResumed.class);
            accepted(bid(ANNA, "500"));
        }

        @Test
        void anyErrorOnCloseMeansRetry() {
            open();
            store.failure = new ApiException(HttpStatus.CONFLICT, ErrorCode.INVALID_LOT_STATUS, "Unexpected status");

            fireTimer();

            assertThat(timer.delay()).isEqualTo(Duration.ofSeconds(1));
            fireTimer();
            assertThat(last()).isInstanceOf(LotResumed.class);
        }

        @Test
        void failedPauseIsReportedAndLaneRecovers() {
            open();
            store.failure = new IllegalStateException("database is down");

            assertThat(failure(pause())).isInstanceOf(IllegalStateException.class);

            fireTimer();
            assertThat(last()).isInstanceOf(LotResumed.class);
            accepted(bid(ANNA, "500"));
        }

        @Test
        void failedOpenIsRetried() {
            store.queue(10);
            store.failure = new IllegalStateException("database is down");

            engine.handle(new Start());
            assertThat(events).isEmpty();
            assertThat(timer.delay()).isEqualTo(Duration.ofSeconds(1));

            fireTimer();
            assertThat(last()).isInstanceOf(LotOpened.class);
        }

        @Test
        void brokenListenerDoesNotAffectBids() {
            engine = engine(e -> {
                throw new IllegalStateException("broker is down");
            });
            open();

            accepted(bid(ANNA, "500"));
            accepted(bid(BORIS, "525"));

            assertThat(store.live.leaderId()).isEqualTo(BORIS);
        }
    }

    @Nested
    class Pauses {
        @Test
        void pausedLaneIsFrozen() {
            open();
            accepted(bid(ANNA, "500"));

            assertThat(pause()).isCompleted();

            assertThat(store.paused).isTrue();
            assertThat(last()).isInstanceOf(LaneEvent.LanePaused.class);
            assertRejected(bid(BORIS, "525"), "LANE_PAUSED");
            fireTimer();
            assertThat(store.closed).isEmpty();
            assertThat(last()).isInstanceOf(LaneEvent.LanePaused.class);
        }

        @Test
        void resumedLotGetsFullWindow() {
            open();
            accepted(bid(ANNA, "500"));
            clock.advance(15);
            pause();
            clock.advance(3600);

            assertThat(resume()).isCompleted();

            assertThat(last()).isInstanceOfSatisfying(LotResumed.class, e -> {
                assertThat(e.lot().leaderId()).isEqualTo(ANNA);
                assertThat(e.lot().closesAt()).isEqualTo(START.plusSeconds(3635));
            });
            assertThat(timer.delay()).isEqualTo(Duration.ofSeconds(20));
            accepted(bid(BORIS, "525"));
        }

        @Test
        void pauseBetweenLotsHoldsNextLot() {
            store.queue(10, 11);
            engine.handle(new Start());
            fireTimer();
            pause();
            fireTimer();
            assertThat(store.live).isNull();

            resume();

            assertThat(last()).isInstanceOfSatisfying(LotOpened.class, e -> assertThat(e.lot().id()).isEqualTo(11));
        }

        @Test
        void pauseAndResumeMustAlternate() {
            open();

            assertRejected(resume(), "INVALID_LANE_STATUS");
            pause();
            assertRejected(pause(), "INVALID_LANE_STATUS");
            resume();
            assertRejected(resume(), "INVALID_LANE_STATUS");
        }
    }

    @Nested
    class Loop {
        @Test
        void commandsFromManyThreadsAreHandledOneByOne() throws Exception {
            store.queue(10);
            engine.submit(new Start());
            Thread thread = Thread.ofVirtual().start(engine);

            List<CompletableFuture<BidResult>> replies = new ArrayList<>();
            for (int i = 0; i < 50; i++) {
                replies.add(new CompletableFuture<>());
            }
            try (ExecutorService pool = Executors.newVirtualThreadPerTaskExecutor()) {
                for (int i = 0; i < 50; i++) {
                    long bidder = i + 1;
                    BigDecimal amount = new BigDecimal(500 + i * 100);
                    CompletableFuture<BidResult> reply = replies.get(i);
                    pool.submit(() -> engine.submit(new PlaceBid(10, bidder, amount, reply)));
                }
            }
            for (CompletableFuture<BidResult> reply : replies) {
                reply.handle((r, e) -> null).get(5, TimeUnit.SECONDS);
            }
            engine.submit(new Shutdown());
            thread.join();

            long accepted = replies.stream().filter(r -> !r.isCompletedExceptionally()).count();
            assertThat(store.amounts).hasSize((int) accepted).isSorted().doesNotHaveDuplicates();
            assertThat(store.live.currentBid()).isEqualByComparingTo("5400");
            assertThat(events).extracting(LaneEvent::seq)
                .containsExactlyElementsOf(LongStream.rangeClosed(1, accepted + 1).boxed().toList());
        }

        @Test
        void shutdownRejectsWaitingBids() throws Exception {
            store.queue(10);
            CompletableFuture<BidResult> before = new CompletableFuture<>();
            CompletableFuture<BidResult> after = new CompletableFuture<>();
            CompletableFuture<Void> pause = new CompletableFuture<>();
            engine.submit(new Start());
            engine.submit(new PlaceBid(10, ANNA, new BigDecimal("500"), before));
            engine.submit(new Shutdown());
            engine.submit(new PlaceBid(10, BORIS, new BigDecimal("525"), after));
            engine.submit(new Pause(pause));

            Thread.ofVirtual().start(engine).join();

            assertThat(before).isCompleted();
            assertRejected(after, "LOT_NOT_LIVE");
            assertRejected(pause, "LOT_NOT_LIVE");
            assertThat(store.live.leaderId()).isEqualTo(ANNA);
        }

        @Test
        void loopEndsWithLane() throws Exception {
            engine.submit(new Start());

            Thread.ofVirtual().start(engine).join();

            assertThat(last()).isInstanceOf(LaneFinished.class);
        }
    }

    private LaneEngine engine(Consumer<LaneEvent> listener) {
        BidSteps steps = new BidSteps(new BiddingProperties(
            List.of(step("0", "25"), step("1000", "50"), step("5000", "100"), step("15000", "250")), Duration.ofHours(24)));
        LaneProperties props = new LaneProperties(
            Duration.ofSeconds(20), Duration.ofSeconds(10), Duration.ofSeconds(7), Duration.ofSeconds(3), Duration.ofSeconds(1), Duration.ofSeconds(3));
        return new LaneEngine(LANE, store, steps, props, timer, clock, listener);
    }

    private static Step step(String from, String step) {
        return new Step(new BigDecimal(from), new BigDecimal(step));
    }

    private void open() {
        store.queue(10);
        engine.handle(new Start());
    }

    private void fireTimer() {
        Runnable task = timer.peek();
        clock.now = timer.fireAt();
        task.run();
        engine.handle(engine.poll());
    }

    private CompletableFuture<BidResult> bid(long bidder, String amount) {
        return bid(10, bidder, amount);
    }

    private CompletableFuture<BidResult> bid(long lot, long bidder, String amount) {
        CompletableFuture<BidResult> reply = new CompletableFuture<>();
        engine.handle(new PlaceBid(lot, bidder, new BigDecimal(amount), reply));
        return reply;
    }

    private CompletableFuture<Void> setMax(long bidder, String max) {
        CompletableFuture<Void> reply = new CompletableFuture<>();
        engine.handle(new SetMaxBid(10, bidder, new BigDecimal(max), reply));
        return reply;
    }

    private CompletableFuture<Void> cancelMax(long bidder) {
        CompletableFuture<Void> reply = new CompletableFuture<>();
        engine.handle(new CancelMaxBid(10, bidder, reply));
        return reply;
    }

    private CompletableFuture<Void> pause() {
        CompletableFuture<Void> reply = new CompletableFuture<>();
        engine.handle(new Pause(reply));
        return reply;
    }

    private CompletableFuture<Void> resume() {
        CompletableFuture<Void> reply = new CompletableFuture<>();
        engine.handle(new Resume(reply));
        return reply;
    }

    private LaneEvent last() {
        return events.getLast();
    }

    private static BidResult accepted(CompletableFuture<BidResult> reply) {
        assertThat(reply).isCompleted();
        return reply.join();
    }

    private static void assertRejected(CompletableFuture<?> reply, String code) {
        assertThat(failure(reply)).isInstanceOfSatisfying(ApiException.class, e -> {
            assertThat(e.getCode()).hasToString(code);
            assertThat(e.getStatus()).isEqualTo(HttpStatus.CONFLICT);
        });
    }

    private static Throwable failure(CompletableFuture<?> reply) {
        assertThat(reply).isDone();
        Throwable thrown = catchThrowable(reply::get);
        return thrown instanceof ExecutionException ? thrown.getCause() : thrown;
    }

    private static LiveLot lot(long id, String currentBid, Long leader, Instant closesAt) {
        return new LiveLot(id, SELLER, new BigDecimal("500"), null,
            currentBid == null ? null : new BigDecimal(currentBid), leader, closesAt, false, 0);
    }

    private static class FakeClock extends Clock {
        private Instant now = START;

        void advance(long seconds) {
            now = now.plusSeconds(seconds);
        }

        @Override
        public Instant instant() {
            return now;
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }
    }

    private class FakeTimer implements LaneTimer {
        private Runnable task;
        private Duration delay;
        private Instant scheduledAt;

        @Override
        public void schedule(Duration delay, Runnable task) {
            this.delay = delay;
            this.task = task;
            this.scheduledAt = clock.instant();
        }

        Runnable peek() {
            return task;
        }

        Duration delay() {
            return delay;
        }

        Instant fireAt() {
            return scheduledAt.plus(delay);
        }
    }

    private class FakeStore implements LiveLotStore {
        private final Deque<Long> waiting = new ArrayDeque<>();
        private final List<Long> closed = new ArrayList<>();
        private final List<BigDecimal> amounts = new ArrayList<>();
        private LiveLot live;
        private RuntimeException failure;
        private BigDecimal autoPrice;
        private Long proxyLeader;
        private boolean finished;
        private boolean paused;
        private int calls;

        void queue(long... lots) {
            for (long lot : lots) {
                waiting.add(lot);
            }
        }

        private void call() {
            calls++;
            if (failure != null) {
                RuntimeException e = failure;
                failure = null;
                throw e;
            }
        }

        @Override
        public Optional<LiveLot> openNext(long laneId, Instant closesAt) {
            call();
            assertThat(live).isNull();
            if (waiting.isEmpty()) {
                return Optional.empty();
            }
            live = lot(waiting.poll(), null, null, closesAt);
            return Optional.of(live);
        }

        @Override
        public LiveLot placeBid(LiveLot lot, long bidderId, BigDecimal amount, Instant closesAt) {
            call();
            assertThat(lot).isEqualTo(live);
            amounts.add(amount);
            live = new LiveLot(lot.id(), lot.sellerId(), lot.startingBid(), lot.reservePrice(),
                proxyLeader == null ? amount : autoPrice, proxyLeader == null ? bidderId : proxyLeader, closesAt, false, lot.version() + 1);
            return live;
        }

        @Override
        public LiveLot setMaxBid(LiveLot lot, long bidderId, BigDecimal maxAmount, Instant closesAt) {
            call();
            assertThat(lot).isEqualTo(live);
            if (autoPrice != null) {
                live = new LiveLot(lot.id(), lot.sellerId(), lot.startingBid(), lot.reservePrice(),
                    autoPrice, bidderId, closesAt, false, lot.version() + 1);
            }
            return live;
        }

        @Override
        public void cancelMaxBid(LiveLot lot, long bidderId) {
            call();
        }

        @Override
        public LiveLot startLastChance(LiveLot lot, Instant closesAt) {
            call();
            assertThat(lot).isEqualTo(live);
            live = new LiveLot(lot.id(), lot.sellerId(), lot.startingBid(), lot.reservePrice(),
                lot.currentBid(), lot.leaderId(), closesAt, true, lot.version() + 1);
            return live;
        }

        @Override
        public LotStatus close(LiveLot lot, Instant now) {
            call();
            assertThat(lot).isEqualTo(live);
            closed.add(lot.id());
            live = null;
            return lot.leaderId() == null ? LotStatus.NOT_SOLD : LotStatus.SOLD;
        }

        @Override
        public void finishLane(long laneId) {
            call();
            finished = true;
        }

        @Override
        public void pauseLane(long laneId) {
            call();
            paused = true;
        }

        @Override
        public Optional<LiveLot> resumeLane(long laneId, Instant closesAt) {
            call();
            paused = false;
            if (live == null) {
                return Optional.empty();
            }
            live = new LiveLot(live.id(), live.sellerId(), live.startingBid(), live.reservePrice(),
                live.currentBid(), live.leaderId(), closesAt, false, live.version() + 1);
            return Optional.of(live);
        }
    }
}
