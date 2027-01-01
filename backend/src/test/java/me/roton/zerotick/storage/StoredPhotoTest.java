package me.roton.zerotick.storage;

import com.sun.net.httpserver.Headers;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.S3Exception;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class StoredPhotoTest {
    private static final byte[] PHOTO = {1, 2, 3, 4, 5};

    private final List<String> requests = new CopyOnWriteArrayList<>();

    private HttpServer server;
    private S3Presigner presigner;
    private S3Client client;
    private PhotoStorage storage;
    private volatile int answer;
    private volatile byte[] received;
    private volatile Headers headers;

    @BeforeEach
    void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        server.createContext("/", exchange -> {
            requests.add(exchange.getRequestMethod() + " " + exchange.getRequestURI().getPath());
            headers = exchange.getRequestHeaders();
            received = exchange.getRequestBody().readAllBytes();
            boolean download = exchange.getRequestMethod().equals("GET") && answer == 200;
            exchange.sendResponseHeaders(answer, download ? PHOTO.length : -1);
            if (download) {
                exchange.getResponseBody().write(PHOTO);
            }
            exchange.close();
        });
        server.start();

        StorageProperties props = new StorageProperties(
            URI.create("http://localhost:" + server.getAddress().getPort()),
            "test-key", "test-secret", "photos", Duration.ofMinutes(5),
            URI.create("https://photos.zerotick.test")
        );
        presigner = new StorageConfig().presigner(props);
        client = new StorageConfig().client(props);
        storage = new PhotoStorage(presigner, client, props);
    }

    @AfterEach
    void stop() {
        presigner.close();
        client.close();
        server.stop(0);
    }

    @Test
    void uploadedPhotoExists() {
        answer = 200;

        assertThat(storage.exists("vehicles/42/front.jpg")).isTrue();
        assertThat(requests).containsExactly("HEAD /photos/vehicles/42/front.jpg");
    }

    @Test
    void missingPhotoDoesNotExist() {
        answer = 404;

        assertThat(storage.exists("vehicles/42/front.jpg")).isFalse();
    }

    @Test
    void refusalIsNotTheSameAsMissing() {
        answer = 403;

        assertThatThrownBy(() -> storage.exists("vehicles/42/front.jpg")).isInstanceOf(S3Exception.class);
    }

    @Test
    void readsThePhoto() {
        answer = 200;

        assertThat(storage.read("vehicles/42/front.jpg")).isEqualTo(PHOTO);
        assertThat(requests).containsExactly("GET /photos/vehicles/42/front.jpg");
    }

    @Test
    void writesThePhotoInOnePiece() {
        answer = 200;

        storage.write("vehicles/42/front-small.jpg", PHOTO, "image/jpeg");

        assertThat(requests).containsExactly("PUT /photos/vehicles/42/front-small.jpg");
        assertThat(received).isEqualTo(PHOTO);
        assertThat(headers.getFirst("Content-Type")).isEqualTo("image/jpeg");
        assertThat(headers.getFirst("Content-Length")).isEqualTo("5");
        assertThat(headers).doesNotContainKeys("Content-Encoding", "X-amz-trailer");
    }
}
