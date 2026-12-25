package me.roton.zerotick.lane;

import me.roton.zerotick.ApiIT;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.springframework.test.web.servlet.ResultActions;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Timeout(60)
class LiveMaxBidIT extends ApiIT {
    private String seller;
    private String annaEmail;
    private String borisEmail;
    private String anna;
    private String boris;

    @BeforeEach
    void newUsers() throws Exception {
        seller = sellerToken(uniqueEmail());
        annaEmail = uniqueEmail();
        borisEmail = uniqueEmail();
        anna = accessToken(register(annaEmail));
        boris = accessToken(register(borisEmail));
    }

    @AfterEach
    void walletsMatchLots() {
        assertWalletsConsistent();
    }

    @Test
    void earlyMaxDefendsLeaderInLiveAuction() throws Exception {
        long lot = listLot(seller, "500", "null");
        long lane = scheduleLane(lot);
        setMax(anna, lot, "1000").andExpect(status().isOk());
        start(lane, lot);
        lane(lane).andExpect(jsonPath("$.nextBid").value(525.0));

        bid(boris, lane, lot, "600")
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.amount").value(600.0))
            .andExpect(jsonPath("$.currentBid").value(625.0))
            .andExpect(jsonPath("$.leading").value(false));
        assertThat(reserved(annaEmail)).isEqualByComparingTo("625");
        assertThat(reserved(borisEmail)).isEqualByComparingTo("0");

        bid(boris, lane, lot, "1100")
            .andExpect(jsonPath("$.currentBid").value(1100.0))
            .andExpect(jsonPath("$.leading").value(true));
        mine(anna, lot).andExpect(jsonPath("$.status").value("OUTBID"));
        assertThat(reserved(annaEmail)).isEqualByComparingTo("0");
        assertThat(bids(lot)).containsExactly(
            "PROXY 500.00", "MANUAL 600.00", "PROXY 625.00", "MANUAL 1100.00");
    }

    @Test
    void maxCanBeSetDuringLiveAuction() throws Exception {
        long lot = listLot(seller, "500", "2500");
        long lane = scheduleLane(lot);
        start(lane, lot);
        bid(boris, lane, lot, "700").andExpect(status().isOk());

        setMax(anna, lot, "3000")
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("ACTIVE"))
            .andExpect(jsonPath("$.currentBid").value(2500.0))
            .andExpect(jsonPath("$.leading").value(true));
        assertError(setMax(boris, lot, "2549.99"), 409, "BID_TOO_LOW");
        assertError(setMax(boris, lot, "20000.01"), 409, "INSUFFICIENT_BUYING_POWER");

        waitForLot(lot, "SOLD");
        mine(anna, lot).andExpect(jsonPath("$.status").value("CANCELED")).andExpect(jsonPath("$.leading").value(true));
        assertThat(reserved(annaEmail)).isEqualByComparingTo("2500");
        assertError(setMax(anna, lot, "4000"), 409, "LOT_NOT_OPEN");
    }

    @Test
    void canceledMaxStopsDefending() throws Exception {
        long lot = listLot(seller, "500", "null");
        long lane = scheduleLane(lot);
        setMax(anna, lot, "3000").andExpect(status().isOk());
        start(lane, lot);

        cancelMax(anna, lot).andExpect(status().isNoContent());
        assertError(cancelMax(anna, lot), 404, "MAX_BID_NOT_FOUND");
        assertError(cancelMax(boris, lot), 404, "MAX_BID_NOT_FOUND");

        bid(boris, lane, lot, "525").andExpect(jsonPath("$.leading").value(true));
    }

    @Test
    void ownMaxHelpsManualBidder() throws Exception {
        long lot = listLot(seller, "500", "null");
        long lane = scheduleLane(lot);
        setMax(anna, lot, "3000").andExpect(status().isOk());
        start(lane, lot);

        setMax(boris, lot, "4000").andExpect(jsonPath("$.leading").value(true)).andExpect(jsonPath("$.currentBid").value(3050.0));

        bid(anna, lane, lot, "3500")
            .andExpect(jsonPath("$.leading").value(false))
            .andExpect(jsonPath("$.currentBid").value(3550.0));
        assertThat(reserved(borisEmail)).isEqualByComparingTo("3550");
    }

    @Test
    void maxSurvivesOpening() throws Exception {
        List<Long> lots = new ArrayList<>();
        List<Long> lanes = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            lots.add(listLot(seller, "500", "null"));
            lanes.add(scheduleLane(lots.get(i)));
        }
        List<Future<Integer>> answers = new ArrayList<>();

        try (ExecutorService pool = Executors.newFixedThreadPool(6)) {
            for (int i = 0; i < 6; i++) {
                long lane = lanes.get(i);
                long lot = lots.get(i);
                int delay = 40 + i * 20;
                answers.add(pool.submit(() -> {
                    startNow(lane);
                    Thread.sleep(delay);
                    return setMax(anna, lot, "2000").andReturn().getResponse().getStatus();
                }));
            }
        }

        for (int i = 0; i < 6; i++) {
            long lot = lots.get(i);
            if (answers.get(i).get(10, TimeUnit.SECONDS) == 200) {
                waitForLot(lot, "SOLD");
            } else {
                waitForLot(lot, "NOT_SOLD");
            }
        }
    }

    private void start(long lane, long lot) {
        startNow(lane);
        waitForLot(lot, "LIVE");
    }

    private void startNow(long lane) {
        jdbc.update("update lanes set starts_at = now() where id = ?", lane);
    }

    private ResultActions setMax(String token, long lot, String amount) throws Exception {
        return mockMvc.perform(as(token, json(post("/api/lots/{id}/max-bids", lot), """
            {"maxAmount": %s}
            """.formatted(amount))));
    }

    private ResultActions cancelMax(String token, long lot) throws Exception {
        return mockMvc.perform(as(token, delete("/api/lots/{id}/max-bids/me", lot)));
    }

    private ResultActions mine(String token, long lot) throws Exception {
        return mockMvc.perform(as(token, get("/api/lots/{id}/max-bids/me", lot)));
    }

    private ResultActions bid(String token, long lane, long lot, String amount) throws Exception {
        return mockMvc.perform(as(token, json(post("/api/lanes/{lane}/lots/{lot}/bids", lane, lot), """
            {"amount": %s}
            """.formatted(amount))));
    }

    private ResultActions lane(long id) throws Exception {
        return mockMvc.perform(get("/api/lanes/{id}", id));
    }

    private static void assertError(ResultActions result, int status, String code) throws Exception {
        result.andExpect(status().is(status)).andExpect(jsonPath("$.code").value(code));
    }

    private void waitForLot(long lot, String status) {
        await().atMost(Duration.ofSeconds(15)).pollInterval(Duration.ofMillis(50)).untilAsserted(() -> assertThat(
            jdbc.queryForObject("select status from lots where id = ?", String.class, lot)).isEqualTo(status));
    }

    private BigDecimal reserved(String email) {
        return jdbc.queryForObject("select reserved from wallets where user_id = ?", BigDecimal.class, userId(email));
    }

    private List<String> bids(long lot) {
        return jdbc.queryForList("select source || ' ' || amount from bids where lot_id = ? order by id", String.class, lot);
    }
}
