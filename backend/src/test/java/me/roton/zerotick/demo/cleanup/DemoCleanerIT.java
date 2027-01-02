package me.roton.zerotick.demo.cleanup;

import com.jayway.jsonpath.JsonPath;
import me.roton.zerotick.ApiIT;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.TestPropertySource;

import java.time.Duration;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@TestPropertySource(properties = "zerotick.demo.enabled=true")
class DemoCleanerIT extends ApiIT {
    @Autowired
    DemoCleaner cleaner;

    private long ordinaryLot;
    private String guest;
    private long demo;
    private long guestId;

    @BeforeEach
    void startDemo() throws Exception {
        ordinaryLot = listLot(sellerToken(uniqueEmail()), "500", "null");
        addPhoto(ordinaryLot, 0);

        MockHttpServletResponse response = mockMvc.perform(json(post("/api/demo"), """
            {"lanes": 1, "cars": 1, "bots": ["Max"]}
            """)).andReturn().getResponse();
        guest = accessToken(response);
        long lane = JsonPath.<Number>read(response.getContentAsString(), "$.laneIds[0]").longValue();
        demo = jdbc.queryForObject("select demo_id from lanes where id = ?", Long.class, lane);
        guestId = jdbc.queryForObject("select guest_id from demos where id = ?", Long.class, demo);
    }

    @AfterEach
    void walletsMatchLots() {
        assertWalletsConsistent();
    }

    @Test
    void playedDemoDisappearsAfterOneDay() {
        List<Map<String, Object>> ordinary = ordinaryCars();
        jdbc.update("update lanes set starts_at = now() where demo_id = ?", demo);
        await().atMost(Duration.ofSeconds(20)).until(() -> count("lanes where status = 'FINISHED' and demo_id = ?", demo) == 1);

        cleaner.cleanUp();
        assertThat(count("demos where id = ?", demo)).isEqualTo(1);

        makeOld();
        cleaner.cleanUp();

        assertThat(count("demos where id = ?", demo)).isZero();
        assertThat(count("lanes where demo_id = ?", demo)).isZero();
        assertThat(count("vehicles where demo_id = ?", demo)).isZero();
        assertThat(count("users where id = ?", guestId)).isZero();
        assertThat(ordinaryCars()).isEqualTo(ordinary);
    }

    @Test
    void unfinishedDemoStays() {
        makeOld();

        cleaner.cleanUp();

        assertThat(count("demos where id = ?", demo)).isEqualTo(1);
    }

    @Test
    void guestWhoBidElsewhereStays() throws Exception {
        scheduleLane(ordinaryLot);
        mockMvc.perform(as(guest, json(post("/api/lots/{id}/max-bids", ordinaryLot), """
            {"maxAmount": 1000}
            """))).andExpect(status().isOk());
        jdbc.update("update lanes set status = 'FINISHED' where demo_id = ?", demo);
        makeOld();

        cleaner.cleanUp();

        assertThat(count("demos where id = ?", demo)).isZero();
        assertThat(count("users where id = ?", guestId)).isEqualTo(1);
    }

    private void makeOld() {
        jdbc.update("update demos set created_at = now() - interval '25 hours' where id = ?", demo);
    }

    private List<Map<String, Object>> ordinaryCars() {
        return jdbc.queryForList("""
            select v.id, v.vin, p.object_key from vehicles v join vehicle_photos p on p.vehicle_id = v.id
            where v.demo_id is null order by p.id
            """);
    }

    private int count(String where, long id) {
        return jdbc.queryForObject("select count(*) from " + where, Integer.class, id);
    }
}
