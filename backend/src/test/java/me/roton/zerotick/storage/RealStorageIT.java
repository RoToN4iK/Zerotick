package me.roton.zerotick.storage;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.core.io.ClassPathResource;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;

@EnabledIfEnvironmentVariable(named = "R2_ENDPOINT", matches = "https://.+")
class RealStorageIT {
    private static final String KEY = "checks/first.jpg";

    private final StorageProperties props = new StorageProperties(
        URI.create(System.getenv("R2_ENDPOINT")),
        System.getenv("R2_ACCESS_KEY"),
        System.getenv("R2_SECRET_KEY"),
        "zerotick-dev",
        Duration.ofMinutes(1),
        URI.create(System.getenv().getOrDefault("R2_PUBLIC_URL", "https://photos.invalid"))
    );
    private final S3Presigner presigner = new StorageConfig().presigner(props);
    private final S3Client client = new StorageConfig().client(props);
    private final PhotoStorage storage = new PhotoStorage(presigner, client, props);
    private final HttpClient http = HttpClient.newHttpClient();

    @AfterEach
    void close() {
        presigner.close();
        client.close();
        http.close();
    }

    @Test
    void acceptsThePromisedPhoto() throws Exception {
        byte[] photo = photo();
        URI url = storage.uploadUrl(KEY, "image/jpeg", photo.length);

        HttpResponse<String> response = put(url, "image/jpeg", photo);

        assertThat(response.statusCode()).as(response.body()).isEqualTo(200);
        assertThat(storage.exists(KEY)).isTrue();
    }

    @Test
    @EnabledIfEnvironmentVariable(named = "R2_PUBLIC_URL", matches = "https://.+")
    void everyoneCanOpenTheUploadedPhoto() throws Exception {
        byte[] photo = photo();
        put(storage.uploadUrl(KEY, "image/jpeg", photo.length), "image/jpeg", photo);

        HttpRequest request = HttpRequest.newBuilder(storage.publicUrl(KEY)).timeout(Duration.ofSeconds(20)).build();
        HttpResponse<byte[]> response = http.send(request, HttpResponse.BodyHandlers.ofByteArray());

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.headers().firstValue("Content-Type")).hasValue("image/jpeg");
        assertThat(response.body()).isEqualTo(photo);
    }

    @Test
    void readsWhatItWrote() throws Exception {
        byte[] photo = photo();

        storage.write(KEY, photo, "image/jpeg");

        assertThat(storage.read(KEY)).isEqualTo(photo);
    }

    @Test
    void knowsThatPhotoIsMissing() {
        assertThat(storage.exists("checks/missing.jpg")).isFalse();
    }

    @Test
    void rejectsAnotherSize() throws Exception {
        byte[] photo = photo();
        URI url = storage.uploadUrl(KEY, "image/jpeg", photo.length - 1);

        assertThat(put(url, "image/jpeg", photo).statusCode()).isEqualTo(403);
    }

    @Test
    void rejectsAnotherType() throws Exception {
        byte[] photo = photo();
        URI url = storage.uploadUrl(KEY, "image/jpeg", photo.length);

        assertThat(put(url, "text/html", photo).statusCode()).isEqualTo(403);
    }

    private HttpResponse<String> put(URI url, String contentType, byte[] body) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(url)
            .timeout(Duration.ofSeconds(20))
            .header("Content-Type", contentType)
            .PUT(HttpRequest.BodyPublishers.ofByteArray(body))
            .build();

        return http.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private static byte[] photo() throws IOException {
        return new ClassPathResource("storage/photo.jpg").getContentAsByteArray();
    }
}
