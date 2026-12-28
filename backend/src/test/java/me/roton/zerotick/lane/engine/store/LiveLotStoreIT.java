package me.roton.zerotick.lane.engine.store;

import me.roton.zerotick.ApiIT;
import me.roton.zerotick.common.error.ApiException;
import me.roton.zerotick.lot.LotStatus;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.orm.ObjectOptimisticLockingFailureException;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class LiveLotStoreIT extends ApiIT {
    private static final Instant NOW = Instant.now().truncatedTo(ChronoUnit.SECONDS);
    private static final Instant CLOSES_AT = NOW.plusSeconds(20);

    @Autowired
    private LiveLotStore store;

    private String sellerEmail;
    private String seller;
    private long anna;
    private long boris;

    @AfterEach
    void walletsMatchLots() {
        assertWalletsConsistent();
    }

    @BeforeEach
    void newUsers() throws Exception {
        sellerEmail = uniqueEmail();
        seller = sellerToken(sellerEmail);
        anna = buyer();
        boris = buyer();
    }

    @Test
    void lotsOpenOneByOne() throws Exception {
        long first = listLot(seller, "500", "2500");
        long second = listLot(seller, "700", "null");
        long lane = scheduleLane(second, first);

        LiveLot opened = store.openNext(lane, CLOSES_AT).orElseThrow();

        assertThat(opened.id()).isEqualTo(second);
        assertThat(opened.sellerId()).isEqualTo(userId(sellerEmail));
        assertThat(opened.startingBid()).isEqualByComparingTo("700");
        assertThat(opened.reservePrice()).isNull();
        assertThat(opened.currentBid()).isNull();
        assertThat(opened.leaderId()).isNull();
        assertThat(opened.closesAt()).isEqualTo(CLOSES_AT);
        assertThat(lot(second)).containsEntry("status", "LIVE");
        assertThat(lot(first)).containsEntry("status", "PRE_BIDDING");
        assertThat(lane(lane)).containsEntry("current_lot_id", second);

        store.close(opened, NOW);
        assertThat(store.openNext(lane, CLOSES_AT).orElseThrow().id()).isEqualTo(first);
        assertThat(lane(lane)).containsEntry("current_lot_id", first);
        assertThat(store.openNext(lane, CLOSES_AT)).isEmpty();
    }

    @Test
    void finishedLaneHasNoCurrentLot() throws Exception {
        long lane = scheduleLane(listLot(seller, "500", "null"));
        LiveLot opened = store.openNext(lane, CLOSES_AT).orElseThrow();
        store.close(opened, NOW);

        store.finishLane(lane);

        assertThat(lane(lane)).containsEntry("status", "FINISHED").containsEntry("current_lot_id", null);
    }

    @Test
    void firstBidReservesMoney() throws Exception {
        LiveLot opened = openLot("500", "null");
        Instant extended = CLOSES_AT.plusSeconds(10);

        LiveLot updated = store.placeBid(opened, anna, new BigDecimal("500"), extended);

        assertThat(updated.currentBid()).isEqualByComparingTo("500");
        assertThat(updated.leaderId()).isEqualTo(anna);
        assertThat(updated.closesAt()).isEqualTo(extended);
        assertThat(updated.version()).isEqualTo(((Number) lot(opened.id()).get("version")).longValue());
        assertThat(lot(opened.id())).containsEntry("leader_id", anna).containsEntry("current_bid", new BigDecimal("500.00"));
        assertThat(reserved(anna)).isEqualByComparingTo("500");
        assertThat(ledger(opened.id())).containsExactly(anna + " RESERVE 500.00");
        assertThat(bids(opened.id())).containsExactly(anna + " MANUAL 500.00");
    }

    @Test
    void outbidUserGetsMoneyBack() throws Exception {
        LiveLot lot = openLot("500", "null");

        lot = store.placeBid(lot, anna, new BigDecimal("500"), CLOSES_AT);
        lot = store.placeBid(lot, boris, new BigDecimal("525"), CLOSES_AT);
        assertThat(reserved(anna)).isEqualByComparingTo("0");
        assertThat(reserved(boris)).isEqualByComparingTo("525");

        lot = store.placeBid(lot, anna, new BigDecimal("550.50"), CLOSES_AT);
        assertThat(reserved(anna)).isEqualByComparingTo("550.50");
        assertThat(reserved(boris)).isEqualByComparingTo("0");

        assertThat(ledger(lot.id())).containsExactlyInAnyOrder(
            anna + " RESERVE 500.00",
            anna + " RELEASE 500.00", boris + " RESERVE 525.00",
            boris + " RELEASE 525.00", anna + " RESERVE 550.50"
        );
        assertThat(bids(lot.id())).containsExactly(
            anna + " MANUAL 500.00", boris + " MANUAL 525.00", anna + " MANUAL 550.50"
        );
    }

    @Test
    void buyingPowerIsSharedBetweenLots() throws Exception {
        LiveLot first = openLot("500", "null");
        LiveLot second = openLot("500", "null");
        store.placeBid(first, anna, new BigDecimal("19000"), CLOSES_AT);

        assertInsufficient(() -> store.placeBid(second, anna, new BigDecimal("1000.01"), CLOSES_AT));
        store.placeBid(second, anna, new BigDecimal("1000"), CLOSES_AT);

        assertThat(reserved(anna)).isEqualByComparingTo("20000");
    }

    @Test
    void failedBidChangesNothing() throws Exception {
        LiveLot opened = openLot("500", "null");
        LiveLot led = store.placeBid(opened, anna, new BigDecimal("500"), CLOSES_AT);
        List<Object> before = snapshot(led.id());

        assertInsufficient(() -> store.placeBid(led, boris, new BigDecimal("20000.01"), CLOSES_AT.plusSeconds(10)));

        assertThat(snapshot(led.id())).isEqualTo(before);
    }

    @Test
    void lastChanceLastsUntilNextBid() throws Exception {
        LiveLot led = store.placeBid(openLot("500", "null"), anna, new BigDecimal("500"), CLOSES_AT);
        Instant later = CLOSES_AT.plusSeconds(7);

        LiveLot lastChance = store.startLastChance(led, later);

        assertThat(lastChance.lastChance()).isTrue();
        assertThat(lastChance.closesAt()).isEqualTo(later);
        assertThat(lastChance.leaderId()).isEqualTo(anna);
        assertThat(lot(led.id())).containsEntry("last_chance", true).containsEntry("status", "LIVE");
        assertThatThrownBy(() -> store.startLastChance(led, later))
            .isInstanceOf(ObjectOptimisticLockingFailureException.class);

        LiveLot next = store.placeBid(lastChance, boris, new BigDecimal("525"), later.plusSeconds(10));
        assertThat(next.lastChance()).isFalse();
        assertThat(lot(led.id())).containsEntry("last_chance", false);
    }

    @Test
    void closedLotHasNoLastChance() throws Exception {
        LiveLot led = store.placeBid(openLot("500", "null"), anna, new BigDecimal("500"), CLOSES_AT);

        assertThat(store.close(store.startLastChance(led, CLOSES_AT), NOW)).isEqualTo(LotStatus.SOLD);

        assertThat(lot(led.id())).containsEntry("last_chance", false);
    }

    @Test
    void staleLotIsRejected() throws Exception {
        LiveLot opened = openLot("500", "null");
        LiveLot led = store.placeBid(opened, anna, new BigDecimal("500"), CLOSES_AT);
        List<Object> before = snapshot(led.id());

        assertThatThrownBy(() -> store.placeBid(opened, boris, new BigDecimal("600"), CLOSES_AT))
            .isInstanceOf(ObjectOptimisticLockingFailureException.class);
        assertThatThrownBy(() -> store.close(opened, NOW))
            .isInstanceOf(ObjectOptimisticLockingFailureException.class);

        assertThat(snapshot(led.id())).isEqualTo(before);
    }

    @Test
    void lotWithoutBidsIsNotSold() throws Exception {
        LiveLot opened = openLot("500", "2500");

        assertThat(store.close(opened, NOW)).isEqualTo(LotStatus.NOT_SOLD);

        assertThat(lot(opened.id()))
            .containsEntry("status", "NOT_SOLD").containsEntry("sold_at", null).containsEntry("approval_deadline", null);
    }

    @Test
    void bidBelowReserveWaitsForApproval() throws Exception {
        LiveLot led = store.placeBid(openLot("500", "2500"), anna, new BigDecimal("2499.99"), CLOSES_AT);

        assertThat(store.close(led, NOW)).isEqualTo(LotStatus.ON_APPROVAL);

        assertThat(lot(led.id())).containsEntry("status", "ON_APPROVAL").containsEntry("sold_at", null);
        assertThat(instant(led.id(), "approval_deadline")).isEqualTo(NOW.plus(24, ChronoUnit.HOURS));
        assertThat(reserved(anna)).isEqualByComparingTo("2499.99");
    }

    @Test
    void bidReachingReserveIsSold() throws Exception {
        LiveLot withReserve = store.placeBid(openLot("500", "2500"), anna, new BigDecimal("2500"), CLOSES_AT);
        LiveLot withoutReserve = store.placeBid(openLot("500", "null"), boris, new BigDecimal("500"), CLOSES_AT);

        assertThat(store.close(withReserve, NOW)).isEqualTo(LotStatus.SOLD);
        assertThat(store.close(withoutReserve, NOW)).isEqualTo(LotStatus.SOLD);

        assertThat(lot(withReserve.id())).containsEntry("status", "SOLD").containsEntry("approval_deadline", null);
        assertThat(instant(withReserve.id(), "sold_at")).isEqualTo(NOW);
        assertThat(reserved(anna)).isEqualByComparingTo("2500");
        assertThat(reserved(boris)).isEqualByComparingTo("500");
    }

    @Test
    void resumedLotKeepsBidAndGetsNewWindow() throws Exception {
        LiveLot led = store.placeBid(openLot("500", "null"), anna, new BigDecimal("500"), CLOSES_AT);
        long lane = ((Number) lot(led.id()).get("lane_id")).longValue();

        store.pauseLane(lane);
        assertThat(lane(lane)).containsEntry("status", "PAUSED").containsEntry("current_lot_id", led.id());

        LiveLot resumed = store.resumeLane(lane, CLOSES_AT.plusSeconds(60)).orElseThrow();
        assertThat(lane(lane)).containsEntry("status", "RUNNING");
        assertThat(resumed.id()).isEqualTo(led.id());
        assertThat(resumed.currentBid()).isEqualByComparingTo("500");
        assertThat(resumed.leaderId()).isEqualTo(anna);
        assertThat(resumed.closesAt()).isEqualTo(CLOSES_AT.plusSeconds(60));
        assertThat(instant(led.id(), "closes_at")).isEqualTo(CLOSES_AT.plusSeconds(60));

        LiveLot outbid = store.placeBid(resumed, boris, new BigDecimal("525"), CLOSES_AT.plusSeconds(60));
        assertThat(outbid.leaderId()).isEqualTo(boris);
    }

    @Test
    void nothingToResumeBetweenLots() throws Exception {
        LiveLot opened = openLot("500", "null");
        long lane = ((Number) lot(opened.id()).get("lane_id")).longValue();
        store.close(opened, NOW);

        assertThat(store.resumeLane(lane, CLOSES_AT)).isEmpty();
        assertThat(lane(lane)).containsEntry("status", "RUNNING");
    }

    @Test
    void parallelLanesDoNotDeadlock() throws Exception {
        LiveLot first = store.placeBid(openLot("500", "null"), anna, new BigDecimal("500"), CLOSES_AT);
        LiveLot second = store.placeBid(openLot("500", "null"), boris, new BigDecimal("500"), CLOSES_AT);
        CyclicBarrier barrier = new CyclicBarrier(2);

        try (ExecutorService pool = Executors.newFixedThreadPool(2)) {
            Future<LiveLot> firstLane = pool.submit(() -> duel(first, boris, anna, barrier));
            Future<LiveLot> secondLane = pool.submit(() -> duel(second, anna, boris, barrier));

            assertThat(firstLane.get(30, TimeUnit.SECONDS).leaderId()).isEqualTo(anna);
            assertThat(secondLane.get(30, TimeUnit.SECONDS).leaderId()).isEqualTo(boris);
        }

        assertThat(reserved(anna)).isEqualByComparingTo("1500");
        assertThat(reserved(boris)).isEqualByComparingTo("1500");
    }

    private LiveLot duel(LiveLot lot, long next, long afterNext, CyclicBarrier barrier) throws Exception {
        LiveLot current = lot;
        for (int i = 1; i <= 40; i++) {
            barrier.await(10, TimeUnit.SECONDS);
            BigDecimal amount = new BigDecimal(500 + i * 25);
            current = store.placeBid(current, i % 2 == 1 ? next : afterNext, amount, CLOSES_AT);
        }
        return current;
    }

    private LiveLot openLot(String startingBid, String reservePrice) throws Exception {
        long lane = scheduleLane(listLot(seller, startingBid, reservePrice));
        return store.openNext(lane, CLOSES_AT).orElseThrow();
    }

    private long buyer() throws Exception {
        String email = uniqueEmail();
        register(email);
        return userId(email);
    }

    private static void assertInsufficient(ThrowingCallable bid) {
        assertThatThrownBy(bid).isInstanceOfSatisfying(ApiException.class, e -> {
            assertThat(e.getStatus().value()).isEqualTo(409);
            assertThat(e.getCode()).hasToString("INSUFFICIENT_BUYING_POWER");
        });
    }

    private List<Object> snapshot(long lotId) {
        List<Object> rows = new ArrayList<>();
        rows.add(lot(lotId));
        rows.add(bids(lotId));
        rows.add(ledger(lotId));
        rows.add(reserved(anna));
        rows.add(reserved(boris));
        return rows;
    }

    private Map<String, Object> lot(long id) {
        return jdbc.queryForMap("select * from lots where id = ?", id);
    }

    private Map<String, Object> lane(long id) {
        return jdbc.queryForMap("select * from lanes where id = ?", id);
    }

    private Instant instant(long lotId, String column) {
        return jdbc.queryForObject("select " + column + " from lots where id = ?", java.sql.Timestamp.class, lotId).toInstant();
    }

    private BigDecimal reserved(long userId) {
        return jdbc.queryForObject("select reserved from wallets where user_id = ?", BigDecimal.class, userId);
    }

    private List<String> ledger(long lotId) {
        return jdbc.queryForList(
            "select user_id || ' ' || type || ' ' || amount from wallet_ledger where lot_id = ? order by id", String.class, lotId);
    }

    private List<String> bids(long lotId) {
        return jdbc.queryForList(
            "select bidder_id || ' ' || source || ' ' || amount from bids where lot_id = ? order by id", String.class, lotId);
    }
}
