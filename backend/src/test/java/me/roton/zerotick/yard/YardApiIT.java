package me.roton.zerotick.yard;

import com.jayway.jsonpath.JsonPath;
import me.roton.zerotick.ApiIT;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;

import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class YardApiIT extends ApiIT {
    private static final String VALID = yard("Žilina North", "Žilina", "SK");

    @Test
    void anyoneSeesYardsSortedByName() throws Exception {
        mockMvc.perform(get("/api/yards"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[?(@.name == 'Brno South')].city").value("Brno"))
            .andExpect(jsonPath("$[?(@.name == 'Brno South')].country").value("CZ"));

        assertThat(names()).containsSubsequence("Bratislava Port", "Brno South", "Košice East");
    }

    @Test
    void adminCreatesUpdatesAndDeletesYard() throws Exception {
        String admin = adminToken();

        String body = create(admin, VALID)
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.name").value("Žilina North"))
            .andExpect(jsonPath("$.city").value("Žilina"))
            .andExpect(jsonPath("$.country").value("SK"))
            .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        int id = JsonPath.read(body, "$.id");
        assertThat(names()).contains("Žilina North");

        update(admin, id, yard("Ostrava West", "Ostrava", "CZ"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.id").value(id))
            .andExpect(jsonPath("$.name").value("Ostrava West"))
            .andExpect(jsonPath("$.city").value("Ostrava"))
            .andExpect(jsonPath("$.country").value("CZ"));
        assertThat(names()).contains("Ostrava West").doesNotContain("Žilina North");

        remove(admin, id).andExpect(status().isNoContent());
        assertThat(names()).doesNotContain("Ostrava West");
    }

    @Test
    void onlyAdminManagesYards() throws Exception {
        String buyer = accessToken(register(uniqueEmail()));

        create(buyer, VALID).andExpect(status().isForbidden());
        update(buyer, 1, VALID).andExpect(status().isForbidden());
        remove(buyer, 1).andExpect(status().isForbidden());
        mockMvc.perform(json(post("/api/admin/yards"), VALID)).andExpect(status().isUnauthorized());
    }

    @Test
    void invalidYardIsRejected() throws Exception {
        String admin = adminToken();

        assertInvalid(create(admin, yard("  ", "Žilina", "SK")), "name");
        assertInvalid(create(admin, yard("a".repeat(81), "Žilina", "SK")), "name");
        assertInvalid(create(admin, yard("Žilina North", "", "SK")), "city");
        assertInvalid(create(admin, yard("Žilina North", "Žilina", "Slovakia")), "country");
        assertInvalid(create(admin, yard("Žilina North", "Žilina", "sk")), "country");
        assertInvalid(create(admin, "{\"name\": \"Žilina North\", \"city\": \"Žilina\"}"), "country");
        assertInvalid(update(admin, 1, yard("", "Žilina", "SK")), "name");
    }

    @Test
    void unknownYardIsNotFound() throws Exception {
        String admin = adminToken();

        update(admin, 999_999_999, VALID)
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.code").value("YARD_NOT_FOUND"));
        remove(admin, 999_999_999)
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.code").value("YARD_NOT_FOUND"));
    }

    private ResultActions create(String token, String body) throws Exception {
        return mockMvc.perform(as(token, json(post("/api/admin/yards"), body)));
    }

    private ResultActions update(String token, long id, String body) throws Exception {
        return mockMvc.perform(as(token, json(put("/api/admin/yards/{id}", id), body)));
    }

    private ResultActions remove(String token, long id) throws Exception {
        return mockMvc.perform(as(token, delete("/api/admin/yards/{id}", id)));
    }

    private List<String> names() throws Exception {
        String body = mockMvc.perform(get("/api/yards")).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        return JsonPath.read(body, "$[*].name");
    }

    private static void assertInvalid(ResultActions result, String field) throws Exception {
        result.andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
            .andExpect(jsonPath("$.errors." + field).exists());
    }

    private static String yard(String name, String city, String country) {
        return """
            {"name": "%s", "city": "%s", "country": "%s"}
            """.formatted(name, city, country);
    }
}
