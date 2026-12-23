package me.roton.zerotick.vehicle;

import com.jayway.jsonpath.JsonPath;
import me.roton.zerotick.ApiIT;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;

import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class SellerVehicleApiIT extends ApiIT {

    @Test
    void sellerAddsVehicle() throws Exception {
        String vin = uniqueVin();

        create(sellerToken(uniqueEmail()), vehicle(vin))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.id").isNumber())
            .andExpect(jsonPath("$.vin").value(vin))
            .andExpect(jsonPath("$.make").value("VOLKSWAGEN"))
            .andExpect(jsonPath("$.model").value("Golf"))
            .andExpect(jsonPath("$.year").value(2019))
            .andExpect(jsonPath("$.bodyType").value("Hatchback"))
            .andExpect(jsonPath("$.engine").value("1.5L 4 cyl"))
            .andExpect(jsonPath("$.fuel").value("Gasoline"))
            .andExpect(jsonPath("$.transmission").value("Manual"))
            .andExpect(jsonPath("$.drive").value("FWD"))
            .andExpect(jsonPath("$.odometerKm").value(84000))
            .andExpect(jsonPath("$.primaryDamage").value("FRONT_END"))
            .andExpect(jsonPath("$.secondaryDamage").value("SIDE"))
            .andExpect(jsonPath("$.titleType").value("SALVAGE"))
            .andExpect(jsonPath("$.hasKeys").value(true))
            .andExpect(jsonPath("$.runAndDrive").value(false))
            .andExpect(jsonPath("$.yard.name").value("Brno South"))
            .andExpect(jsonPath("$.yard.country").value("CZ"));
    }

    @Test
    void optionalFieldsCanBeMissing() throws Exception {
        create(sellerToken(uniqueEmail()), """
            {"vin": "%s", "make": "Skoda", "model": "Fabia", "year": 2015, "odometerKm": 0, "primaryDamage": "HAIL",
             "titleType": "CLEAN", "hasKeys": false, "runAndDrive": true, "yardId": %d}
            """.formatted(uniqueVin(), yardId()))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.bodyType").value(nullValue()))
            .andExpect(jsonPath("$.engine").value(nullValue()))
            .andExpect(jsonPath("$.fuel").value(nullValue()))
            .andExpect(jsonPath("$.transmission").value(nullValue()))
            .andExpect(jsonPath("$.drive").value(nullValue()))
            .andExpect(jsonPath("$.secondaryDamage").value(nullValue()))
            .andExpect(jsonPath("$.hasKeys").value(false))
            .andExpect(jsonPath("$.runAndDrive").value(true));
    }

    @Test
    void sameVinIsRejected() throws Exception {
        String vin = uniqueVin();
        create(sellerToken(uniqueEmail()), vehicle(vin)).andExpect(status().isCreated());

        create(sellerToken(uniqueEmail()), vehicle(vin.toLowerCase()))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.code").value("VIN_ALREADY_EXISTS"));
    }

    @Test
    void makeIsStoredInOneForm() throws Exception {
        String seller = sellerToken(uniqueEmail());

        for (String make : new String[]{"Honda", " HONDA ", "honda"}) {
            create(seller, vehicle(uniqueVin()).replace("Volkswagen", make))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.make").value("HONDA"));
        }
    }

    @Test
    void invalidVehicleIsRejected() throws Exception {
        String seller = sellerToken(uniqueEmail());
        String valid = vehicle(uniqueVin());

        assertInvalid(create(seller, valid.replace("2019", "1899")), "year");
        assertInvalid(create(seller, valid.replace("2019", "2101")), "year");
        assertInvalid(create(seller, valid.replace("84000", "-1")), "odometerKm");
        assertInvalid(create(seller, valid.replace("Golf", " ")), "model");
        assertInvalid(create(seller, valid.replace("Volkswagen", "")), "make");
        assertInvalid(create(seller, valid.replace("Golf", "G".repeat(61))), "model");
        assertInvalid(create(seller, valid.replace("\"hasKeys\": true", "\"hasKeys\": null")), "hasKeys");
        assertInvalid(create(seller, valid.replace("\"FRONT_END\"", "null")), "primaryDamage");
        create(seller, valid.replace("FRONT_END", "KRAKEN")).andExpect(status().isBadRequest());
        create(seller, vehicle("WVWZZZ1JZXW"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("INVALID_VIN"));

        create(seller, valid).andExpect(status().isCreated());
    }

    @Test
    void unknownYardIsNotFound() throws Exception {
        create(sellerToken(uniqueEmail()), vehicle(uniqueVin(), 999_999_999))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.code").value("YARD_NOT_FOUND"));
    }

    @Test
    void sellerSeesOnlyOwnVehicles() throws Exception {
        String seller = sellerToken(uniqueEmail());
        String older = uniqueVin();
        String newer = uniqueVin();
        create(seller, vehicle(older));
        create(seller, vehicle(newer));
        create(sellerToken(uniqueEmail()), vehicle(uniqueVin()));

        mockMvc.perform(as(seller, get("/api/seller/vehicles")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(2))
            .andExpect(jsonPath("$[0].vin").value(newer))
            .andExpect(jsonPath("$[1].vin").value(older))
            .andExpect(jsonPath("$[0].yard.name").value("Brno South"));
    }

    @Test
    void onlySellerManagesVehicles() throws Exception {
        String buyer = accessToken(register(uniqueEmail()));

        create(buyer, vehicle(uniqueVin())).andExpect(status().isForbidden());
        mockMvc.perform(as(buyer, get("/api/seller/vehicles"))).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/seller/vehicles")).andExpect(status().isUnauthorized());
    }

    @Test
    void yardWithVehiclesCannotBeDeleted() throws Exception {
        String admin = adminToken();
        String yard = mockMvc.perform(as(admin, json(post("/api/admin/yards"), """
            {"name": "Nitra Center", "city": "Nitra", "country": "SK"}
            """))).andReturn().getResponse().getContentAsString();
        int yardId = JsonPath.read(yard, "$.id");
        create(sellerToken(uniqueEmail()), vehicle(uniqueVin(), yardId)).andExpect(status().isCreated());

        mockMvc.perform(as(admin, delete("/api/admin/yards/{id}", yardId)))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.code").value("YARD_IN_USE"));
    }

    private ResultActions create(String token, String body) throws Exception {
        return mockMvc.perform(as(token, json(post("/api/seller/vehicles"), body)));
    }

    private static void assertInvalid(ResultActions result, String field) throws Exception {
        result.andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
            .andExpect(jsonPath("$.errors." + field).exists());
    }

    private long yardId() {
        return jdbc.queryForObject("select id from yards where name = 'Brno South'", Long.class);
    }

    private String vehicle(String vin) {
        return vehicle(vin, yardId());
    }

    private static String vehicle(String vin, long yardId) {
        return """
            {"vin": "%s", "make": "Volkswagen", "model": "Golf", "year": 2019, "bodyType": "Hatchback",
             "engine": "1.5L 4 cyl", "fuel": "Gasoline", "transmission": "Manual", "drive": "FWD",
             "odometerKm": 84000, "primaryDamage": "FRONT_END", "secondaryDamage": "SIDE", "titleType": "SALVAGE",
             "hasKeys": true, "runAndDrive": false, "yardId": %d}
            """.formatted(vin, yardId);
    }
}
