package me.roton.zerotick.vehicle;

import com.jayway.jsonpath.JsonPath;
import me.roton.zerotick.ApiIT;
import me.roton.zerotick.storage.PhotoStorage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class PhotoConfirmApiIT extends ApiIT {
    private static final int MAX_PHOTOS = 15;

    @MockitoBean
    PhotoStorage storage;

    @BeforeEach
    void everythingIsUploaded() {
        when(storage.exists(anyString())).thenReturn(true);
        when(storage.read(anyString())).thenReturn(new byte[0]);
    }

    @Test
    void sellerAddsPhotos() throws Exception {
        String seller = sellerToken(uniqueEmail());
        long vehicle = createVehicle(seller);
        String key = key(vehicle);

        confirm(seller, vehicle, key)
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.id").isNumber())
            .andExpect(jsonPath("$.key").value(key))
            .andExpect(jsonPath("$.position").value(0));
        confirm(seller, vehicle, key(vehicle))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.position").value(1));
    }

    @Test
    void confirmedPhotoGetsSmallOne() throws Exception {
        String seller = sellerToken(uniqueEmail());
        long vehicle = createVehicle(seller);
        String key = key(vehicle);
        AtomicBoolean inTransaction = new AtomicBoolean();
        when(storage.read(key)).thenAnswer(call -> {
            inTransaction.set(TransactionSynchronizationManager.isActualTransactionActive());
            return photo();
        });

        confirm(seller, vehicle, key).andExpect(status().isCreated()).andExpect(jsonPath("$.key").value(key));

        assertThat(smallKey(key)).isEqualTo(key.replace(".jpeg", "-small.jpg"));
        verify(storage).write(eq(smallKey(key)), any(), eq("image/jpeg"));
        assertThat(inTransaction).isFalse();
    }

    @Test
    void photoThatCannotBeDecodedIsStillConfirmed() throws Exception {
        String seller = sellerToken(uniqueEmail());
        long vehicle = createVehicle(seller);
        String key = key(vehicle);

        confirm(seller, vehicle, key).andExpect(status().isCreated());

        assertThat(photos(vehicle)).isEqualTo(1);
        assertThat(smallKey(key)).isNull();
    }

    @Test
    void secondClickAddsTheMissingSmallPhoto() throws Exception {
        String seller = sellerToken(uniqueEmail());
        long vehicle = createVehicle(seller);
        String key = key(vehicle);
        long id = id(confirm(seller, vehicle, key));
        when(storage.read(key)).thenReturn(photo());

        assertThat(id(confirm(seller, vehicle, key))).isEqualTo(id);
        assertThat(smallKey(key)).isNotNull();

        confirm(seller, vehicle, key).andExpect(status().isCreated());
        verify(storage, times(2)).read(key);
        assertThat(photos(vehicle)).isEqualTo(1);
    }

    @Test
    void photoThatWasNotUploadedIsNotFound() throws Exception {
        String seller = sellerToken(uniqueEmail());
        long vehicle = createVehicle(seller);
        String key = key(vehicle);
        when(storage.exists(key)).thenReturn(false);

        assertPhotoNotFound(confirm(seller, vehicle, key));
        assertThat(photos(vehicle)).isZero();
    }

    @Test
    void photoOfAnotherVehicleIsNotFound() throws Exception {
        String seller = sellerToken(uniqueEmail());
        long vehicle = createVehicle(seller);
        long another = createVehicle(sellerToken(uniqueEmail()));

        assertPhotoNotFound(confirm(seller, vehicle, key(another)));
        assertPhotoNotFound(confirm(seller, vehicle, "vehicles/" + vehicle + "0/" + UUID.randomUUID() + ".jpeg"));
        assertPhotoNotFound(confirm(seller, vehicle, "checks/first.jpg"));
        assertThat(photos(vehicle)).isZero();
    }

    @Test
    void secondClickReturnsTheSamePhoto() throws Exception {
        String seller = sellerToken(uniqueEmail());
        long vehicle = createVehicle(seller);
        String key = key(vehicle);

        assertThat(id(confirm(seller, vehicle, key))).isEqualTo(id(confirm(seller, vehicle, key)));
        assertThat(photos(vehicle)).isEqualTo(1);
    }

    @Test
    void sixteenthPhotoIsRejected() throws Exception {
        String seller = sellerToken(uniqueEmail());
        long vehicle = createVehicle(seller);
        String last = key(vehicle);
        for (int i = 1; i < MAX_PHOTOS; i++) {
            confirm(seller, vehicle, key(vehicle)).andExpect(status().isCreated());
        }
        confirm(seller, vehicle, last).andExpect(status().isCreated());

        confirm(seller, vehicle, key(vehicle))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.code").value("TOO_MANY_PHOTOS"));
        verify(storage, times(MAX_PHOTOS)).read(anyString());
        confirm(seller, vehicle, last).andExpect(status().isCreated());
        assertThat(photos(vehicle)).isEqualTo(MAX_PHOTOS);
    }

    @Test
    void photosConfirmedTogetherAllFit() throws Exception {
        String seller = sellerToken(uniqueEmail());
        long vehicle = createVehicle(seller);

        List<Integer> statuses = together(MAX_PHOTOS + 5, () -> confirm(seller, vehicle, key(vehicle)));

        assertThat(statuses).filteredOn(status -> status == 201).hasSize(MAX_PHOTOS);
        assertThat(statuses).filteredOn(status -> status == 409).hasSize(5);
        assertThat(photos(vehicle)).isEqualTo(MAX_PHOTOS);
    }

    @Test
    void foreignVehicleIsNotFound() throws Exception {
        long foreign = createVehicle(sellerToken(uniqueEmail()));

        confirm(sellerToken(uniqueEmail()), foreign, key(foreign))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.code").value("VEHICLE_NOT_FOUND"));
        assertThat(photos(foreign)).isZero();
    }

    @Test
    void emptyKeyIsRejected() throws Exception {
        String seller = sellerToken(uniqueEmail());

        confirm(seller, createVehicle(seller), " ")
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.errors.key").exists());
    }

    private ResultActions confirm(String token, long vehicle, String key) throws Exception {
        return mockMvc.perform(as(token, json(post("/api/seller/vehicles/{id}/photos", vehicle), """
            {"key": "%s"}
            """.formatted(key))));
    }

    private int photos(long vehicle) {
        return jdbc.queryForObject("select count(*) from vehicle_photos where vehicle_id = ?", Integer.class, vehicle);
    }

    private String smallKey(String key) {
        return jdbc.queryForObject("select small_key from vehicle_photos where object_key = ?", String.class, key);
    }

    private static byte[] photo() throws IOException {
        return new ClassPathResource("storage/photo.jpg").getContentAsByteArray();
    }

    private static String key(long vehicle) {
        return "vehicles/%d/%s.jpeg".formatted(vehicle, UUID.randomUUID());
    }

    private static long id(ResultActions result) throws Exception {
        String body = result.andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return JsonPath.<Number>read(body, "$.id").longValue();
    }

    private static void assertPhotoNotFound(ResultActions result) throws Exception {
        result.andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("PHOTO_NOT_FOUND"));
    }

    private static List<Integer> together(int count, Callable<ResultActions> request) throws Exception {
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Integer>> answers = new ArrayList<>();
        try (ExecutorService pool = Executors.newFixedThreadPool(count)) {
            for (int i = 0; i < count; i++) {
                answers.add(pool.submit(() -> {
                    start.await();
                    return request.call().andReturn().getResponse().getStatus();
                }));
            }
            start.countDown();
        }
        List<Integer> statuses = new ArrayList<>();
        for (Future<Integer> answer : answers) {
            statuses.add(answer.get());
        }
        return statuses;
    }
}
