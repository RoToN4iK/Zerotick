package me.roton.zerotick.demo.start;

import com.jayway.jsonpath.JsonPath;
import me.roton.zerotick.ApiIT;
import me.roton.zerotick.lane.Lane;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

class DemoLanesIT extends ApiIT {
    @Autowired
    DemoLanes demoLanes;

    @Autowired
    DemoRepository demos;

    private String guest;
    private Long demo;

    @BeforeEach
    void sixCars() throws Exception {
        String seller = sellerToken(uniqueEmail());
        for (int i = 0; i < 6; i++) {
            addPhoto(listLot(seller, "2000", "null"), 0);
        }

        String email = uniqueEmail();
        guest = accessToken(register(email));
        demo = demos.save(new Demo(userId(email), Set.of())).getId();
    }

    @Test
    void everyLaneGetsItsCars() {
        List<Lane> opened = demoLanes.open(demo, 3, 2);

        assertThat(opened).hasSize(3).allSatisfy(lane -> {
            assertThat(sequences(lane.getId())).containsExactly(1, 2);
            assertThat(statuses(lane.getId())).containsOnly("PRE_BIDDING");
        });
    }

    @Test
    void noCarStandsOnTwoLanes() {
        demoLanes.open(demo, 3, 2);

        assertThat(jdbc.queryForList("""
            select p.object_key from vehicle_photos p join vehicles v on v.id = p.vehicle_id where v.demo_id = ? and p.position = 0
            """, String.class, demo)).hasSize(6).doesNotHaveDuplicates();
    }

    @Test
    void lanesAreNumberedAndStartSoon() {
        List<Lane> opened = demoLanes.open(demo, 2, 1);

        assertThat(opened).extracting(Lane::getName).containsExactly("Demo lane 1", "Demo lane 2");
        assertThat(opened).allSatisfy(lane -> {
            assertThat(lane.getDemoId()).isEqualTo(demo);
            assertThat(Duration.between(Instant.now(), lane.getStartsAt())).isBetween(Duration.ofSeconds(5), Duration.ofSeconds(10));
        });
    }

    @Test
    void carsAreSharedFairlyWhenThereAreTooFew() {
        int all = jdbc.queryForObject("""
            select count(distinct v.id) from vehicles v join lots l on l.vehicle_id = v.id
            join vehicle_photos p on p.vehicle_id = v.id where v.demo_id is null
            """, Integer.class);

        List<Lane> opened = demoLanes.open(demo, 3, all);

        List<Integer> sizes = opened.stream().map(lane -> sequences(lane.getId()).size()).toList();
        assertThat(sizes.stream().mapToInt(Integer::intValue).sum()).isEqualTo(all);
        assertThat(sizes).allSatisfy(size -> assertThat(size).isBetween(all / 3, all / 3 + 1));
        assertThat(opened).allSatisfy(lane -> {
            List<Integer> sequence = sequences(lane.getId());
            assertThat(sequence).isEqualTo(IntStream.rangeClosed(1, sequence.size()).boxed().toList());
        });
    }

    @Test
    void onlyItsGuestSeesDemoLane() throws Exception {
        long lane = demoLanes.open(demo, 1, 1).getFirst().getId();

        assertThat(lanes(as(guest, get("/api/lanes")))).contains(lane);
        assertThat(lanes(get("/api/lanes"))).doesNotContain(lane);
        assertThat(lanes(as(accessToken(register(uniqueEmail())), get("/api/lanes")))).doesNotContain(lane);
    }

    @Test
    void demoCarsAreNotInTheCatalog() throws Exception {
        demoLanes.open(demo, 1, 2);
        long before = total();

        demoLanes.open(demo, 1, 3);

        assertThat(total()).isEqualTo(before);
    }

    private long total() throws Exception {
        String body = mockMvc.perform(get("/api/lots")).andReturn().getResponse().getContentAsString();
        return JsonPath.<Number>read(body, "$.total").longValue();
    }

    private List<Long> lanes(MockHttpServletRequestBuilder request) throws Exception {
        List<Number> ids = JsonPath.read(mockMvc.perform(request).andReturn().getResponse().getContentAsString(), "$[*].id");
        return ids.stream().map(Number::longValue).toList();
    }

    private List<Integer> sequences(Long lane) {
        return jdbc.queryForList("select sequence from lots where lane_id = ? order by sequence", Integer.class, lane);
    }

    private List<String> statuses(Long lane) {
        return jdbc.queryForList("select status from lots where lane_id = ?", String.class, lane);
    }
}
