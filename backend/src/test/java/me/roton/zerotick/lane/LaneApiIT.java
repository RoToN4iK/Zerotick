package me.roton.zerotick.lane;

import com.jayway.jsonpath.JsonPath;
import me.roton.zerotick.ApiIT;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class LaneApiIT extends ApiIT {
    private static final Instant TOMORROW = Instant.now().plus(1, ChronoUnit.DAYS).truncatedTo(ChronoUnit.SECONDS);

    private String admin;
    private String seller;

    @BeforeEach
    void newAdminAndSeller() throws Exception {
        admin = adminToken();
        seller = sellerToken(uniqueEmail());
    }

    @Test
    void adminCreatesLane() throws Exception {
        create(yardId("Brno South"), "Morning sale", TOMORROW)
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.id").isNumber())
            .andExpect(jsonPath("$.name").value("Morning sale"))
            .andExpect(jsonPath("$.status").value("SCHEDULED"))
            .andExpect(jsonPath("$.startsAt").value(TOMORROW.toString()))
            .andExpect(jsonPath("$.yard.name").value("Brno South"))
            .andExpect(jsonPath("$.currentLotId").value(nullValue()))
            .andExpect(jsonPath("$.lots.length()").value(0));
    }

    @Test
    void invalidLaneIsRejected() throws Exception {
        long yard = yardId("Brno South");

        assertError(create(yard, "", TOMORROW), 400, "VALIDATION_FAILED");
        assertError(create(yard, "x".repeat(81), TOMORROW), 400, "VALIDATION_FAILED");
        assertError(create(yard, "Past", Instant.now().minusSeconds(60)), 400, "VALIDATION_FAILED");
        assertError(create(999_999_999, "No yard", TOMORROW), 404, "YARD_NOT_FOUND");
    }

    @Test
    void adminUpdatesLane() throws Exception {
        long lane = createLane();
        Instant later = TOMORROW.plus(2, ChronoUnit.HOURS);

        update(lane, "Evening sale", later)
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.name").value("Evening sale"))
            .andExpect(jsonPath("$.startsAt").value(later.toString()));
        lane(lane).andExpect(jsonPath("$.name").value("Evening sale"));

        assertError(update(lane, "Past", Instant.now().minusSeconds(60)), 400, "VALIDATION_FAILED");
        assertError(update(999_999_999, "None", later), 404, "LANE_NOT_FOUND");
    }

    @Test
    void guestSeesLaneWithLotsInOrder() throws Exception {
        long lane = createLane();
        long first = listedLot();
        long second = listedLot();

        setLots(lane, second, first)
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.lots[0].id").value(second))
            .andExpect(jsonPath("$.lots[1].id").value(first));

        lane(lane)
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.lots.length()").value(2))
            .andExpect(jsonPath("$.lots[0].id").value(second))
            .andExpect(jsonPath("$.lots[0].status").value("PRE_BIDDING"))
            .andExpect(jsonPath("$.lots[0].make").value("VOLKSWAGEN"))
            .andExpect(jsonPath("$.lots[0].yard.name").value("Brno South"))
            .andExpect(jsonPath("$.lots[1].id").value(first))
            .andExpect(content().string(not(containsString("reservePrice"))));
    }

    @Test
    void lotsInLaneShowTheFirstPhoto() throws Exception {
        long lane = createLane();
        long withPhotos = listedLot();
        long withoutPhotos = listedLot();
        addPhoto(withPhotos, 1);
        String cover = addPhoto(withPhotos, 0);
        setLots(lane, withPhotos, withoutPhotos);

        lane(lane)
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.lots[0].cover").value("https://photos.zerotick.test/" + cover))
            .andExpect(jsonPath("$.lots[1].cover").value(nullValue()));
    }

    @Test
    void lotsInLaneShowTheSmallPhoto() throws Exception {
        long lane = createLane();
        long lot = listedLot();
        String small = addSmallPhoto(addPhoto(lot, 0));
        setLots(lane, lot);

        lane(lane)
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.lots[0].cover").value("https://photos.zerotick.test/" + small));
    }

    @Test
    void lotsInLaneShowWhoLeads() throws Exception {
        long lane = createLane();
        long led = listedLot();
        setLots(lane, led, listedLot());
        leadLot(led);
        String leader = JsonPath.read(
            mockMvc.perform(get("/api/lots/{id}", led)).andReturn().getResponse().getContentAsString(), "$.leader");

        lane(lane)
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.lots[0].leader").value(leader))
            .andExpect(jsonPath("$.lots[1].leader").value(nullValue()));
    }

    @Test
    void lotsCanBeReordered() throws Exception {
        long lane = createLane();
        long a = listedLot();
        long b = listedLot();
        long c = listedLot();
        setLots(lane, a, b, c);

        setLots(lane, c, b, a).andExpect(status().isOk());

        assertThat(queue(lane)).containsExactly(c, b, a);
        assertThat(sequences(lane)).containsExactly(1, 2, 3);
        assertThat(lotStatus(a)).isEqualTo("PRE_BIDDING");
    }

    @Test
    void removedLotIsListedAgain() throws Exception {
        long lane = createLane();
        long removed = listedLot();
        long kept = listedLot();
        long added = listedLot();
        setLots(lane, removed, kept);

        setLots(lane, kept, added).andExpect(status().isOk());

        assertThat(queue(lane)).containsExactly(kept, added);
        assertThat(sequences(lane)).containsExactly(1, 2);
        assertThat(lotStatus(removed)).isEqualTo("LISTED");

        long other = createLane();
        setLots(other, removed).andExpect(status().isOk());
        assertThat(queue(other)).containsExactly(removed);

        setLots(lane).andExpect(status().isOk());
        assertThat(queue(lane)).isEmpty();
        assertThat(lotStatus(kept)).isEqualTo("LISTED");
    }

    @Test
    void canceledLotLeavesLane() throws Exception {
        long lane = createLane();
        long canceled = listedLot();
        long kept = listedLot();
        setLots(lane, canceled, kept);

        mockMvc.perform(as(seller, post("/api/seller/lots/{id}/cancel", canceled)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("CANCELED"));

        assertThat(queue(lane)).containsExactly(kept);
    }

    @Test
    void failedRequestKeepsQueue() throws Exception {
        long lane = createLane();
        long a = listedLot();
        long b = listedLot();
        setLots(lane, a, b);
        long inOtherLane = listedLot();
        setLots(createLane(), inOtherLane);
        long fresh = listedLot();

        assertError(setLots(lane, fresh, 999_999_999), 404, "LOT_NOT_FOUND");
        assertError(setLots(lane, fresh, draftLot("Brno South")), 409, "INVALID_LOT_STATUS");
        assertError(setLots(lane, fresh, inOtherLane), 409, "INVALID_LOT_STATUS");
        assertError(setLots(lane, fresh, listedLot("Košice East")), 409, "LOT_IN_OTHER_YARD");
        assertError(setLots(lane, a, a), 400, "VALIDATION_FAILED");
        assertError(rawLots(lane, "null"), 400, "VALIDATION_FAILED");
        assertError(rawLots(lane, "[null]"), 400, "VALIDATION_FAILED");
        assertError(setLots(999_999_999, fresh), 404, "LANE_NOT_FOUND");

        assertThat(queue(lane)).containsExactly(a, b);
        assertThat(lotStatus(fresh)).isEqualTo("LISTED");
    }

    @Test
    void deletedLaneReleasesLots() throws Exception {
        long lane = createLane();
        long lot = listedLot();
        setLots(lane, lot);

        remove(lane).andExpect(status().isNoContent());

        assertError(lane(lane), 404, "LANE_NOT_FOUND");
        assertError(remove(lane), 404, "LANE_NOT_FOUND");
        assertThat(lotStatus(lot)).isEqualTo("LISTED");
    }

    @Test
    void startedLaneCannotBeChanged() throws Exception {
        long lane = createLane();
        long lot = listedLot();
        setLots(lane, lot);

        for (String status : List.of("RUNNING", "PAUSED", "FINISHED")) {
            setStatus(lane, status);

            assertError(update(lane, "Late", TOMORROW), 409, "INVALID_LANE_STATUS");
            assertError(setLots(lane), 409, "INVALID_LANE_STATUS");
            assertError(remove(lane), 409, "INVALID_LANE_STATUS");
        }
        assertThat(queue(lane)).containsExactly(lot);
        lane(lane).andExpect(status().isOk());
    }

    @Test
    void scheduleHidesFinishedLanes() throws Exception {
        long later = createLane(TOMORROW.plusSeconds(60));
        long sooner = createLane(TOMORROW);
        long running = createLane(TOMORROW.plusSeconds(120));
        long finished = createLane(TOMORROW);
        setStatus(running, "RUNNING");
        setStatus(finished, "FINISHED");

        String body = mockMvc.perform(get("/api/lanes"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[*].yard.name").value(hasItem("Brno South")))
            .andReturn().getResponse().getContentAsString();

        List<Number> ids = JsonPath.read(body, "$[*].id");
        assertThat(ids.stream().map(Number::longValue).filter(List.of(later, sooner, running, finished)::contains))
            .containsExactly(sooner, later, running);
    }

    @Test
    void yardWithLaneCannotBeDeleted() throws Exception {
        String body = mockMvc.perform(as(admin, json(post("/api/admin/yards"), """
            {"name": "Lane yard", "city": "Nitra", "country": "SK"}
            """))).andReturn().getResponse().getContentAsString();
        long yard = JsonPath.<Number>read(body, "$.id").longValue();
        create(yard, "Only lane", TOMORROW).andExpect(status().isCreated());

        assertError(mockMvc.perform(as(admin, delete("/api/admin/yards/{id}", yard))), 409, "YARD_IN_USE");
    }

    @Test
    void onlyAdminManagesLanes() throws Exception {
        long lane = createLane();
        admin = seller;

        create(yardId("Brno South"), "Mine", TOMORROW).andExpect(status().isForbidden());
        update(lane, "Mine", TOMORROW).andExpect(status().isForbidden());
        setLots(lane).andExpect(status().isForbidden());
        remove(lane).andExpect(status().isForbidden());
    }

    @Test
    void lotGoesToOneLaneOnly() throws Exception {
        long lot = listedLot();
        List<Long> lanes = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            lanes.add(createLane());
        }
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Integer>> futures = new ArrayList<>();

        try (ExecutorService pool = Executors.newFixedThreadPool(lanes.size())) {
            for (long lane : lanes) {
                futures.add(pool.submit(() -> {
                    start.await();
                    return setLots(lane, lot).andReturn().getResponse().getStatus();
                }));
            }
            start.countDown();
        }

        List<Integer> statuses = new ArrayList<>();
        for (Future<Integer> future : futures) {
            statuses.add(future.get(10, TimeUnit.SECONDS));
        }
        assertThat(statuses).containsOnly(200, 409).containsOnlyOnce(200);
        assertThat(queue(lanes.get(statuses.indexOf(200)))).containsExactly(lot);
    }

    private ResultActions create(long yardId, String name, Instant startsAt) throws Exception {
        return mockMvc.perform(as(admin, json(post("/api/admin/lanes"), """
            {"yardId": %d, "name": "%s", "startsAt": "%s"}
            """.formatted(yardId, name, startsAt))));
    }

    private long createLane() throws Exception {
        return createLane(TOMORROW);
    }

    private long createLane(Instant startsAt) throws Exception {
        String body = create(yardId("Brno South"), "Lane", startsAt).andReturn().getResponse().getContentAsString();
        return JsonPath.<Number>read(body, "$.id").longValue();
    }

    private ResultActions update(long lane, String name, Instant startsAt) throws Exception {
        return mockMvc.perform(as(admin, json(put("/api/admin/lanes/{id}", lane), """
            {"name": "%s", "startsAt": "%s"}
            """.formatted(name, startsAt))));
    }

    private ResultActions remove(long lane) throws Exception {
        return mockMvc.perform(as(admin, delete("/api/admin/lanes/{id}", lane)));
    }

    private ResultActions setLots(long lane, long... lotIds) throws Exception {
        return rawLots(lane, Arrays.toString(lotIds));
    }

    private ResultActions rawLots(long lane, String lotIds) throws Exception {
        return mockMvc.perform(as(admin, json(put("/api/admin/lanes/{id}/lots", lane), """
            {"lotIds": %s}
            """.formatted(lotIds))));
    }

    private ResultActions lane(long id) throws Exception {
        return mockMvc.perform(get("/api/lanes/{id}", id));
    }

    private long listedLot() throws Exception {
        return listedLot("Brno South");
    }

    private long listedLot(String yard) throws Exception {
        long id = draftLot(yard);
        mockMvc.perform(as(seller, post("/api/seller/lots/{id}/publish", id))).andExpect(status().isOk());
        return id;
    }

    private long draftLot(String yard) throws Exception {
        long vehicleId = createVehicle(seller);
        jdbc.update("update vehicles set yard_id = ? where id = ?", yardId(yard), vehicleId);
        String body = mockMvc.perform(as(seller, json(post("/api/seller/lots"), """
            {"vehicleId": %d, "startingBid": 500, "reservePrice": 2500}
            """.formatted(vehicleId)))).andReturn().getResponse().getContentAsString();
        return JsonPath.<Number>read(body, "$.id").longValue();
    }

    private static void assertError(ResultActions result, int status, String code) throws Exception {
        result.andExpect(status().is(status)).andExpect(jsonPath("$.code").value(code));
    }

    private long yardId(String name) {
        return jdbc.queryForObject("select id from yards where name = ?", Long.class, name);
    }

    private void setStatus(long lane, String status) {
        jdbc.update("update lanes set status = ? where id = ?", status, lane);
    }

    private List<Long> queue(long lane) {
        return jdbc.queryForList("select id from lots where lane_id = ? order by sequence", Long.class, lane);
    }

    private List<Integer> sequences(long lane) {
        return jdbc.queryForList("select sequence from lots where lane_id = ? order by sequence", Integer.class, lane);
    }

    private String lotStatus(long lot) {
        return jdbc.queryForObject("select status from lots where id = ?", String.class, lot);
    }
}
