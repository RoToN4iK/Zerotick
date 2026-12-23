package me.roton.zerotick.lot;

import com.jayway.jsonpath.JsonPath;
import me.roton.zerotick.ApiIT;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class SellerLotApiIT extends ApiIT {

    @Test
    void sellerCreatesDraft() throws Exception {
        String seller = sellerToken(uniqueEmail());
        long vehicleId = createVehicle(seller);

        create(seller, vehicleId, "500", "2500.50")
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.id").isNumber())
            .andExpect(jsonPath("$.status").value("DRAFT"))
            .andExpect(jsonPath("$.startingBid").value(500.0))
            .andExpect(jsonPath("$.reservePrice").value(2500.5))
            .andExpect(jsonPath("$.currentBid").value(nullValue()))
            .andExpect(jsonPath("$.price").value(500.0))
            .andExpect(jsonPath("$.vehicle.id").value(vehicleId))
            .andExpect(jsonPath("$.vehicle.make").value("VOLKSWAGEN"))
            .andExpect(jsonPath("$.vehicle.yard.name").value("Brno South"));
    }

    @Test
    void reserveIsOptional() throws Exception {
        String seller = sellerToken(uniqueEmail());

        create(seller, createVehicle(seller), "1", "null")
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.reservePrice").value(nullValue()));
        create(seller, createVehicle(seller), "500", "500.00")
            .andExpect(status().isCreated());
    }

    @Test
    void invalidPricesAreRejected() throws Exception {
        String seller = sellerToken(uniqueEmail());
        long vehicleId = createVehicle(seller);

        for (String[] prices : new String[][]{{"0.99", "null"}, {"null", "null"}, {"10.001", "null"}, {"500", "499.99"}, {"500", "600.001"}}) {
            create(seller, vehicleId, prices[0], prices[1])
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
        }
        create(seller, vehicleId, "500", "600").andExpect(status().isCreated());
    }

    @Test
    void vehicleCannotBeListedTwice() throws Exception {
        String seller = sellerToken(uniqueEmail());
        long vehicleId = createVehicle(seller);
        createLot(seller, vehicleId);

        create(seller, vehicleId, "700", "null")
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.code").value("VEHICLE_ALREADY_LISTED"));
    }

    @Test
    void foreignVehicleIsNotFound() throws Exception {
        String seller = sellerToken(uniqueEmail());
        long foreign = createVehicle(sellerToken(uniqueEmail()));

        for (long vehicleId : new long[]{foreign, 999_999_999}) {
            create(seller, vehicleId, "500", "null")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("VEHICLE_NOT_FOUND"));
        }
    }

    @Test
    void sellerSeesOnlyOwnLots() throws Exception {
        String seller = sellerToken(uniqueEmail());
        long older = createLot(seller, createVehicle(seller));
        long newer = createLot(seller, createVehicle(seller));
        String other = sellerToken(uniqueEmail());
        createLot(other, createVehicle(other));

        mockMvc.perform(as(seller, get("/api/seller/lots")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(2))
            .andExpect(jsonPath("$[0].id").value(newer))
            .andExpect(jsonPath("$[1].id").value(older))
            .andExpect(jsonPath("$[0].vehicle.yard.name").value("Brno South"));
    }

    @Test
    void pricesChangeOnlyInDraft() throws Exception {
        String seller = sellerToken(uniqueEmail());
        long lotId = createLot(seller, createVehicle(seller));

        update(seller, lotId, "800", "null")
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.startingBid").value(800.0))
            .andExpect(jsonPath("$.price").value(800.0))
            .andExpect(jsonPath("$.reservePrice").value(nullValue()));
        update(seller, lotId, "800", "799")
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));

        action(seller, lotId, "publish");
        assertInvalidStatus(update(seller, lotId, "900", "null"));
        assertThat(startingBid(lotId)).isEqualTo("800.00");
    }

    @Test
    void draftIsPublishedOnce() throws Exception {
        String seller = sellerToken(uniqueEmail());
        long lotId = createLot(seller, createVehicle(seller));

        action(seller, lotId, "publish")
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("LISTED"));
        assertInvalidStatus(action(seller, lotId, "publish"));
        assertThat(lotStatus(lotId)).isEqualTo("LISTED");
    }

    @Test
    void canceledLotFreesVehicle() throws Exception {
        String seller = sellerToken(uniqueEmail());
        long vehicleId = createVehicle(seller);
        long lotId = createLot(seller, vehicleId);

        assertInvalidStatus(action(seller, lotId, "cancel"));
        action(seller, lotId, "publish");
        action(seller, lotId, "cancel")
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("CANCELED"));
        assertInvalidStatus(action(seller, lotId, "publish"));

        create(seller, vehicleId, "500", "null").andExpect(status().isCreated());
    }

    @Test
    void foreignLotIsNotFound() throws Exception {
        String owner = sellerToken(uniqueEmail());
        long lotId = createLot(owner, createVehicle(owner));
        String stranger = sellerToken(uniqueEmail());

        assertLotNotFound(update(stranger, lotId, "1", "null"));
        assertLotNotFound(action(stranger, lotId, "publish"));
        assertLotNotFound(action(stranger, lotId, "cancel"));
        assertLotNotFound(action(owner, 999_999_999, "publish"));
        assertThat(lotStatus(lotId)).isEqualTo("DRAFT");
        assertThat(startingBid(lotId)).isEqualTo("500.00");
    }

    @Test
    void onlySellerManagesLots() throws Exception {
        String buyer = accessToken(register(uniqueEmail()));

        create(buyer, 1, "500", "null").andExpect(status().isForbidden());
        action(buyer, 1, "publish").andExpect(status().isForbidden());
        mockMvc.perform(get("/api/seller/lots")).andExpect(status().isUnauthorized());
    }

    @Test
    void parallelPublishSucceedsOnce() throws Exception {
        String seller = sellerToken(uniqueEmail());
        long lotId = createLot(seller, createVehicle(seller));
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Integer>> futures = new ArrayList<>();

        try (ExecutorService pool = Executors.newFixedThreadPool(8)) {
            for (int i = 0; i < 8; i++) {
                futures.add(pool.submit(() -> {
                    start.await();
                    return action(seller, lotId, "publish").andReturn().getResponse().getStatus();
                }));
            }
            start.countDown();
        }

        List<Integer> statuses = new ArrayList<>();
        for (Future<Integer> future : futures) {
            statuses.add(future.get(10, TimeUnit.SECONDS));
        }
        assertThat(statuses).containsOnly(200, 409).containsOnlyOnce(200);
    }

    private ResultActions create(String token, long vehicleId, String startingBid, String reservePrice) throws Exception {
        return mockMvc.perform(as(token, json(post("/api/seller/lots"), """
            {"vehicleId": %d, "startingBid": %s, "reservePrice": %s}
            """.formatted(vehicleId, startingBid, reservePrice))));
    }

    private long createLot(String token, long vehicleId) throws Exception {
        String body = create(token, vehicleId, "500", "2500").andReturn().getResponse().getContentAsString();
        return JsonPath.<Number>read(body, "$.id").longValue();
    }

    private ResultActions update(String token, long lotId, String startingBid, String reservePrice) throws Exception {
        return mockMvc.perform(as(token, json(put("/api/seller/lots/{id}", lotId), """
            {"startingBid": %s, "reservePrice": %s}
            """.formatted(startingBid, reservePrice))));
    }

    private ResultActions action(String token, long lotId, String action) throws Exception {
        return mockMvc.perform(as(token, post("/api/seller/lots/{id}/" + action, lotId)));
    }

    private static void assertInvalidStatus(ResultActions result) throws Exception {
        result.andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("INVALID_LOT_STATUS"));
    }

    private static void assertLotNotFound(ResultActions result) throws Exception {
        result.andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("LOT_NOT_FOUND"));
    }

    private String lotStatus(long lotId) {
        return jdbc.queryForObject("select status from lots where id = ?", String.class, lotId);
    }

    private String startingBid(long lotId) {
        return jdbc.queryForObject("select starting_bid::text from lots where id = ?", String.class, lotId);
    }
}
