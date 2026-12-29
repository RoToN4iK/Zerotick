package me.roton.zerotick.storage;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

import java.net.URI;
import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;

class PhotoStorageTest {
    private final StorageProperties props = new StorageProperties(
        URI.create("https://account.r2.test"), "test-key", "test-secret", "photos", Duration.ofMinutes(5),
        URI.create("https://photos.zerotick.test")
    );
    private final S3Presigner presigner = new StorageConfig().presigner(props);
    private final S3Client client = new StorageConfig().client(props);
    private final PhotoStorage storage = new PhotoStorage(presigner, client, props);

    @AfterEach
    void close() {
        presigner.close();
        client.close();
    }

    @Test
    void pointsAtTheBucketAndKey() {
        URI url = storage.uploadUrl("vehicles/42/front.jpg", "image/jpeg", 1_000);

        assertThat(url.getScheme()).isEqualTo("https");
        assertThat(url.getHost()).isEqualTo("account.r2.test");
        assertThat(url.getPath()).isEqualTo("/photos/vehicles/42/front.jpg");
    }

    @Test
    void livesAsLongAsConfigured() {
        URI url = storage.uploadUrl("vehicles/42/front.jpg", "image/jpeg", 1_000);

        assertThat(url.getQuery()).contains("X-Amz-Expires=300");
    }

    @Test
    void signsTypeAndSize() {
        URI url = storage.uploadUrl("vehicles/42/front.jpg", "image/jpeg", 1_000);

        assertThat(url.getQuery()).contains("X-Amz-SignedHeaders=content-length;content-type;host");
    }

    @Test
    void publicUrlIsShortAndHasNoSignature() {
        assertThat(storage.publicUrl("vehicles/42/front.jpg"))
            .isEqualTo(URI.create("https://photos.zerotick.test/vehicles/42/front.jpg"));
    }

    @Test
    void neverShowsTheSecret() {
        URI url = storage.uploadUrl("vehicles/42/front.jpg", "image/jpeg", 1_000);

        assertThat(url.toString()).contains("test-key").doesNotContain("test-secret");
    }
}
