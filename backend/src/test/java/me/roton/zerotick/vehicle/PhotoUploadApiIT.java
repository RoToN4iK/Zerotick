package me.roton.zerotick.vehicle;

import com.jayway.jsonpath.JsonPath;
import me.roton.zerotick.ApiIT;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.matchesPattern;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class PhotoUploadApiIT extends ApiIT {
    private static final String UUID = "[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}";
    private static final long MAX_SIZE = 5 * 1024 * 1024;

    @Test
    void sellerGetsUploadLink() throws Exception {
        String seller = sellerToken(uniqueEmail());
        long vehicle = createVehicle(seller);

        String body = link(seller, vehicle, "image/jpeg", 300_000)
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.key").value(matchesPattern("vehicles/" + vehicle + "/" + UUID + "\\.jpe?g")))
            .andReturn().getResponse().getContentAsString();

        String key = JsonPath.read(body, "$.key");
        String url = JsonPath.read(body, "$.url");
        assertThat(url).contains("/zerotick-dev/" + key + "?").contains("X-Amz-Signature=");
    }

    @Test
    void webpKeepsItsExtension() throws Exception {
        String seller = sellerToken(uniqueEmail());

        link(seller, createVehicle(seller), "image/webp", 300_000)
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.key").value(matchesPattern(".+\\.webp")));
    }

    @Test
    void everyLinkHasItsOwnKey() throws Exception {
        String seller = sellerToken(uniqueEmail());
        long vehicle = createVehicle(seller);

        assertThat(key(link(seller, vehicle, "image/jpeg", 300_000)))
            .isNotEqualTo(key(link(seller, vehicle, "image/jpeg", 300_000)));
    }

    @Test
    void foreignVehicleIsNotFound() throws Exception {
        long foreign = createVehicle(sellerToken(uniqueEmail()));
        String seller = sellerToken(uniqueEmail());

        for (long vehicle : new long[]{foreign, 999_999_999}) {
            link(seller, vehicle, "image/jpeg", 300_000)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("VEHICLE_NOT_FOUND"));
        }
    }

    @Test
    void wrongFileIsRejected() throws Exception {
        String seller = sellerToken(uniqueEmail());
        long vehicle = createVehicle(seller);

        assertInvalid(link(seller, vehicle, "image/gif", 300_000), "contentType");
        assertInvalid(link(seller, vehicle, "text/html", 300_000), "contentType");
        assertInvalid(link(seller, vehicle, "image/jpeg", 0), "size");
        assertInvalid(link(seller, vehicle, "image/jpeg", MAX_SIZE + 1), "size");
        link(seller, vehicle, "image/jpeg", MAX_SIZE).andExpect(status().isOk());
    }

    @Test
    void onlySellerGetsUploadLink() throws Exception {
        long vehicle = createVehicle(sellerToken(uniqueEmail()));

        link(accessToken(register(uniqueEmail())), vehicle, "image/jpeg", 300_000).andExpect(status().isForbidden());
        mockMvc.perform(post("/api/seller/vehicles/{id}/photos/upload-url", vehicle)).andExpect(status().isUnauthorized());
    }

    private ResultActions link(String token, long vehicle, String contentType, long size) throws Exception {
        return mockMvc.perform(as(token, json(post("/api/seller/vehicles/{id}/photos/upload-url", vehicle), """
            {"contentType": "%s", "size": %d}
            """.formatted(contentType, size))));
    }

    private static String key(ResultActions result) throws Exception {
        return JsonPath.read(result.andReturn().getResponse().getContentAsString(), "$.key");
    }

    private static void assertInvalid(ResultActions result, String field) throws Exception {
        result.andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
            .andExpect(jsonPath("$.errors." + field).exists());
    }
}
