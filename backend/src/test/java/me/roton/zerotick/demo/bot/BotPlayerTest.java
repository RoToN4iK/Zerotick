package me.roton.zerotick.demo.bot;

import me.roton.zerotick.demo.bot.BotProperties.Bot;
import me.roton.zerotick.lane.LaneRepository;
import me.roton.zerotick.lane.engine.LaneEvent;
import me.roton.zerotick.lane.engine.store.LiveLot;
import me.roton.zerotick.lane.runtime.LaneGateway;
import me.roton.zerotick.lot.LotRepository;
import me.roton.zerotick.lot.LotStatus;
import me.roton.zerotick.lot.payment.PaymentService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.*;

class BotPlayerTest {
    private static final long LANE = 1;
    private static final long LOT = 2;
    private static final long BOT = 7;
    private static final BigDecimal AMOUNT = new BigDecimal("500");

    private final Bot nina = new Bot("Nina", BigDecimal.ONE, Set.of(), BigDecimal.ONE, Duration.ofSeconds(9));
    private final BotAccounts accounts = mock(BotAccounts.class);
    private final BotMind mind = mock(BotMind.class);
    private final LaneGateway gateway = mock(LaneGateway.class);
    private final LaneRepository lanes = mock(LaneRepository.class);
    private final LotRepository lots = mock(LotRepository.class);
    private final PaymentService payments = mock(PaymentService.class);
    private final List<Duration> pauses = new ArrayList<>();
    private final List<Runnable> thoughts = new ArrayList<>();
    private final BotPlayer player = new BotPlayer(accounts, mind, gateway, lanes, lots, payments, (pause, task) -> {
        pauses.add(pause);
        thoughts.add(task);
    });

    @BeforeEach
    void oneBot() {
        when(accounts.all()).thenReturn(Map.of(BOT, nina));
        when(lanes.isBotWelcome(LANE, BOT)).thenReturn(true);
        when(lots.findMake(LOT)).thenReturn(Optional.of("FORD"));
        when(mind.pause(any(), any())).thenReturn(Duration.ofSeconds(2));
        when(mind.nextBid(any(), anyLong(), any(), any())).thenReturn(Optional.of(AMOUNT));
    }

    @Test
    void thinksBeforeBidding() {
        player.onLaneEvent(opened(1));

        verifyNoInteractions(gateway);
        assertThat(pauses).singleElement().satisfies(pause -> assertThat(pause).isBetween(Duration.ofSeconds(1), Duration.ofSeconds(3)));

        thoughts.getFirst().run();
        verify(gateway, timeout(1000)).placeBid(LANE, LOT, BOT, AMOUNT);
    }

    @Test
    void forgetsOldThoughtWhenLaneMovedOn() {
        player.onLaneEvent(opened(1));
        player.onLaneEvent(new LaneEvent.BidPlaced(LANE, 2, Instant.EPOCH, lot(9L)));

        thoughts.get(0).run();
        verify(gateway, after(200).never()).placeBid(anyLong(), anyLong(), anyLong(), any());

        thoughts.get(1).run();
        verify(gateway, timeout(1000)).placeBid(LANE, LOT, BOT, AMOUNT);
    }

    @Test
    void staysAwayWhenNotInvited() {
        when(lanes.isBotWelcome(LANE, BOT)).thenReturn(false);
        player.onLaneEvent(opened(1));

        thoughts.getFirst().run();
        verify(gateway, after(200).never()).placeBid(anyLong(), anyLong(), anyLong(), any());
    }

    @Test
    void staysQuietOnPausedLane() {
        player.onLaneEvent(opened(1));
        player.onLaneEvent(new LaneEvent.LanePaused(LANE, 2, Instant.EPOCH));

        thoughts.getFirst().run();
        verify(gateway, after(200).never()).placeBid(anyLong(), anyLong(), anyLong(), any());
    }

    @Test
    void paysForWonLot() {
        player.onLaneEvent(closed(BOT, LotStatus.SOLD));

        verify(payments, timeout(1000)).pay(BOT, LOT);
    }

    @Test
    void doesNotPayForOthers() {
        player.onLaneEvent(closed(9L, LotStatus.SOLD));
        player.onLaneEvent(closed(BOT, LotStatus.ON_APPROVAL));
        player.onLaneEvent(closed(null, LotStatus.NOT_SOLD));

        verify(payments, after(200).never()).pay(any(), any());
    }

    private static LaneEvent opened(long seq) {
        return new LaneEvent.LotOpened(LANE, seq, Instant.EPOCH, lot(null));
    }

    private static LaneEvent closed(Long leaderId, LotStatus status) {
        return new LaneEvent.LotClosed(LANE, 1, Instant.EPOCH, lot(leaderId), status);
    }

    private static LiveLot lot(Long leaderId) {
        return new LiveLot(LOT, 3, AMOUNT, new BigDecimal("1000"), null, leaderId, Instant.EPOCH, false, 0);
    }
}
