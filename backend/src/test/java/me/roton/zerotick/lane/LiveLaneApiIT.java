package me.roton.zerotick.lane;

import com.jayway.jsonpath.JsonPath;
import me.roton.zerotick.ApiIT;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class LiveLaneApiIT extends ApiIT {
    private String seller;
    private String annaEmail;
    private String borisEmail;
    private String anna;
    private String boris;

    @AfterEach
    void walletsMatchLots() {
        assertWalletsConsistent();
    }

    @BeforeEach
    void newUsers() throws Exception {
        seller = sellerToken(uniqueEmail());
        annaEmail = uniqueEmail();
        borisEmail = uniqueEmail();
        anna = accessToken(register(annaEmail));
        boris = accessToken(register(borisEmail));
    }

    @Test
    void laneRunsByItself() throws Exception {
        long first = listLot(seller, "500", "null");
        long second = listLot(seller, "700", "null");
        long lane = scheduleLane(first, second);

        startNow(lane);
        waitForLot(first, "LIVE");
        lane(lane)
            .andExpect(jsonPath("$.status").value("RUNNING"))
            .andExpect(jsonPath("$.currentLotId").value(first));
        assertThat(lotStatus(second)).isEqualTo("PRE_BIDDING");

        waitForLot(second, "LIVE");
        assertThat(lotStatus(first)).isEqualTo("NOT_SOLD");

        waitForLane(lane, "FINISHED");
        assertThat(lotStatus(second)).isEqualTo("NOT_SOLD");
    }

    @Test
    void futureLaneWaits() throws Exception {
        long lot = listLot(seller, "500", "null");
        long lane = scheduleLane(lot);
        long other = scheduleLane(listLot(seller, "500", "null"));

        startNow(other);
        waitForLane(other, "RUNNING");

        lane(lane).andExpect(jsonPath("$.status").value("SCHEDULED"));
        assertThat(lotStatus(lot)).isEqualTo("PRE_BIDDING");
    }

    @Test
    void highestBidderWins() throws Exception {
        long lot = listLot(seller, "500", "520");
        long lane = scheduleLane(lot);
        startNow(lane);
        waitForLot(lot, "LIVE");

        bid(anna, lane, lot, "500")
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.lotId").value(lot))
            .andExpect(jsonPath("$.amount").value(500.0))
            .andExpect(jsonPath("$.closesAt").isString());
        assertError(bid(boris, lane, lot, "524.99"), 409, "BID_TOO_LOW");
        bid(boris, lane, lot, "525").andExpect(status().isOk());
        assertError(bid(boris, lane, lot, "600"), 409, "ALREADY_LEADING");

        waitForLot(lot, "SOLD");
        assertThat(reserved(annaEmail)).isEqualByComparingTo("0");
        assertThat(reserved(borisEmail)).isEqualByComparingTo("525");
        waitForLane(lane, "FINISHED");
        Thread.sleep(100);
        assertError(bid(anna, lane, lot, "550"), 409, "LOT_NOT_LIVE");
    }

    @Test
    void invalidBidsAreRejected() throws Exception {
        long lot = listLot(seller, "500", "null");
        long lane = scheduleLane(lot);

        assertError(bid(anna, lane, lot, "500"), 409, "LOT_NOT_LIVE");
        assertError(bid(anna, 999_999_999, lot, "500"), 409, "LOT_NOT_LIVE");
        for (String amount : new String[]{"null", "0", "-500", "500.001", "10000000"}) {
            assertError(bid(anna, lane, lot, amount), 400, "VALIDATION_FAILED");
        }
        assertError(bid(seller, lane, lot, "500"), 403, "FORBIDDEN");
        mockMvc.perform(json(post("/api/lanes/{lane}/lots/{lot}/bids", lane, lot), "{\"amount\": 500}"))
            .andExpect(status().isUnauthorized());

        startNow(lane);
        waitForLot(lot, "LIVE");
        assertError(bid(anna, lane, lot, "20000.01"), 409, "INSUFFICIENT_BUYING_POWER");
        bid(boris, lane, lot, "500").andExpect(status().isOk());
    }

    @Test
    void adminPausesAndResumesLane() throws Exception {
        String admin = adminToken();
        long lot = listLot(seller, "500", "null");
        long lane = scheduleLane(lot);

        assertError(control(admin, lane, "pause"), 409, "INVALID_LANE_STATUS");
        assertError(control(admin, 999_999_999, "pause"), 404, "LANE_NOT_FOUND");
        assertError(control(anna, lane, "pause"), 403, "FORBIDDEN");

        startNow(lane);
        waitForLot(lot, "LIVE");
        bid(anna, lane, lot, "500").andExpect(status().isOk());

        control(admin, lane, "pause").andExpect(status().isNoContent());
        lane(lane).andExpect(jsonPath("$.status").value("PAUSED"));
        assertError(bid(boris, lane, lot, "525"), 409, "LANE_PAUSED");
        assertError(control(admin, lane, "pause"), 409, "INVALID_LANE_STATUS");

        control(admin, lane, "resume").andExpect(status().isNoContent());
        lane(lane).andExpect(jsonPath("$.status").value("RUNNING"));
        assertError(control(admin, lane, "resume"), 409, "INVALID_LANE_STATUS");
        bid(boris, lane, lot, "525").andExpect(status().isOk());
    }

    @Test
    void laneShowsLiveState() throws Exception {
        long lot = listLot(seller, "500", "null");
        long lane = scheduleLane(lot);
        lane(lane)
            .andExpect(jsonPath("$.closesAt").value(nullValue()))
            .andExpect(jsonPath("$.roundSeconds").value(nullValue()))
            .andExpect(jsonPath("$.nextBid").value(nullValue()));
        startNow(lane);
        waitForLot(lot, "LIVE");

        String body = lane(lane)
            .andExpect(jsonPath("$.nextBid").value(500.0))
            .andExpect(jsonPath("$.roundSeconds").value(3))
            .andExpect(jsonPath("$.leader").value(nullValue()))
            .andExpect(jsonPath("$.leading").value(nullValue()))
            .andReturn().getResponse().getContentAsString();
        Instant serverTime = Instant.parse(JsonPath.read(body, "$.serverTime"));
        Instant closesAt = Instant.parse(JsonPath.read(body, "$.closesAt"));
        assertThat(Duration.between(serverTime, closesAt)).isBetween(Duration.ZERO, Duration.ofSeconds(3));

        bid(anna, lane, lot, "500").andExpect(status().isOk());

        lane(lane)
            .andExpect(jsonPath("$.nextBid").value(525.0))
            .andExpect(jsonPath("$.roundSeconds").value(1))
            .andExpect(jsonPath("$.leader").value(matchesPattern("Bidder #[0-9A-F]{6}")))
            .andExpect(jsonPath("$.leading").value(nullValue()));
        mockMvc.perform(as(anna, get("/api/lanes/{id}", lane))).andExpect(jsonPath("$.leading").value(true));
        mockMvc.perform(as(boris, get("/api/lanes/{id}", lane))).andExpect(jsonPath("$.leading").value(false));
    }

    @Test
    void laneShowsBidsOfTheLiveLot() throws Exception {
        long first = listLot(seller, "500", "null");
        long lane = scheduleLane(first, listLot(seller, "700", "null"));
        lane(lane).andExpect(jsonPath("$.bids.length()").value(0));
        startNow(lane);
        waitForLot(first, "LIVE");
        bid(anna, lane, first, "500").andExpect(status().isOk());
        bid(boris, lane, first, "525").andExpect(status().isOk());

        lane(lane)
            .andExpect(jsonPath("$.bids.length()").value(2))
            .andExpect(jsonPath("$.bids[0].amount").value(525.0))
            .andExpect(jsonPath("$.bids[0].bidder").value(matchesPattern("Bidder #[0-9A-F]{6}")))
            .andExpect(jsonPath("$.bids[1].amount").value(500.0))
            .andExpect(content().string(not(containsString("bidderId"))));

        waitForLot(first, "SOLD");
        lane(lane).andExpect(jsonPath("$.bids.length()").value(0));
    }

    @Test
    void buyerRecognisesTheirOwnAlias() throws Exception {
        long lot = listLot(seller, "500", "null");
        long lane = scheduleLane(lot);
        startNow(lane);
        waitForLot(lot, "LIVE");
        bid(anna, lane, lot, "500").andExpect(status().isOk());

        String leader = JsonPath.read(lane(lane).andReturn().getResponse().getContentAsString(), "$.leader");

        mockMvc.perform(as(anna, get("/api/me"))).andExpect(jsonPath("$.alias").value(leader));
        mockMvc.perform(as(boris, get("/api/me"))).andExpect(jsonPath("$.alias").value(not(leader)));
    }

    @Test
    void lotShowsLiveState() throws Exception {
        long lot = listLot(seller, "500", "null");
        lot(lot)
            .andExpect(jsonPath("$.laneId").value(nullValue()))
            .andExpect(jsonPath("$.nextBid").value(nullValue()));

        long lane = scheduleLane(lot);
        lot(lot)
            .andExpect(jsonPath("$.laneId").value(lane))
            .andExpect(jsonPath("$.nextBid").value(500.0))
            .andExpect(jsonPath("$.leader").value(nullValue()))
            .andExpect(jsonPath("$.closesAt").value(nullValue()))
            .andExpect(jsonPath("$.serverTime").isString());

        startNow(lane);
        waitForLot(lot, "LIVE");
        bid(anna, lane, lot, "500").andExpect(status().isOk());

        String leader = JsonPath.read(lane(lane).andReturn().getResponse().getContentAsString(), "$.leader");
        lot(lot)
            .andExpect(jsonPath("$.nextBid").value(525.0))
            .andExpect(jsonPath("$.leader").value(leader))
            .andExpect(jsonPath("$.roundSeconds").value(1))
            .andExpect(jsonPath("$.closesAt").isString());

        waitForLot(lot, "SOLD");
        lot(lot)
            .andExpect(jsonPath("$.nextBid").value(nullValue()))
            .andExpect(jsonPath("$.leader").value(leader))
            .andExpect(jsonPath("$.roundSeconds").value(nullValue()))
            .andExpect(jsonPath("$.closesAt").value(nullValue()));
    }

    @Test
    void lotShowsAnonymousBidHistory() throws Exception {
        long lot = listLot(seller, "500", "null");
        long lane = scheduleLane(lot);
        mockMvc.perform(get("/api/lots/{id}", lot)).andExpect(jsonPath("$.bids.length()").value(0));
        startNow(lane);
        waitForLot(lot, "LIVE");
        bid(anna, lane, lot, "500").andExpect(status().isOk());
        bid(boris, lane, lot, "525").andExpect(status().isOk());

        mockMvc.perform(get("/api/lots/{id}", lot))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.bids.length()").value(2))
            .andExpect(jsonPath("$.bids[0].amount").value(525.0))
            .andExpect(jsonPath("$.bids[1].amount").value(500.0))
            .andExpect(jsonPath("$.bids[0].bidder").value(matchesPattern("Bidder #[0-9A-F]{6}")))
            .andExpect(jsonPath("$.bids[0].createdAt").isString())
            .andExpect(content().string(not(containsString("bidderId"))))
            .andExpect(content().string(not(containsString("leaderId"))));
    }

    private ResultActions lot(long lot) throws Exception {
        return mockMvc.perform(get("/api/lots/{id}", lot)).andExpect(status().isOk());
    }

    private void startNow(long lane) {
        jdbc.update("update lanes set starts_at = now() where id = ?", lane);
    }

    private ResultActions bid(String token, long lane, long lot, String amount) throws Exception {
        return mockMvc.perform(as(token, json(post("/api/lanes/{lane}/lots/{lot}/bids", lane, lot), """
            {"amount": %s}
            """.formatted(amount))));
    }

    private ResultActions control(String token, long lane, String action) throws Exception {
        return mockMvc.perform(as(token, post("/api/admin/lanes/{id}/" + action, lane)));
    }

    private ResultActions lane(long id) throws Exception {
        return mockMvc.perform(get("/api/lanes/{id}", id)).andExpect(status().isOk());
    }

    private static void assertError(ResultActions result, int status, String code) throws Exception {
        result.andExpect(status().is(status)).andExpect(jsonPath("$.code").value(code));
    }

    private void waitForLot(long lot, String status) {
        await().atMost(Duration.ofSeconds(15)).pollInterval(Duration.ofMillis(50))
            .untilAsserted(() -> assertThat(lotStatus(lot)).isEqualTo(status));
    }

    private void waitForLane(long lane, String status) {
        await().atMost(Duration.ofSeconds(15)).pollInterval(Duration.ofMillis(50)).untilAsserted(() -> assertThat(
            jdbc.queryForObject("select status from lanes where id = ?", String.class, lane)).isEqualTo(status));
    }

    private String lotStatus(long lot) {
        return jdbc.queryForObject("select status from lots where id = ?", String.class, lot);
    }

    private BigDecimal reserved(String email) {
        return jdbc.queryForObject("select reserved from wallets where user_id = ?", BigDecimal.class, userId(email));
    }
}
