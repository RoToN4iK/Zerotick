package me.roton.zerotick.lane.runtime;

import me.roton.zerotick.ApiIT;
import me.roton.zerotick.bidding.BidSteps;
import me.roton.zerotick.common.error.ApiException;
import me.roton.zerotick.lane.LaneRepository;
import me.roton.zerotick.lane.engine.LaneEvent;
import me.roton.zerotick.lane.engine.LaneProperties;
import me.roton.zerotick.lane.engine.store.LiveLotStore;
import me.roton.zerotick.lane.engine.timer.LaneTimer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.springframework.beans.factory.annotation.Autowired;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;

@Timeout(40)
class LaneRecoveryIT extends ApiIT {
    @Autowired
    private LiveLotStore store;
    @Autowired
    private LaneRepository lanes;
    @Autowired
    private BidSteps steps;
    @Autowired
    private LaneProperties props;
    @Autowired
    private LaneTimer timer;
    @Autowired
    private Clock clock;

    private final List<LaneEvent> events = new CopyOnWriteArrayList<>();
    private final List<LaneRegistry> servers = new CopyOnWriteArrayList<>();
    private String seller;
    private long anna;
    private long boris;

    @BeforeEach
    void newUsers() throws Exception {
        jdbc.update("update lanes set status = 'FINISHED' where status in ('RUNNING', 'PAUSED')");
        seller = sellerToken(uniqueEmail());
        anna = quickBuyer(2000);
        boris = quickBuyer(2000);
    }

    @AfterEach
    void stopServers() {
        servers.forEach(LaneRegistry::stopAll);
        assertWalletsConsistent();
    }

    @Test
    void liveLotContinuesAfterRestart() throws Exception {
        long lot = listLot(seller, "500", "null");
        long lane = runningLane(lot);
        LaneRegistry first = server();
        first.start(lane);
        waitForLot(lot, "LIVE");
        bid(first, lane, lot, anna, "500");
        first.stopAll();
        Thread.sleep(1500);
        events.clear();

        Instant restartedAt = clock.instant();
        LaneRegistry second = restart();

        await().until(() -> !events.isEmpty());
        assertThat(events.getFirst()).isInstanceOfSatisfying(LaneEvent.LotResumed.class, e -> {
            assertThat(e.lot().id()).isEqualTo(lot);
            assertThat(e.lot().leaderId()).isEqualTo(anna);
            assertThat(e.lot().currentBid()).isEqualByComparingTo("500");
            assertThat(e.lot().closesAt()).isAfterOrEqualTo(restartedAt.plus(props.openingWindow()));
        });
        assertRejected(second, lane, lot, boris, "524", "BID_TOO_LOW");
        bid(second, lane, lot, boris, "525");
        waitForLot(lot, "SOLD");
        assertThat(leader(lot)).isEqualTo(boris);
    }

    @Test
    void crashBetweenLotsOpensNextLot() throws Exception {
        long first = listLot(seller, "500", "null");
        long second = listLot(seller, "700", "null");
        long lane = runningLane(first, second);
        store.close(store.openNext(lane, clock.instant()).orElseThrow(), clock.instant());

        restart();

        waitForLot(second, "LIVE");
        assertThat(lotStatus(first)).isEqualTo("NOT_SOLD");
    }

    @Test
    void crashRightAfterStartOpensFirstLot() throws Exception {
        long lot = listLot(seller, "500", "null");
        runningLane(lot);

        restart();

        waitForLot(lot, "LIVE");
    }

    @Test
    void pausedLaneStaysPausedAfterRestart() throws Exception {
        long lot = listLot(seller, "500", "null");
        long lane = runningLane(lot);
        LaneRegistry first = server();
        first.start(lane);
        waitForLot(lot, "LIVE");
        bid(first, lane, lot, anna, "500");
        gateway(first).pause(lane);
        first.stopAll();

        LaneRegistry second = restart();
        assertRejected(second, lane, lot, boris, "525", "LANE_PAUSED");
        assertThat(laneStatus(lane)).isEqualTo("PAUSED");

        gateway(second).resume(lane);
        assertThat(laneStatus(lane)).isEqualTo("RUNNING");
        bid(second, lane, lot, boris, "525");
        assertThat(leader(lot)).isEqualTo(boris);
    }

    @Test
    void onlyInterruptedLanesAreRecovered() throws Exception {
        long scheduled = scheduleLane(listLot(seller, "500", "null"));
        long finished = runningLane();
        jdbc.update("update lanes set status = 'FINISHED' where id = ?", finished);

        LaneRegistry server = restart();

        assertThat(server.find(scheduled)).isEmpty();
        assertThat(server.find(finished)).isEmpty();
    }

    @Test
    void shutdownWaitsForEngines() throws Exception {
        LaneRegistry server = server();
        List<Long> running = new CopyOnWriteArrayList<>();
        for (int i = 0; i < 5; i++) {
            long lot = listLot(seller, "500", "null");
            long lane = runningLane(lot);
            server.start(lane);
            running.add(lane);
        }

        server.stopAll();

        assertThat(running).allSatisfy(lane -> assertThat(server.find(lane)).isEmpty());
    }

    private LaneRegistry server() {
        LaneRegistry registry = new LaneRegistry(store, steps, props, timer, clock, event -> events.add((LaneEvent) event));
        servers.add(registry);
        return registry;
    }

    private LaneRegistry restart() throws Exception {
        LaneRegistry registry = server();
        new LaneRecovery(lanes, registry).run(null);
        return registry;
    }

    private LaneGateway gateway(LaneRegistry registry) {
        return new LaneGateway(registry, lanes, props);
    }

    private long runningLane(long... lots) throws Exception {
        long lane = scheduleLane(lots);
        jdbc.update("update lanes set status = 'RUNNING' where id = ?", lane);
        return lane;
    }

    private void bid(LaneRegistry server, long lane, long lot, long bidder, String amount) {
        gateway(server).placeBid(lane, lot, bidder, new BigDecimal(amount));
    }

    private void assertRejected(LaneRegistry server, long lane, long lot, long bidder, String amount, String code) {
        assertThatThrownBy(() -> bid(server, lane, lot, bidder, amount))
            .isInstanceOfSatisfying(ApiException.class, e -> assertThat(e.getCode()).hasToString(code));
    }

    private void waitForLot(long lot, String status) {
        await().atMost(Duration.ofSeconds(10)).pollInterval(Duration.ofMillis(50))
            .untilAsserted(() -> assertThat(lotStatus(lot)).isEqualTo(status));
    }

    private String lotStatus(long lot) {
        return jdbc.queryForObject("select status from lots where id = ?", String.class, lot);
    }

    private String laneStatus(long lane) {
        return jdbc.queryForObject("select status from lanes where id = ?", String.class, lane);
    }

    private long leader(long lot) {
        return jdbc.queryForObject("select leader_id from lots where id = ?", Long.class, lot);
    }
}
