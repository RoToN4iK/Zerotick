package me.roton.zerotick;

import com.jayway.jsonpath.JsonPath;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
@AutoConfigureMockMvc
public abstract class ApiIT {

    protected static final String PASSWORD = "correct-horse-1";
    protected static final String ADMIN_EMAIL = "admin@zerotick.test";
    protected static final String ADMIN_PASSWORD = "test-only-admin-password";
    private static final AtomicInteger VIN_SEQUENCE = new AtomicInteger();

    @Autowired
    protected MockMvc mockMvc;
    @Autowired
    protected JdbcTemplate jdbc;

    protected static String uniqueEmail() {
        return "user-" + UUID.randomUUID() + "@zerotick.test";
    }

    protected static String uniqueVin() {
        return "WVWZZZ1JZXW%06d".formatted(VIN_SEQUENCE.incrementAndGet());
    }

    protected MockHttpServletResponse register(String email) throws Exception {
        return mockMvc.perform(json(post("/api/auth/register"), """
            {"email": "%s", "password": "%s", "displayName": "Ivan"}
            """.formatted(email, PASSWORD))).andReturn().getResponse();
    }

    protected ResultActions login(String email, String password) throws Exception {
        return mockMvc.perform(json(post("/api/auth/login"), """
            {"email": "%s", "password": "%s"}
            """.formatted(email, password)));
    }

    protected String adminToken() throws Exception {
        return accessToken(login(ADMIN_EMAIL, ADMIN_PASSWORD).andReturn().getResponse());
    }

    protected String sellerToken(String email) throws Exception {
        register(email);
        mockMvc.perform(as(adminToken(), json(patch("/api/admin/users/{id}/role", userId(email)), """
            {"role": "SELLER"}
            """)));
        return accessToken(login(email, PASSWORD).andReturn().getResponse());
    }

    protected long createVehicle(String sellerToken) throws Exception {
        Long yardId = jdbc.queryForObject("select id from yards where name = 'Brno South'", Long.class);
        String body = mockMvc.perform(as(sellerToken, json(post("/api/seller/vehicles"), """
            {"vin": "%s", "make": "Volkswagen", "model": "Golf", "year": 2019, "odometerKm": 84000,
             "primaryDamage": "FRONT_END", "titleType": "SALVAGE", "hasKeys": true, "runAndDrive": false, "yardId": %d}
            """.formatted(uniqueVin(), yardId)))).andReturn().getResponse().getContentAsString();
        return JsonPath.<Number>read(body, "$.id").longValue();
    }

    protected long userId(String email) {
        return jdbc.queryForObject("select id from users where email = ?", Long.class, email);
    }

    protected static String accessToken(MockHttpServletResponse response) throws Exception {
        return JsonPath.read(response.getContentAsString(), "$.accessToken");
    }

    protected static MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder request, String body) {
        return request.contentType(MediaType.APPLICATION_JSON).content(body);
    }

    protected static MockHttpServletRequestBuilder as(String token, MockHttpServletRequestBuilder request) {
        return request.header("Authorization", "Bearer " + token);
    }
}
