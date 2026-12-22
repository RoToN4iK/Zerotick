package me.roton.zerotick.vin;

import com.sun.net.httpserver.HttpServer;
import me.roton.zerotick.ApiIT;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.ResultActions;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class VinApiIT extends ApiIT {
    private static final String HONDA = "1HGCM82633A004352";
    private static final String VOLKSWAGEN = "WVWZZZ1JZXW000001";

    private static final String HONDA_JSON = """
        {"Count": 1, "Message": "Results returned successfully", "Results": [{
          "Make": "HONDA", "Model": "Accord", "ModelYear": "2003", "BodyClass": "Coupe",
          "DisplacementL": "2.998832712", "EngineCylinders": "6", "FuelTypePrimary": "Gasoline",
          "TransmissionStyle": "Automatic", "DriveType": "", "ErrorCode": "0", "Trim": "EX-V6"
        }]}
        """;
    private static final String VOLKSWAGEN_JSON = """
        {"Count": 1, "Results": [{
          "Make": "VOLKSWAGEN", "Model": "", "ModelYear": "1999", "BodyClass": "",
          "DisplacementL": "", "EngineCylinders": "", "FuelTypePrimary": "",
          "TransmissionStyle": "", "DriveType": "", "ErrorCode": "1,5,14,400"
        }]}
        """;

    private static final ExecutorService POOL = Executors.newCachedThreadPool();
    private static final List<String> REQUESTS = new CopyOnWriteArrayList<>();
    private static final HttpServer NHTSA = startNhtsa();

    private static volatile int nhtsaStatus;
    private static volatile String nhtsaBody;
    private static volatile long nhtsaDelayMs;

    @DynamicPropertySource
    static void nhtsaUrl(DynamicPropertyRegistry registry) {
        registry.add("zerotick.vin.base-url", () -> "http://127.0.0.1:" + NHTSA.getAddress().getPort());
    }

    @BeforeEach
    void resetNhtsa() {
        nhtsaReturns(200, HONDA_JSON);
        nhtsaDelayMs = 0;
        REQUESTS.clear();
    }

    @AfterAll
    static void stopNhtsa() {
        NHTSA.stop(0);
        POOL.shutdownNow();
    }

    @Test
    void knownVinIsDecoded() throws Exception {
        decode(HONDA)
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.vin").value(HONDA))
            .andExpect(jsonPath("$.status").value("DECODED"))
            .andExpect(jsonPath("$.make").value("HONDA"))
            .andExpect(jsonPath("$.model").value("Accord"))
            .andExpect(jsonPath("$.year").value(2003))
            .andExpect(jsonPath("$.bodyType").value("Coupe"))
            .andExpect(jsonPath("$.engine").value("3.0L 6 cyl"))
            .andExpect(jsonPath("$.fuel").value("Gasoline"))
            .andExpect(jsonPath("$.transmission").value("Automatic"))
            .andExpect(jsonPath("$.drive").value(nullValue()));

        assertThat(REQUESTS).containsExactly("/api/vehicles/DecodeVinValues/" + HONDA + "?format=json");
    }

    @Test
    void europeanVinIsPartial() throws Exception {
        nhtsaReturns(200, VOLKSWAGEN_JSON);

        decode(VOLKSWAGEN)
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("PARTIAL"))
            .andExpect(jsonPath("$.make").value("VOLKSWAGEN"))
            .andExpect(jsonPath("$.year").value(1999))
            .andExpect(jsonPath("$.model").value(nullValue()))
            .andExpect(jsonPath("$.engine").value(nullValue()))
            .andExpect(jsonPath("$.fuel").value(nullValue()));
    }

    @Test
    void lowercaseVinIsNormalized() throws Exception {
        decode(HONDA.toLowerCase())
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.vin").value(HONDA));
    }

    @Test
    void checkDigitCanBeX() throws Exception {
        decode("1M8GDM9AXKP042788").andExpect(status().isOk());
    }

    @Test
    void invalidVinIsRejected() throws Exception {
        String wrongCheckDigit = "1HGCM82643A004352";
        String tooShort = "1HGCM82633A00435";
        String tooLong = "1HGCM82633A0043521";
        String letterO = "WVWZZZ1JZXWO00001";
        String letterI = "WVWZZZ1JZXWI00001";
        String letterQ = "WVWZZZ1JZXWQ00001";
        String cyrillic = "WVWZZZ1JZXШ000001";

        for (String vin : List.of(wrongCheckDigit, tooShort, tooLong, letterO, letterI, letterQ, cyrillic)) {
            decode(vin)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_VIN"));
        }
        assertThat(REQUESTS).isEmpty();
    }

    @Test
    void brokenNhtsaIsNotAnError() throws Exception {
        nhtsaReturns(500, "{}");
        assertUnavailable(decode(HONDA));

        nhtsaReturns(200, "<html>Maintenance</html>");
        assertUnavailable(decode(HONDA));

        nhtsaReturns(200, "{\"Results\": []}");
        assertUnavailable(decode(HONDA));
    }

    @Test
    void slowNhtsaIsNotAnError() throws Exception {
        nhtsaDelayMs = 5000;

        assertUnavailable(decode(HONDA));
    }

    @Test
    void onlySellerCanDecode() throws Exception {
        String buyer = accessToken(register(uniqueEmail()));

        mockMvc.perform(as(buyer, get("/api/seller/vin/{vin}", HONDA))).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/seller/vin/{vin}", HONDA)).andExpect(status().isUnauthorized());
    }

    private ResultActions decode(String vin) throws Exception {
        return mockMvc.perform(as(sellerToken(uniqueEmail()), get("/api/seller/vin/{vin}", vin)));
    }

    private static void assertUnavailable(ResultActions result) throws Exception {
        result.andExpect(status().isOk())
            .andExpect(jsonPath("$.vin").value(HONDA))
            .andExpect(jsonPath("$.status").value("UNAVAILABLE"))
            .andExpect(jsonPath("$.make").value(nullValue()))
            .andExpect(jsonPath("$.year").value(nullValue()));
    }

    private static void nhtsaReturns(int status, String body) {
        nhtsaStatus = status;
        nhtsaBody = body;
    }

    private static HttpServer startNhtsa() {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
            server.setExecutor(POOL);
            server.createContext("/", exchange -> {
                REQUESTS.add(exchange.getRequestURI().toString());
                sleep(nhtsaDelayMs);
                byte[] body = nhtsaBody.getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().add("Content-Type", nhtsaBody.startsWith("<") ? "text/html" : "application/json");
                exchange.sendResponseHeaders(nhtsaStatus, body.length);
                exchange.getResponseBody().write(body);
                exchange.close();
            });
            server.start();
            return server;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
