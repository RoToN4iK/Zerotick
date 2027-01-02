package me.roton.zerotick.lane.socket;

import com.jayway.jsonpath.JsonPath;
import io.micrometer.core.instrument.MeterRegistry;
import me.roton.zerotick.ApiIT;
import me.roton.zerotick.lane.engine.LaneEvent;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.messaging.converter.SimpleMessageConverter;
import org.springframework.messaging.simp.stomp.StompFrameHandler;
import org.springframework.messaging.simp.stomp.StompHeaders;
import org.springframework.messaging.simp.stomp.StompSession;
import org.springframework.messaging.simp.stomp.StompSessionHandlerAdapter;
import org.springframework.web.socket.WebSocketHttpHeaders;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.messaging.WebSocketStompClient;

import java.lang.reflect.Type;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;
import java.util.stream.LongStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Timeout(40)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class LaneSocketIT extends ApiIT {
    @LocalServerPort
    private int port;
    @Autowired
    private ApplicationEventPublisher publisher;
    @Autowired
    private MeterRegistry metrics;

    private final WebSocketStompClient client = new WebSocketStompClient(new StandardWebSocketClient());
    private final BlockingQueue<String> messages = new LinkedBlockingQueue<>();
    private String anna;
    private String boris;

    @BeforeEach
    void newUsers() throws Exception {
        client.setMessageConverter(new SimpleMessageConverter());
        anna = accessToken(register(uniqueEmail()));
        boris = accessToken(register(uniqueEmail()));
    }

    @AfterEach
    void stopClient() {
        client.stop();
    }

    @Test
    void viewersAreCounted() throws Exception {
        double before = viewers();
        StompSession first = connect(null);
        connect("Bearer " + anna);
        await().untilAsserted(() -> assertThat(viewers()).isEqualTo(before + 2));

        first.disconnect();
        await().untilAsserted(() -> assertThat(viewers()).isEqualTo(before + 1));
    }

    private double viewers() {
        return metrics.get("zerotick.viewers").gauge().value();
    }

    @Test
    void guestFollowsWholeLane() throws Exception {
        long lot = listLot(sellerToken(uniqueEmail()), "500", "520");
        long lane = scheduleLane(lot);
        subscribe(connect(null), "/topic/lanes/" + lane);
        startNow(lane);

        String opened = next();
        assertThat(JsonPath.<String>read(opened, "$.type")).isEqualTo("LOT_OPENED");
        assertThat(number(opened, "$.laneId")).isEqualTo(lane);
        assertThat(number(opened, "$.lotId")).isEqualTo(lot);
        assertThat(number(opened, "$.nextBid")).isEqualTo(500);
        assertThat(number(opened, "$.roundSeconds")).isEqualTo(3);
        assertThat(opened).doesNotContain("leader").doesNotContain("amount");
        Instant serverTime = Instant.parse(JsonPath.read(opened, "$.serverTime"));
        Instant closesAt = Instant.parse(JsonPath.read(opened, "$.closesAt"));
        assertThat(Duration.between(serverTime, closesAt)).isBetween(Duration.ofSeconds(2), Duration.ofSeconds(3));

        bid(anna, lane, lot, 500);
        bid(boris, lane, lot, 525);
        String first = next();
        String second = next();
        assertThat(JsonPath.<String>read(first, "$.type")).isEqualTo("BID_PLACED");
        assertThat(number(first, "$.amount")).isEqualTo(500);
        assertThat(number(first, "$.nextBid")).isEqualTo(525);
        assertThat(JsonPath.<String>read(first, "$.leader")).matches("Bidder #[0-9A-F]{6}");
        assertThat(number(first, "$.roundSeconds")).isEqualTo(1);
        assertThat(number(second, "$.amount")).isEqualTo(525);

        String lastChance = next();
        assertThat(JsonPath.<String>read(lastChance, "$.type")).isEqualTo("LAST_CHANCE");
        assertThat(number(lastChance, "$.lotId")).isEqualTo(lot);
        assertThat(number(lastChance, "$.amount")).isEqualTo(525);
        assertThat(number(lastChance, "$.roundSeconds")).isEqualTo(1);
        assertThat(JsonPath.<String>read(lastChance, "$.leader")).isEqualTo(JsonPath.<String>read(second, "$.leader"));
        mockMvc.perform(get("/api/lanes/{id}", lane)).andExpect(jsonPath("$.lastChance").value(true));
        mockMvc.perform(get("/api/lots/{id}", lot)).andExpect(jsonPath("$.lastChance").value(true));

        String closed = next();
        assertThat(JsonPath.<String>read(closed, "$.type")).isEqualTo("LOT_CLOSED");
        assertThat(JsonPath.<String>read(closed, "$.lotStatus")).isEqualTo("SOLD");
        assertThat(number(closed, "$.amount")).isEqualTo(525);
        assertThat(closed).doesNotContain("roundSeconds");
        assertThat(JsonPath.<String>read(closed, "$.leader")).isEqualTo(JsonPath.<String>read(second, "$.leader"));

        String finished = next();
        assertThat(JsonPath.<String>read(finished, "$.type")).isEqualTo("LANE_FINISHED");

        List<String> all = List.of(opened, first, second, lastChance, closed, finished);
        assertThat(all).extracting(m -> number(m, "$.seq")).containsExactly(1L, 2L, 3L, 4L, 5L, 6L);
        assertThat(all).allSatisfy(m -> assertThat(m)
            .doesNotContain("reserve").doesNotContain("leaderId").doesNotContain("sellerId"));
    }

    @Test
    void bidBeatenByMaxBidIsShownToo() throws Exception {
        long lot = listLot(sellerToken(uniqueEmail()), "500", "null");
        long lane = scheduleLane(lot);
        subscribe(connect(null), "/topic/lanes/" + lane);
        startNow(lane);
        next();

        mockMvc.perform(as(anna, json(post("/api/lots/{id}/max-bids", lot), "{\"maxAmount\": 1000}"))).andExpect(status().isOk());
        next();
        bid(boris, lane, lot, 525);
        String message = next();

        assertThat(number(message, "$.amount")).isEqualTo(550);
        assertThat(JsonPath.<List<Number>>read(message, "$.bids[*].amount")).extracting(Number::intValue).containsExactly(550, 525, 500);
        List<String> bidders = JsonPath.read(message, "$.bids[*].bidder");
        assertThat(bidders.get(0)).isEqualTo(JsonPath.<String>read(message, "$.leader")).isEqualTo(bidders.get(2));
        assertThat(bidders.get(1)).isNotEqualTo(bidders.get(0));
    }

    @Test
    void serverSaysThatItIsAlive() throws Exception {
        BlockingQueue<String> frames = new LinkedBlockingQueue<>();
        WebSocket socket = HttpClient.newHttpClient().newWebSocketBuilder()
            .buildAsync(URI.create("ws://localhost:" + port + "/ws"), new WebSocket.Listener() {
                @Override
                public CompletionStage<?> onText(WebSocket webSocket, CharSequence data, boolean last) {
                    frames.add(data.toString());
                    webSocket.request(1);
                    return null;
                }
            }).get(5, TimeUnit.SECONDS);

        try {
            socket.sendText("CONNECT\naccept-version:1.2\nhost:localhost\nheart-beat:10000,3000\n\n\0", true);

            assertThat(frames.poll(5, TimeUnit.SECONDS)).startsWith("CONNECTED").contains("heart-beat:2000,10000");
            assertThat(frames.poll(8, TimeUnit.SECONDS)).isEqualTo("\n");
            assertThat(frames.poll(8, TimeUnit.SECONDS)).isEqualTo("\n");
        } finally {
            socket.abort();
        }
    }

    @Test
    void pauseIsAnnounced() throws Exception {
        String admin = adminToken();
        long lane = scheduleLane(listLot(sellerToken(uniqueEmail()), "500", "null"));
        subscribe(connect(null), "/topic/lanes/" + lane);
        startNow(lane);
        next();

        mockMvc.perform(as(admin, post("/api/admin/lanes/{id}/pause", lane))).andExpect(status().isNoContent());
        mockMvc.perform(as(admin, post("/api/admin/lanes/{id}/resume", lane))).andExpect(status().isNoContent());

        assertThat(JsonPath.<String>read(next(), "$.type")).isEqualTo("LANE_PAUSED");
        assertThat(JsonPath.<String>read(next(), "$.type")).isEqualTo("LOT_RESUMED");
    }

    @Test
    void burstArrivesInOrder() throws Exception {
        long lane = 987_654_321;
        subscribe(connect(null), "/topic/lanes/" + lane);

        for (long seq = 1; seq <= 300; seq++) {
            publisher.publishEvent(new LaneEvent.LanePaused(lane, seq, Instant.now()));
        }

        List<Long> received = new ArrayList<>();
        for (int i = 0; i < 300; i++) {
            received.add(number(next(), "$.seq"));
        }
        assertThat(received).containsExactlyElementsOf(LongStream.rangeClosed(1, 300).boxed().toList());
    }

    @Test
    void invalidTokenIsRejected() {
        for (String token : new String[]{"Bearer not-a-token", "Bearer " + anna + "x", anna}) {
            assertThatThrownBy(() -> connect(token)).as(token).isInstanceOf(ExecutionException.class);
        }
    }

    @Test
    void onlyUserSubscribesToPersonalQueue() throws Exception {
        StompSession user = connect("Bearer " + anna);
        subscribe(user, "/user/queue/notifications");
        Thread.sleep(300);
        assertThat(user.isConnected()).isTrue();

        assertDisconnectedAfter(session -> subscribe(session, "/user/queue/notifications"));
    }

    @Test
    void internalDestinationsAreClosed() throws Exception {
        for (String destination : new String[]{"/queue/notifications", "/queue/**", "/**", "/*/lanes/1"}) {
            assertDisconnectedAfter(session -> subscribe(session, destination));
        }
    }

    @Test
    void clientsCannotSend() throws Exception {
        assertDisconnectedAfter(session -> session.send("/topic/lanes/1", "{\"type\":\"LOT_CLOSED\"}".getBytes(StandardCharsets.UTF_8)));
    }

    private interface Action {
        void run(StompSession session) throws Exception;
    }

    private void assertDisconnectedAfter(Action action) throws Exception {
        StompSession session = connect(null);
        assertThat(session.isConnected()).isTrue();

        action.run(session);

        await().atMost(Duration.ofSeconds(3)).until(() -> !session.isConnected());
    }

    private StompSession connect(String authorization) throws Exception {
        StompHeaders headers = new StompHeaders();
        if (authorization != null) {
            headers.add("Authorization", authorization);
        }
        return client.connectAsync("ws://localhost:" + port + "/ws", new WebSocketHttpHeaders(), headers,
            new StompSessionHandlerAdapter() {
            }).get(5, TimeUnit.SECONDS);
    }

    private void subscribe(StompSession session, String destination) throws Exception {
        session.subscribe(destination, new StompFrameHandler() {
            @Override
            public Type getPayloadType(StompHeaders headers) {
                return byte[].class;
            }

            @Override
            public void handleFrame(StompHeaders headers, Object payload) {
                messages.add(new String((byte[]) payload, StandardCharsets.UTF_8));
            }
        });
        Thread.sleep(200);
    }

    private String next() throws Exception {
        String message = messages.poll(8, TimeUnit.SECONDS);
        assertThat(message).as("next message").isNotNull();
        return message;
    }

    private static long number(String json, String path) {
        return JsonPath.<Number>read(json, path).longValue();
    }

    private void startNow(long lane) {
        jdbc.update("update lanes set starts_at = now() where id = ?", lane);
    }

    private void bid(String token, long lane, long lot, int amount) throws Exception {
        mockMvc.perform(as(token, json(post("/api/lanes/{lane}/lots/{lot}/bids", lane, lot), """
            {"amount": %d}
            """.formatted(amount)))).andExpect(status().isOk());
    }
}
