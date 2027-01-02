package me.roton.zerotick.demo.start;

import com.jayway.jsonpath.JsonPath;
import me.roton.zerotick.ApiIT;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.TestPropertySource;

import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@TestPropertySource(properties = "zerotick.demo.enabled=true")
class DemoApiIT extends ApiIT {
    @Autowired
    DemoRepository demos;

    @BeforeEach
    void fourCars() throws Exception {
        String seller = sellerToken(uniqueEmail());
        for (int i = 0; i < 4; i++) {
            addPhoto(listLot(seller, "2000", "null"), 0);
        }
    }

    @Test
    void oneClickOpensLanes() throws Exception {
        MockHttpServletResponse response = start(2, 2, "\"Max\", \"Nina\"");

        assertThat(response.getStatus()).as(response.getContentAsString()).isEqualTo(201);
        List<Long> lanes = laneIds(response);
        assertThat(lanes).hasSize(2);
        for (long lane : lanes) {
            mockMvc.perform(as(accessToken(response), get("/api/lanes/{id}", lane)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lots", hasSize(2)));
        }
    }

    @Test
    void guestIsLoggedInAndRich() throws Exception {
        MockHttpServletResponse response = start(1, 1, "\"Max\"");

        assertThat(response.getHeader("Set-Cookie")).startsWith("refresh_token=").contains("HttpOnly");
        mockMvc.perform(as(accessToken(response), get("/api/me/wallet")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.buyingPower").value(100000.0));
        mockMvc.perform(as(accessToken(response), get("/api/lanes")))
            .andExpect(jsonPath("$[*].id", hasItem(laneIds(response).getFirst().intValue())));
    }

    @Test
    void onlyChosenBotsAreInvited() throws Exception {
        long lane = laneIds(start(1, 1, "\"Max\", \"Olha\"")).getFirst();

        assertThat(jdbc.queryForList("""
            select u.display_name from demo_bots b join users u on u.id = b.user_id
            join lanes l on l.demo_id = b.demo_id where l.id = ?
            """, String.class, lane)).containsExactlyInAnyOrder("Max", "Olha");
    }

    @Test
    void everyClickIsItsOwnDemo() throws Exception {
        long first = laneIds(start(1, 1, "\"Max\"")).getFirst();
        long second = laneIds(start(1, 1, "\"Max\"")).getFirst();

        assertThat(jdbc.queryForObject("""
            select count(distinct d.guest_id) from demos d join lanes l on l.demo_id = d.id where l.id in (?, ?)
            """, Integer.class, first, second)).isEqualTo(2);
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "{\"lanes\": 0, \"cars\": 1, \"bots\": [\"Max\"]}",
        "{\"lanes\": 4, \"cars\": 1, \"bots\": [\"Max\"]}",
        "{\"lanes\": 1, \"cars\": 0, \"bots\": [\"Max\"]}",
        "{\"lanes\": 1, \"cars\": 6, \"bots\": [\"Max\"]}",
        "{\"lanes\": 1, \"cars\": 1, \"bots\": []}",
        "{\"lanes\": 1, \"cars\": 1, \"bots\": [\"Max\", \"Nobody\"]}"
    })
    void wrongSettingsLeaveNothingBehind(String body) throws Exception {
        int before = guests();

        mockMvc.perform(json(post("/api/demo"), body))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));

        assertThat(guests()).isEqualTo(before);
    }

    @Test
    void serverHasACeiling() throws Exception {
        start(1, 1, "\"Max\"");
        for (int running = demos.countRunning(); running < 20; running++) {
            long demo = demos.save(new Demo(quickBuyer(1000), Set.of())).getId();
            jdbc.update("update lanes set demo_id = ? where id = ?", demo, scheduleLane());
        }

        MockHttpServletResponse response = start(1, 1, "\"Max\"");
        jdbc.update("update lanes set status = 'FINISHED' where demo_id is not null and status = 'SCHEDULED'");

        assertThat(response.getStatus()).isEqualTo(503);
        assertThat(JsonPath.<String>read(response.getContentAsString(), "$.code")).isEqualTo("TOO_MANY_DEMOS");
        assertThat(start(1, 1, "\"Max\"").getStatus()).isEqualTo(201);
    }

    @Test
    void pageKnowsPresetsAndBots() throws Exception {
        mockMvc.perform(get("/api/demo"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.presets", hasSize(3)))
            .andExpect(jsonPath("$.presets[0].name").value("Quick sale"))
            .andExpect(jsonPath("$.bots", hasSize(6)))
            .andExpect(jsonPath("$.bots[?(@.name == 'Nina')].loves[*]", hasItem("PORSCHE")));
    }

    private MockHttpServletResponse start(int lanes, int cars, String bots) throws Exception {
        return mockMvc.perform(json(post("/api/demo"), """
            {"lanes": %d, "cars": %d, "bots": [%s]}
            """.formatted(lanes, cars, bots))).andReturn().getResponse();
    }

    private static List<Long> laneIds(MockHttpServletResponse response) throws Exception {
        List<Number> ids = JsonPath.read(response.getContentAsString(), "$.laneIds");
        return ids.stream().map(Number::longValue).toList();
    }

    private int guests() {
        return jdbc.queryForObject("select count(*) from users where email like 'guest-%'", Integer.class);
    }
}
