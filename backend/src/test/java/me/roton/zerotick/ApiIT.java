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

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Arrays;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;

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

    protected long listLot(String sellerToken, String startingBid, String reservePrice) throws Exception {
        String body = mockMvc.perform(as(sellerToken, json(post("/api/seller/lots"), """
            {"vehicleId": %d, "startingBid": %s, "reservePrice": %s}
            """.formatted(createVehicle(sellerToken), startingBid, reservePrice)))).andReturn().getResponse().getContentAsString();
        long id = JsonPath.<Number>read(body, "$.id").longValue();
        mockMvc.perform(as(sellerToken, post("/api/seller/lots/{id}/publish", id)));
        return id;
    }

    protected String addPhoto(long lotId, int position) {
        long vehicleId = jdbc.queryForObject("select vehicle_id from lots where id = ?", Long.class, lotId);
        String key = "vehicles/%d/%s.jpeg".formatted(vehicleId, UUID.randomUUID());
        jdbc.update("insert into vehicle_photos (vehicle_id, object_key, position) values (?, ?, ?)", vehicleId, key, position);
        return key;
    }

    protected String addSmallPhoto(String key) {
        String smallKey = key.replace(".jpeg", "-small.jpg");
        jdbc.update("update vehicle_photos set small_key = ? where object_key = ?", smallKey, key);
        return smallKey;
    }

    protected long scheduleLane(long... lotIds) throws Exception {
        String admin = adminToken();
        Long yardId = jdbc.queryForObject("select id from yards where name = 'Brno South'", Long.class);
        String body = mockMvc.perform(as(admin, json(post("/api/admin/lanes"), """
            {"yardId": %d, "name": "Lane", "startsAt": "%s"}
            """.formatted(yardId, Instant.now().plus(1, ChronoUnit.DAYS))))).andReturn().getResponse().getContentAsString();
        long id = JsonPath.<Number>read(body, "$.id").longValue();
        mockMvc.perform(as(admin, json(put("/api/admin/lanes/{id}/lots", id), """
            {"lotIds": %s}
            """.formatted(Arrays.toString(lotIds)))));
        return id;
    }

    protected void assertWalletsConsistent() {
        assertThat(jdbc.queryForList("""
            select w.user_id, w.reserved, w.deposit,
                   coalesce((select sum(l.current_bid) from lots l
                             where l.leader_id = w.user_id
                               and l.status in ('PRE_BIDDING', 'LIVE', 'SOLD', 'ON_APPROVAL')), 0) as leading,
                   coalesce((select sum(case e.type when 'RESERVE' then e.amount else -e.amount end)
                             from wallet_ledger e
                             where e.user_id = w.user_id and e.type <> 'DEPOSIT'), 0) as ledger
            from wallets w
            """))
            .allSatisfy(w -> {
                BigDecimal reserved = (BigDecimal) w.get("reserved");
                assertThat(reserved).as(w + "").isEqualByComparingTo((BigDecimal) w.get("leading"));
                assertThat(reserved).as(w + "").isEqualByComparingTo((BigDecimal) w.get("ledger"));
                assertThat(reserved).as(w + "").isLessThanOrEqualTo(((BigDecimal) w.get("deposit")).multiply(BigDecimal.TEN));
            });
    }

    protected void leadLot(long lotId) throws Exception {
        String buyer = accessToken(register(uniqueEmail()));
        MockHttpServletResponse response = mockMvc.perform(as(buyer, json(post("/api/lots/{id}/max-bids", lotId), """
            {"maxAmount": 1000}
            """))).andReturn().getResponse();
        assertThat(response.getStatus()).as(response.getContentAsString()).isEqualTo(200);
    }

    protected long quickBuyer(int deposit) {
        Long id = jdbc.queryForObject("""
            insert into users (email, password_hash, display_name, role) values (?, 'none', 'Quick', 'BUYER') returning id
            """, Long.class, uniqueEmail());
        jdbc.update("insert into wallets (user_id, deposit) values (?, ?)", id, deposit);
        return id;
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
