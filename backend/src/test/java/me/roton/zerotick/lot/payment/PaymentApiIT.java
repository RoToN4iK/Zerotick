package me.roton.zerotick.lot.payment;

import io.micrometer.core.instrument.DistributionSummary;
import io.micrometer.core.instrument.MeterRegistry;
import me.roton.zerotick.ApiIT;
import me.roton.zerotick.lane.engine.store.LiveLot;
import me.roton.zerotick.lane.engine.store.LiveLotStore;
import me.roton.zerotick.vehicle.DamageType;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Timeout(60)
class PaymentApiIT extends ApiIT {
    @Autowired
    private LiveLotStore store;
    @Autowired
    private MeterRegistry metrics;
    @Autowired
    private ApplicationEventPublisher publisher;
    @Autowired
    private TransactionTemplate transaction;

    private String seller;
    private String anna;
    private long annaId;

    @BeforeEach
    void newUsers() throws Exception {
        seller = sellerToken(uniqueEmail());
        String email = uniqueEmail();
        anna = accessToken(register(email));
        annaId = userId(email);
    }

    @AfterEach
    void walletsMatchLots() {
        assertWalletsConsistent();
    }

    @Test
    void paidCarsAreCountedInEuros() throws Exception {
        long cars = sales().count();
        double euros = sales().totalAmount();
        long lot = closedLot("2500");

        pay(anna, lot).andExpect(status().isOk());
        pay(anna, lot).andExpect(status().isConflict());

        assertThat(sales().count()).isEqualTo(cars + 1);
        assertThat(sales().totalAmount()).isEqualTo(euros + 2500);
    }

    @Test
    void canceledPaymentIsNotCounted() {
        long cars = sales().count();
        LotPaid paid = new LotPaid(DamageType.FRONT_END, new BigDecimal("900"));

        transaction.executeWithoutResult(status -> {
            publisher.publishEvent(paid);
            status.setRollbackOnly();
        });
        assertThat(sales().count()).isEqualTo(cars);

        transaction.executeWithoutResult(status -> publisher.publishEvent(paid));
        assertThat(sales().count()).isEqualTo(cars + 1);
    }

    private DistributionSummary sales() {
        return metrics.summary("zerotick.sales", "damage", "FRONT_END");
    }

    @Test
    void winnerPays() throws Exception {
        long lot = closedLot("2500");

        pay(anna, lot)
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.id").value(lot))
            .andExpect(jsonPath("$.status").value("PAID"))
            .andExpect(jsonPath("$.currentBid").value(2500.0));

        mockMvc.perform(as(anna, get("/api/me/wallet")))
            .andExpect(jsonPath("$.deposit").value(2000.0))
            .andExpect(jsonPath("$.reserved").value(0.0))
            .andExpect(jsonPath("$.available").value(20000.0));
        assertThat(ledger(lot)).containsExactly("RESERVE 2500.00", "CAPTURE 2500.00");
        mockMvc.perform(get("/api/lots/{id}", lot)).andExpect(jsonPath("$.status").value("PAID"));
        assertError(pay(anna, lot), 409, "INVALID_LOT_STATUS");
    }

    @Test
    void approvedLotCanBePaid() throws Exception {
        long lot = closedLot("2000");
        assertError(pay(anna, lot), 409, "INVALID_LOT_STATUS");

        mockMvc.perform(as(seller, post("/api/seller/lots/{id}/approve", lot))).andExpect(status().isOk());

        pay(anna, lot).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("PAID"));
    }

    @Test
    void onlyWinnerPays() throws Exception {
        long lot = closedLot("2500");
        String boris = accessToken(register(uniqueEmail()));

        assertError(pay(boris, lot), 404, "LOT_NOT_FOUND");
        assertError(pay(anna, 999_999), 404, "LOT_NOT_FOUND");
        assertError(pay(seller, lot), 403, "FORBIDDEN");
        assertError(mockMvc.perform(post("/api/lots/{id}/pay", lot)), 401, "UNAUTHENTICATED");

        assertThat(ledger(lot)).containsExactly("RESERVE 2500.00");
    }

    @Test
    void liveLotCannotBePaid() throws Exception {
        LiveLot live = bid("2500");

        assertError(pay(anna, live.id()), 409, "INVALID_LOT_STATUS");

        assertThat(ledger(live.id())).containsExactly("RESERVE 2500.00");
    }

    @Test
    void lotWithoutBidsHasNoWinner() throws Exception {
        long lot = listLot(seller, "500", "null");

        assertError(pay(anna, lot), 404, "LOT_NOT_FOUND");
    }

    @Test
    void doubleClickPaysOnce() throws Exception {
        long lot = closedLot("2500");
        closedLot("5000");
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Integer>> clicks = new ArrayList<>();

        try (ExecutorService pool = Executors.newFixedThreadPool(8)) {
            for (int i = 0; i < 8; i++) {
                clicks.add(pool.submit(() -> {
                    start.await();
                    return pay(anna, lot).andReturn().getResponse().getStatus();
                }));
            }
            start.countDown();
        }

        List<Integer> statuses = new ArrayList<>();
        for (Future<Integer> click : clicks) {
            statuses.add(click.get(10, TimeUnit.SECONDS));
        }
        assertThat(statuses).containsOnly(200, 409).containsOnlyOnce(200);
        assertThat(ledger(lot)).containsExactly("RESERVE 2500.00", "CAPTURE 2500.00");
    }

    private long closedLot(String amount) throws Exception {
        LiveLot led = bid(amount);
        store.close(led, Instant.now());
        return led.id();
    }

    private LiveLot bid(String amount) throws Exception {
        Instant closesAt = Instant.now().plusSeconds(20);
        LiveLot opened = store.openNext(scheduleLane(listLot(seller, "500", "2500")), closesAt).orElseThrow();
        return store.placeBid(opened, annaId, new BigDecimal(amount), closesAt);
    }

    private ResultActions pay(String token, long lot) throws Exception {
        return mockMvc.perform(as(token, post("/api/lots/{id}/pay", lot)));
    }

    private List<String> ledger(long lot) {
        return jdbc.queryForList("select type || ' ' || amount from wallet_ledger where lot_id = ? order by id", String.class, lot);
    }

    private static void assertError(ResultActions result, int status, String code) throws Exception {
        result.andExpect(status().is(status)).andExpect(jsonPath("$.code").value(code));
    }
}
