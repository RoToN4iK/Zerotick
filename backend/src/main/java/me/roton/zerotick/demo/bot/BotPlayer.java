package me.roton.zerotick.demo.bot;

import jakarta.annotation.PreDestroy;
import me.roton.zerotick.common.error.ApiException;
import me.roton.zerotick.demo.bot.BotProperties.Bot;
import me.roton.zerotick.lane.LaneRepository;
import me.roton.zerotick.lane.engine.LaneEvent;
import me.roton.zerotick.lane.engine.store.LiveLot;
import me.roton.zerotick.lane.engine.timer.LaneTimer;
import me.roton.zerotick.lane.runtime.LaneGateway;
import me.roton.zerotick.lot.LotRepository;
import me.roton.zerotick.lot.LotStatus;
import me.roton.zerotick.lot.payment.PaymentService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadLocalRandom;

@Component
@ConditionalOnBooleanProperty("zerotick.demo.enabled")
public class BotPlayer {
    private static final Logger log = LoggerFactory.getLogger(BotPlayer.class);
    private final BotAccounts accounts;
    private final BotMind mind;
    private final LaneGateway gateway;
    private final LaneRepository lanes;
    private final LotRepository lots;
    private final PaymentService paymentService;
    private final LaneTimer timer;

    private final Map<Long, Long> latest = new ConcurrentHashMap<>();
    private final ExecutorService threads = Executors.newVirtualThreadPerTaskExecutor();

    public BotPlayer(
        BotAccounts accounts, BotMind mind, LaneGateway gateway,
        LaneRepository lanes, LotRepository lots, PaymentService paymentService, LaneTimer timer
    ) {
        this.accounts = accounts;
        this.mind = mind;
        this.gateway = gateway;
        this.lanes = lanes;
        this.lots = lots;
        this.paymentService = paymentService;
        this.timer = timer;
    }

    // Runs on the lane's own thread: only plan the work here, never wait for the lane.
    @EventListener
    void onLaneEvent(LaneEvent event) {
        latest.put(event.laneId(), event.seq());

        switch (event) {
            case LaneEvent.LotOpened e -> think(e, e.lot());
            case LaneEvent.LotResumed e -> think(e, e.lot());
            case LaneEvent.BidPlaced e -> think(e, e.lot());
            case LaneEvent.LastChance e -> think(e, e.lot());
            case LaneEvent.LotClosed e -> pay(e);
            case LaneEvent.LanePaused e -> { }
            case LaneEvent.LaneFinished e -> latest.remove(e.laneId());
        }
    }

    private void think(LaneEvent event, LiveLot lot) {
        accounts.all().forEach((botId, bot) ->
            timer.schedule(pause(bot, lot), () -> inBackground(() -> bid(event, lot, botId, bot)))
        );
    }

    private void bid(LaneEvent event, LiveLot lot, long botId, Bot bot) {
        if (!Long.valueOf(event.seq()).equals(latest.get(event.laneId()))) {
            return;
        }
        if (!lanes.isBotWelcome(event.laneId(), botId)) {
            return;
        }

        String make = lots.findMake(lot.id()).orElseThrow();
        mind.nextBid(bot, botId, make, lot).ifPresent(amount -> gateway.placeBid(event.laneId(), lot.id(), botId, amount));
    }

    private void pay(LaneEvent.LotClosed event) {
        Long winnerId = event.lot().leaderId();

        if (event.status() == LotStatus.SOLD && accounts.all().containsKey(winnerId)) {
            inBackground(() -> paymentService.pay(winnerId, event.lot().id()));
        }
    }

    private void inBackground(Runnable task) {
        threads.execute(() -> {
            try {
                task.run();
            } catch (ApiException e) {
                log.debug("Bot was refused: {}", e.getMessage());
            } catch (RuntimeException e) {
                log.warn("Bot failed", e);
            }
        });
    }

    private Duration pause(Bot bot, LiveLot lot) {
        return Duration.ofMillis((long) (mind.pause(bot, lot).toMillis() * ThreadLocalRandom.current().nextDouble(0.5, 1.5)));
    }

    @PreDestroy
    void stop() {
        threads.shutdownNow();
    }
}
