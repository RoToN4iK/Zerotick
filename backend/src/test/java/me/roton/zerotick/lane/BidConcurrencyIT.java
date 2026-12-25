package me.roton.zerotick.lane;

import me.roton.zerotick.ApiIT;
import me.roton.zerotick.common.error.ApiException;
import me.roton.zerotick.lane.runtime.LaneGateway;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.springframework.beans.factory.annotation.Autowired;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

@Timeout(60)
class BidConcurrencyIT extends ApiIT {
    private static final String ACCEPTED = "ACCEPTED";

    @Autowired
    private LaneGateway laneGateway;

    private String seller;

    @BeforeEach
    void newSeller() throws Exception {
        seller = sellerToken(uniqueEmail());
    }

    @AfterEach
    void walletsMatchLots() {
        assertWalletsConsistent();
    }

    @Test
    void fiftyBiddersOnOneLot() throws Exception {
        long lot = listLot(seller, "100", "null");
        long lane = startLane(lot);
        waitForLots("LIVE", lot);

        List<Callable<String>> tasks = new ArrayList<>();
        for (int i = 0; i < 50; i++) {
            long bidder = quickBuyer(2000);
            for (int j = 0; j < 4; j++) {
                String amount = String.valueOf(100 + (i * 7 + j * 50) % 200 * 25);
                tasks.add(() -> bid(lane, lot, bidder, amount));
            }
        }
        List<String> answers = together(tasks);

        assertThat(answers).hasSize(200).isSubsetOf(ACCEPTED, "BID_TOO_LOW", "ALREADY_LEADING");
        List<BigDecimal> amounts = jdbc.queryForList(
            "select amount from bids where lot_id = ? order by id", BigDecimal.class, lot);
        assertThat(amounts).hasSize((int) answers.stream().filter(ACCEPTED::equals).count()).isSorted().doesNotHaveDuplicates();
        assertThat(jdbc.queryForObject("select current_bid from lots where id = ?", BigDecimal.class, lot))
            .isEqualByComparingTo(amounts.getLast());
    }

    @Test
    void sameBiddersInTwoLanes() throws Exception {
        long firstLot = listLot(seller, "100", "null");
        long secondLot = listLot(seller, "100", "null");
        long firstLane = startLane(firstLot);
        long secondLane = startLane(secondLot);
        waitForLots("LIVE", firstLot, secondLot);
        long anna = quickBuyer(2000);
        long boris = quickBuyer(2000);

        List<Callable<String>> tasks = new ArrayList<>();
        for (int i = 0; i < 60; i++) {
            String amount = String.valueOf(100 + i * 25);
            boolean even = i % 2 == 0;
            tasks.add(() -> bid(firstLane, firstLot, even ? anna : boris, amount));
            tasks.add(() -> bid(secondLane, secondLot, even ? boris : anna, amount));
        }

        assertThat(together(tasks)).contains(ACCEPTED).doesNotContain("RESULT_UNKNOWN", "INSUFFICIENT_BUYING_POWER");
    }

    @Test
    void limitIsEnoughForOneOfTwoBids() throws Exception {
        long firstLot = listLot(seller, "600", "null");
        long secondLot = listLot(seller, "600", "null");
        long firstLane = startLane(firstLot);
        long secondLane = startLane(secondLot);
        waitForLots("LIVE", firstLot, secondLot);

        for (int i = 0; i < 8; i++) {
            long bidder = quickBuyer(100 + i * 10);
            String amount = String.valueOf(600 + i * 50);

            List<String> answers = together(List.of(
                () -> bid(firstLane, firstLot, bidder, amount),
                () -> bid(secondLane, secondLot, bidder, amount)
            ));

            assertThat(answers).containsOnlyOnce(ACCEPTED).containsOnlyOnce("INSUFFICIENT_BUYING_POWER");
            long other = quickBuyer(2000);
            assertThat(bid(firstLane, firstLot, other, String.valueOf(625 + i * 50))).isEqualTo(ACCEPTED);
            assertThat(bid(secondLane, secondLot, other, String.valueOf(625 + i * 50))).isEqualTo(ACCEPTED);
        }
    }

    @Test
    void bidsAndMaxBidsInTwoLanes() throws Exception {
        long firstLot = listLot(seller, "100", "null");
        long secondLot = listLot(seller, "100", "null");
        long firstLane = startLane(firstLot);
        long secondLane = startLane(secondLot);
        waitForLots("LIVE", firstLot, secondLot);
        List<Long> bidders = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            bidders.add(quickBuyer(i % 2 == 0 ? 2000 : 150));
        }

        List<Callable<String>> tasks = new ArrayList<>();
        for (int i = 0; i < 90; i++) {
            long lane = i % 2 == 0 ? firstLane : secondLane;
            long lot = i % 2 == 0 ? firstLot : secondLot;
            long bidder = bidders.get(i * 5 % 6);
            BigDecimal amount = new BigDecimal(100 + i * 53 % 90 * 25);
            tasks.add(i % 3 == 0 ? () -> bid(lane, lot, bidder, amount.toString()) : () -> setMax(lane, lot, bidder, amount));
        }

        assertThat(together(tasks)).contains(ACCEPTED)
            .isSubsetOf(ACCEPTED, "BID_TOO_LOW", "ALREADY_LEADING", "INSUFFICIENT_BUYING_POWER");
        for (long lot : new long[]{firstLot, secondLot}) {
            assertThat(jdbc.queryForList("select amount from bids where lot_id = ? order by id", BigDecimal.class, lot)).isSorted();
            assertThat(jdbc.queryForObject("""
                select count(*) from max_bids m join lots l on l.id = m.lot_id
                where m.lot_id = ? and m.status = 'ACTIVE' and m.bidder_id <> l.leader_id
                """, Integer.class, lot)).isZero();
        }
    }

    @Test
    void cancelRacesWithOpening() throws Exception {
        List<Long> canceled = new ArrayList<>();
        List<Long> next = new ArrayList<>();
        List<Long> lanes = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            canceled.add(listLot(seller, "500", "null"));
            next.add(listLot(seller, "500", "null"));
            lanes.add(scheduleLane(canceled.get(i), next.get(i)));
        }

        List<Callable<String>> tasks = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            long lot = canceled.get(i);
            int delay = 60 + i * 15;
            tasks.add(() -> {
                Thread.sleep(delay);
                return String.valueOf(mockMvc.perform(as(seller, post("/api/seller/lots/{id}/cancel", lot)))
                    .andReturn().getResponse().getStatus());
            });
        }
        lanes.forEach(this::startNow);
        List<String> answers = together(tasks);

        for (int i = 0; i < 6; i++) {
            String expected = answers.get(i).equals("200") ? "CANCELED" : "NOT_SOLD";
            long lot = canceled.get(i);
            await().atMost(Duration.ofSeconds(15)).untilAsserted(() -> assertThat(lotStatus(lot)).isEqualTo(expected));
        }
        waitForLots("NOT_SOLD", next.stream().mapToLong(Long::longValue).toArray());
    }

    private String bid(long lane, long lot, long bidder, String amount) {
        try {
            laneGateway.placeBid(lane, lot, bidder, new BigDecimal(amount));
            return ACCEPTED;
        } catch (ApiException e) {
            return e.getCode().name();
        }
    }

    private String setMax(long lane, long lot, long bidder, BigDecimal amount) {
        try {
            laneGateway.setMaxBid(lane, lot, bidder, amount);
            return ACCEPTED;
        } catch (ApiException e) {
            return e.getCode().name();
        }
    }

    private static List<String> together(List<Callable<String>> tasks) throws Exception {
        CountDownLatch start = new CountDownLatch(1);
        List<Future<String>> futures = new ArrayList<>();
        try (ExecutorService pool = Executors.newVirtualThreadPerTaskExecutor()) {
            for (Callable<String> task : tasks) {
                futures.add(pool.submit(() -> {
                    start.await();
                    return task.call();
                }));
            }
            start.countDown();
        }

        List<String> answers = new ArrayList<>();
        for (Future<String> future : futures) {
            answers.add(future.get(10, TimeUnit.SECONDS));
        }
        return answers;
    }

    private long startLane(long lot) throws Exception {
        long lane = scheduleLane(lot);
        startNow(lane);
        return lane;
    }

    private void startNow(long lane) {
        jdbc.update("update lanes set starts_at = now() where id = ?", lane);
    }

    private void waitForLots(String status, long... lots) {
        for (long lot : lots) {
            await().atMost(Duration.ofSeconds(15)).pollInterval(Duration.ofMillis(20))
                .untilAsserted(() -> assertThat(lotStatus(lot)).isEqualTo(status));
        }
    }

    private String lotStatus(long lot) {
        return jdbc.queryForObject("select status from lots where id = ?", String.class, lot);
    }
}
