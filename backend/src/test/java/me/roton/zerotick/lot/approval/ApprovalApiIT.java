package me.roton.zerotick.lot.approval;

import me.roton.zerotick.ApiIT;
import me.roton.zerotick.lane.engine.store.LiveLot;
import me.roton.zerotick.lane.engine.store.LiveLotStore;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.ResultActions;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Timeout(60)
class ApprovalApiIT extends ApiIT {
    @Autowired
    private LiveLotStore store;
    @Autowired
    private ApprovalScheduler scheduler;

    private String seller;
    private long anna;

    @BeforeEach
    void newUsers() throws Exception {
        seller = sellerToken(uniqueEmail());
        anna = buyer();
    }

    @AfterEach
    void walletsMatchLots() {
        assertWalletsConsistent();
    }

    @Test
    void approvedLotIsSold() throws Exception {
        long lot = waitingLot("2000");
        mockMvc.perform(as(seller, get("/api/seller/lots")))
            .andExpect(jsonPath("$[0].status").value("ON_APPROVAL"))
            .andExpect(jsonPath("$[0].approvalDeadline").isNotEmpty());

        decide(seller, lot, "approve")
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.id").value(lot))
            .andExpect(jsonPath("$.status").value("SOLD"))
            .andExpect(jsonPath("$.currentBid").value(2000.0))
            .andExpect(jsonPath("$.approvalDeadline").isEmpty());

        assertThat(jdbc.queryForObject("select sold_at is not null from lots where id = ?", Boolean.class, lot)).isTrue();
        assertThat(reserved(anna)).isEqualByComparingTo("2000");
        assertError(decide(seller, lot, "approve"), 409, "INVALID_LOT_STATUS");
        assertError(decide(seller, lot, "reject"), 409, "INVALID_LOT_STATUS");
    }

    @Test
    void rejectedLotReturnsMoney() throws Exception {
        long lot = waitingLot("2000");

        decide(seller, lot, "reject")
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("NOT_SOLD"))
            .andExpect(jsonPath("$.approvalDeadline").isEmpty());

        assertThat(reserved(anna)).isEqualByComparingTo("0");
        assertError(decide(seller, lot, "approve"), 409, "INVALID_LOT_STATUS");
        assertError(decide(seller, lot, "reject"), 409, "INVALID_LOT_STATUS");

        decide(seller, lot, "publish")
            .andExpect(jsonPath("$.status").value("LISTED"))
            .andExpect(jsonPath("$.currentBid").isEmpty());
    }

    @Test
    void onlyOwnerDecides() throws Exception {
        long lot = waitingLot("2000");
        String otherSeller = sellerToken(uniqueEmail());
        String buyer = accessToken(register(uniqueEmail()));

        for (String action : List.of("approve", "reject")) {
            assertError(decide(otherSeller, lot, action), 404, "LOT_NOT_FOUND");
            assertError(decide(seller, 999_999, action), 404, "LOT_NOT_FOUND");
            assertError(decide(buyer, lot, action), 403, "FORBIDDEN");
            assertError(mockMvc.perform(post("/api/seller/lots/{id}/" + action, lot)), 401, "UNAUTHENTICATED");
        }
        assertThat(statusOf(lot)).isEqualTo("ON_APPROVAL");
    }

    @Test
    void liveLotCannotBeDecided() throws Exception {
        LiveLot live = bid("2000");

        assertError(decide(seller, live.id(), "approve"), 409, "INVALID_LOT_STATUS");
        assertError(decide(seller, live.id(), "reject"), 409, "INVALID_LOT_STATUS");

        assertThat(statusOf(live.id())).isEqualTo("LIVE");
        assertThat(reserved(anna)).isEqualByComparingTo("2000");
    }

    @Test
    void overdueLotIsRejected() throws Exception {
        long overdue = waitingLot("2000");
        long fresh = waitingLot("1500");
        makeOverdue(overdue);

        scheduler.rejectOverdue();

        assertThat(statusOf(overdue)).isEqualTo("NOT_SOLD");
        assertThat(statusOf(fresh)).isEqualTo("ON_APPROVAL");
        assertThat(reserved(anna)).isEqualByComparingTo("1500");
    }

    @Test
    void brokenLotDoesNotStopOthers() throws Exception {
        long first = waitingLot("600");
        long healthy = anna;
        anna = buyer();
        long broken = waitingLot("700");
        long unlucky = anna;
        anna = healthy;
        long last = waitingLot("800");
        jdbc.update("update wallets set reserved = 0 where user_id = ?", unlucky);
        makeOverdue(first);
        makeOverdue(broken);
        makeOverdue(last);

        try {
            scheduler.rejectOverdue();

            assertThat(statusOf(first)).isEqualTo("NOT_SOLD");
            assertThat(statusOf(broken)).isEqualTo("ON_APPROVAL");
            assertThat(statusOf(last)).isEqualTo("NOT_SOLD");
        } finally {
            jdbc.update("update wallets set reserved = 700 where user_id = ?", unlucky);
        }
    }

    @Test
    void approvalRacesWithDeadline() throws Exception {
        List<Long> lots = new ArrayList<>();
        for (int i = 0; i < 12; i++) {
            lots.add(waitingLot("600"));
        }
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Integer>> approvals = new ArrayList<>();
        Future<?> deadline;

        try (ExecutorService pool = Executors.newFixedThreadPool(13)) {
            for (long lot : lots) {
                approvals.add(pool.submit(() -> {
                    start.await();
                    return decide(seller, lot, "approve").andReturn().getResponse().getStatus();
                }));
            }
            lots.forEach(this::makeOverdue);
            deadline = pool.submit(() -> {
                start.await();
                scheduler.rejectOverdue();
                return null;
            });
            start.countDown();
        }
        deadline.get(10, TimeUnit.SECONDS);

        int sold = 0;
        for (int i = 0; i < lots.size(); i++) {
            int answer = approvals.get(i).get(10, TimeUnit.SECONDS);
            assertThat(answer).isIn(200, 409);
            assertThat(statusOf(lots.get(i))).isEqualTo(answer == 200 ? "SOLD" : "NOT_SOLD");
            sold += answer == 200 ? 1 : 0;
        }
        assertThat(reserved(anna)).isEqualByComparingTo(BigDecimal.valueOf(sold * 600L));
    }

    private long waitingLot(String amount) throws Exception {
        LiveLot led = bid(amount);
        store.close(led, Instant.now());
        return led.id();
    }

    private LiveLot bid(String amount) throws Exception {
        Instant closesAt = Instant.now().plusSeconds(20);
        LiveLot opened = store.openNext(scheduleLane(listLot(seller, "500", "2500")), closesAt).orElseThrow();
        return store.placeBid(opened, anna, new BigDecimal(amount), closesAt);
    }

    private long buyer() throws Exception {
        String email = uniqueEmail();
        register(email);
        return userId(email);
    }

    private ResultActions decide(String token, long lot, String action) throws Exception {
        return mockMvc.perform(as(token, post("/api/seller/lots/{id}/" + action, lot)));
    }

    private void makeOverdue(long lot) {
        jdbc.update("update lots set approval_deadline = now() - interval '1 second' where id = ?", lot);
    }

    private String statusOf(long lot) {
        return jdbc.queryForObject("select status from lots where id = ?", String.class, lot);
    }

    private BigDecimal reserved(long userId) {
        return jdbc.queryForObject("select reserved from wallets where user_id = ?", BigDecimal.class, userId);
    }

    private static void assertError(ResultActions result, int status, String code) throws Exception {
        result.andExpect(status().is(status)).andExpect(jsonPath("$.code").value(code));
    }
}
