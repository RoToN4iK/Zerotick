package me.roton.zerotick.demo.bot;

import me.roton.zerotick.demo.bot.BotProperties.Bot;
import me.roton.zerotick.demo.bot.BotProperties.Seller;
import me.roton.zerotick.lane.engine.LaneEvent;
import me.roton.zerotick.lane.engine.store.LiveLot;
import me.roton.zerotick.lot.LotStatus;
import me.roton.zerotick.lot.approval.ApprovalService;
import me.roton.zerotick.lot.payment.PaymentService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class BotSellerTest {
    private static final long LOT = 2;
    private static final long SELLER = 3;
    private static final long BOT = 7;
    private static final long PERSON = 9;

    private final BotAccounts accounts = mock(BotAccounts.class);
    private final ApprovalService approvals = mock(ApprovalService.class);
    private final PaymentService payments = mock(PaymentService.class);
    private final List<Duration> pauses = new ArrayList<>();
    private final BotSeller seller = new BotSeller(
        new BotProperties(true, BigDecimal.TEN, new Seller(new BigDecimal("0.8"), Duration.ofSeconds(5)), List.of()),
        accounts, approvals, payments, (pause, task) -> {
        pauses.add(pause);
        task.run();
    }
    );

    @BeforeEach
    void oneBot() {
        when(accounts.all()).thenReturn(Map.of(BOT, new Bot("Nina", BigDecimal.ONE, Set.of(), BigDecimal.ONE, Duration.ZERO)));
    }

    @Test
    void acceptsGoodPriceAndBotPays() {
        seller.onLotClosed(closed("800", BOT, LotStatus.ON_APPROVAL));

        verify(payments, timeout(1000)).pay(BOT, LOT);
        verify(approvals).approve(SELLER, LOT);
        assertThat(pauses).containsExactly(Duration.ofSeconds(5));
    }

    @Test
    void personPaysForThemselves() {
        seller.onLotClosed(closed("800", PERSON, LotStatus.ON_APPROVAL));

        verify(approvals, timeout(1000)).approve(SELLER, LOT);
        verify(payments, after(200).never()).pay(any(), any());
    }

    @Test
    void rejectsLowPrice() {
        seller.onLotClosed(closed("799.99", BOT, LotStatus.ON_APPROVAL));

        verify(approvals, timeout(1000)).reject(SELLER, LOT);
        verify(payments, after(200).never()).pay(any(), any());
    }

    @Test
    void hasNothingToAnswerWhenLotIsSold() {
        seller.onLotClosed(closed("1000", BOT, LotStatus.SOLD));
        seller.onLotClosed(closed(null, null, LotStatus.NOT_SOLD));

        assertThat(pauses).isEmpty();
    }

    private static LaneEvent.LotClosed closed(String currentBid, Long leaderId, LotStatus status) {
        LiveLot lot = new LiveLot(
            LOT, SELLER, new BigDecimal("500"), new BigDecimal("1000"),
            currentBid == null ? null : new BigDecimal(currentBid), leaderId, Instant.EPOCH, false, 0
        );
        return new LaneEvent.LotClosed(1, 1, Instant.EPOCH, lot, status);
    }
}
