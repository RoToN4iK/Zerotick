package me.roton.zerotick.bidding;

import me.roton.zerotick.ApiIT;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.springframework.test.web.servlet.ResultActions;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@Timeout(60)
class MaxBidApiIT extends ApiIT {
    private String sellerEmail;
    private String seller;
    private String annaEmail;
    private String borisEmail;
    private String anna;
    private String boris;

    @BeforeEach
    void newUsers() throws Exception {
        sellerEmail = uniqueEmail();
        seller = sellerToken(sellerEmail);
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
    void firstMaxLeadsAtStartingBid() throws Exception {
        long lot = openLot("500", "null");

        set(anna, lot, "3000")
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.lotId").value(lot))
            .andExpect(jsonPath("$.maxAmount").value(3000.0))
            .andExpect(jsonPath("$.status").value("ACTIVE"))
            .andExpect(jsonPath("$.currentBid").value(500.0))
            .andExpect(jsonPath("$.leading").value(true));

        assertThat(reserved(annaEmail)).isEqualByComparingTo("500");
        assertThat(bids(lot)).containsExactly(userId(annaEmail) + " PROXY 500.00");
    }

    @Test
    void lowerMaxLosesAndRaisesPrice() throws Exception {
        long lot = openLot("500", "null");
        set(anna, lot, "3000");

        set(boris, lot, "1000")
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("OUTBID"))
            .andExpect(jsonPath("$.currentBid").value(1050.0))
            .andExpect(jsonPath("$.leading").value(false));

        mine(anna, lot)
            .andExpect(jsonPath("$.status").value("ACTIVE"))
            .andExpect(jsonPath("$.currentBid").value(1050.0))
            .andExpect(jsonPath("$.leading").value(true));
        assertThat(reserved(annaEmail)).isEqualByComparingTo("1050");
        assertThat(reserved(borisEmail)).isEqualByComparingTo("0");
        assertThat(bids(lot)).containsExactly(
            userId(annaEmail) + " PROXY 500.00", userId(borisEmail) + " PROXY 1000.00", userId(annaEmail) + " PROXY 1050.00");
    }

    @Test
    void higherMaxTakesLead() throws Exception {
        long lot = openLot("500", "null");
        set(anna, lot, "1000");

        set(boris, lot, "3000")
            .andExpect(jsonPath("$.status").value("ACTIVE"))
            .andExpect(jsonPath("$.currentBid").value(1050.0))
            .andExpect(jsonPath("$.leading").value(true));

        mine(anna, lot).andExpect(jsonPath("$.status").value("OUTBID")).andExpect(jsonPath("$.leading").value(false));
        assertThat(reserved(annaEmail)).isEqualByComparingTo("0");
        assertThat(reserved(borisEmail)).isEqualByComparingTo("1050");
    }

    @Test
    void maxOverReserveRaisesPriceSilently() throws Exception {
        long lot = openLot("500", "2500");
        mockMvc.perform(get("/api/lots/{id}", lot)).andExpect(jsonPath("$.reserveMet").value(false));

        set(anna, lot, "3000")
            .andExpect(jsonPath("$.currentBid").value(2500.0))
            .andExpect(content().string(not(containsString("reserve"))));

        mockMvc.perform(get("/api/lots/{id}", lot))
            .andExpect(jsonPath("$.reserveMet").value(true))
            .andExpect(jsonPath("$.price").value(2500.0));
    }

    @Test
    void leaderChangesOwnMax() throws Exception {
        long lot = openLot("500", "null");
        set(anna, lot, "3000");

        set(anna, lot, "5000").andExpect(status().isOk()).andExpect(jsonPath("$.currentBid").value(500.0));
        set(anna, lot, "600").andExpect(status().isOk()).andExpect(jsonPath("$.maxAmount").value(600.0));
        assertError(set(anna, lot, "499.99"), 409, "BID_TOO_LOW");

        assertThat(bids(lot)).hasSize(1);
        assertThat(statuses(lot)).containsExactly("CANCELED", "CANCELED", "ACTIVE");
        set(boris, lot, "700").andExpect(jsonPath("$.leading").value(true)).andExpect(jsonPath("$.currentBid").value(625.0));
    }

    @Test
    void maxMustBeHighEnoughAndAffordable() throws Exception {
        long lot = openLot("500", "null");

        assertError(set(anna, lot, "499.99"), 409, "BID_TOO_LOW");
        assertError(set(anna, lot, "20000.01"), 409, "INSUFFICIENT_BUYING_POWER");
        set(anna, lot, "3000").andExpect(status().isOk());
        assertError(set(boris, lot, "524.99"), 409, "BID_TOO_LOW");
        assertError(set(anna, lot, "20000.01"), 409, "INSUFFICIENT_BUYING_POWER");
        set(anna, lot, "20000").andExpect(status().isOk());
        for (String amount : new String[]{"null", "0", "500.001", "10000000"}) {
            assertError(set(anna, lot, amount), 400, "VALIDATION_FAILED");
        }

        assertThat(statuses(lot)).containsExactly("CANCELED", "ACTIVE");
    }

    @Test
    void busyBuyingPowerExhaustsMax() throws Exception {
        long first = openLot("500", "null");
        long second = openLot("500", "null");
        set(anna, first, "19000");
        set(boris, second, "12000");
        set(anna, second, "15000").andExpect(jsonPath("$.currentBid").value(12100.0));

        set(boris, first, "10000")
            .andExpect(jsonPath("$.leading").value(true))
            .andExpect(jsonPath("$.currentBid").value(8000.0));

        mine(anna, first).andExpect(jsonPath("$.status").value("EXHAUSTED"));
        assertThat(reserved(annaEmail)).isEqualByComparingTo("12100");
        assertThat(reserved(borisEmail)).isEqualByComparingTo("8000");
    }

    @Test
    void canceledMaxKeepsCurrentBid() throws Exception {
        long lot = openLot("500", "null");
        set(anna, lot, "3000");

        cancel(anna, lot).andExpect(status().isNoContent());

        mine(anna, lot)
            .andExpect(jsonPath("$.status").value("CANCELED"))
            .andExpect(jsonPath("$.currentBid").value(500.0))
            .andExpect(jsonPath("$.leading").value(true));
        assertError(cancel(anna, lot), 404, "MAX_BID_NOT_FOUND");
        set(boris, lot, "600").andExpect(jsonPath("$.leading").value(true)).andExpect(jsonPath("$.currentBid").value(525.0));
    }

    @Test
    void lotMustBeOpenForBids() throws Exception {
        long listed = listLot(seller, "500", "null");
        long draft = listLot(seller, "500", "null");
        jdbc.update("update lots set status = 'DRAFT' where id = ?", draft);
        long finished = listLot(seller, "500", "null");
        jdbc.update("update lots set status = 'NOT_SOLD' where id = ?", finished);

        assertError(set(anna, listed, "3000"), 409, "LOT_NOT_OPEN");
        assertError(set(anna, finished, "3000"), 409, "LOT_NOT_OPEN");
        assertError(set(anna, draft, "3000"), 404, "LOT_NOT_FOUND");
        assertError(set(anna, 999_999_999, "3000"), 404, "LOT_NOT_FOUND");
        assertError(mine(anna, listed), 404, "MAX_BID_NOT_FOUND");
        assertError(cancel(anna, listed), 404, "MAX_BID_NOT_FOUND");
    }

    @Test
    void onlyBuyersSetMax() throws Exception {
        long lot = openLot("500", "null");

        assertError(set(seller, lot, "3000"), 403, "FORBIDDEN");
        assertError(mine(seller, lot), 403, "FORBIDDEN");
        mockMvc.perform(get("/api/lots/{id}/max-bids/me", lot)).andExpect(status().isUnauthorized());
        mockMvc.perform(json(post("/api/lots/{id}/max-bids", lot), "{\"maxAmount\": 3000}")).andExpect(status().isUnauthorized());

        mockMvc.perform(as(adminToken(), json(patch("/api/admin/users/{id}/role", userId(sellerEmail)), "{\"role\": \"BUYER\"}")));
        String formerSeller = accessToken(login(sellerEmail, PASSWORD).andReturn().getResponse());
        assertError(set(formerSeller, lot, "3000"), 409, "OWN_LOT");
    }

    @Test
    void foreignMaxStaysSecret() throws Exception {
        long lot = openLot("500", "null");
        set(anna, lot, "3333");

        set(boris, lot, "1000").andExpect(content().string(not(containsString("3333"))));
        assertThat(assertError(set(boris, lot, "1000"), 409, "BID_TOO_LOW")).doesNotContain("3333");
        mockMvc.perform(get("/api/lots/{id}", lot)).andExpect(content().string(not(containsString("3333"))));
    }

    @Test
    void closedLotReturnsMoney() throws Exception {
        long canceled = listLot(seller, "500", "null");
        long removed = listLot(seller, "500", "null");
        long lane = scheduleLane(canceled, removed);
        long deleted = listLot(seller, "500", "null");
        long deletedLane = scheduleLane(deleted);
        for (long lot : new long[]{canceled, removed, deleted}) {
            set(anna, lot, "3000").andExpect(status().isOk());
        }
        assertThat(reserved(annaEmail)).isEqualByComparingTo("1500");

        mockMvc.perform(as(seller, post("/api/seller/lots/{id}/cancel", canceled))).andExpect(status().isOk());
        assertThat(reserved(annaEmail)).isEqualByComparingTo("1000");
        mockMvc.perform(as(adminToken(), json(put("/api/admin/lanes/{id}/lots", lane), "{\"lotIds\": []}"))).andExpect(status().isOk());
        assertThat(reserved(annaEmail)).isEqualByComparingTo("500");
        mockMvc.perform(as(adminToken(), delete("/api/admin/lanes/{id}", deletedLane))).andExpect(status().isNoContent());
        assertThat(reserved(annaEmail)).isEqualByComparingTo("0");

        for (long lot : new long[]{canceled, removed, deleted}) {
            assertThat(statuses(lot)).containsExactly("CANCELED");
        }
    }

    @Test
    void parallelMaxBidsOnTwoLots() throws Exception {
        long first = openLot("500", "null");
        long second = openLot("500", "null");
        List<String> tokens = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            tokens.add(accessToken(register(uniqueEmail())));
        }
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Integer>> futures = new ArrayList<>();

        try (ExecutorService pool = Executors.newFixedThreadPool(16)) {
            for (int i = 0; i < 48; i++) {
                String token = tokens.get(i % 8);
                long lot = i % 2 == i / 8 % 2 ? first : second;
                String amount = String.valueOf(1000 + i * 37 % 48 * 100);
                futures.add(pool.submit(() -> {
                    start.await();
                    return set(token, lot, amount).andReturn().getResponse().getStatus();
                }));
            }
            start.countDown();
        }

        List<Integer> answers = new ArrayList<>();
        for (Future<Integer> future : futures) {
            answers.add(future.get(20, TimeUnit.SECONDS));
        }
        assertThat(answers).containsOnly(200, 409);
        for (long lot : new long[]{first, second}) {
            Long leader = jdbc.queryForObject("select leader_id from lots where id = ?", Long.class, lot);
            assertThat(jdbc.queryForList("select bidder_id from max_bids where lot_id = ? and status = 'ACTIVE'", Long.class, lot))
                .containsExactly(leader);
        }
    }

    private long openLot(String startingBid, String reservePrice) throws Exception {
        long lot = listLot(seller, startingBid, reservePrice);
        scheduleLane(lot);
        return lot;
    }

    private ResultActions set(String token, long lot, String amount) throws Exception {
        return mockMvc.perform(as(token, json(post("/api/lots/{id}/max-bids", lot), """
            {"maxAmount": %s}
            """.formatted(amount))));
    }

    private ResultActions mine(String token, long lot) throws Exception {
        return mockMvc.perform(as(token, get("/api/lots/{id}/max-bids/me", lot)));
    }

    private ResultActions cancel(String token, long lot) throws Exception {
        return mockMvc.perform(as(token, delete("/api/lots/{id}/max-bids/me", lot)));
    }

    private static String assertError(ResultActions result, int status, String code) throws Exception {
        return result.andExpect(status().is(status)).andExpect(jsonPath("$.code").value(code))
            .andReturn().getResponse().getContentAsString();
    }

    private BigDecimal reserved(String email) {
        return jdbc.queryForObject("select reserved from wallets where user_id = ?", BigDecimal.class, userId(email));
    }

    private List<String> bids(long lot) {
        return jdbc.queryForList(
            "select bidder_id || ' ' || source || ' ' || amount from bids where lot_id = ? order by id", String.class, lot);
    }

    private List<String> statuses(long lot) {
        return jdbc.queryForList("select status from max_bids where lot_id = ? order by id", String.class, lot);
    }
}
