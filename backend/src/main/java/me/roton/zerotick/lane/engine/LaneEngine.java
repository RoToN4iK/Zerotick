package me.roton.zerotick.lane.engine;

import me.roton.zerotick.bidding.BidSteps;
import me.roton.zerotick.common.error.ApiException;
import me.roton.zerotick.common.error.ErrorCode;
import me.roton.zerotick.lane.engine.store.LiveLot;
import me.roton.zerotick.lane.engine.store.LiveLotStore;
import me.roton.zerotick.lane.engine.timer.LaneTimer;
import me.roton.zerotick.lot.LotStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.function.Consumer;

public class LaneEngine implements Runnable {
    private static final Logger log = LoggerFactory.getLogger(LaneEngine.class);
    private final long laneId;
    private final LiveLotStore store;
    private final BidSteps steps;
    private final LaneProperties props;
    private final LaneTimer timer;
    private final Clock clock;
    private final Consumer<LaneEvent> events;

    private final BlockingQueue<LaneCommand> queue = new LinkedBlockingQueue<>();

    private LiveLot current;
    private boolean paused;
    private boolean stopped;
    private long generation;
    private long seq;

    public LaneEngine(
        long laneId, LiveLotStore store, BidSteps steps, LaneProperties props,
        LaneTimer timer, Clock clock, Consumer<LaneEvent> events
    ) {
        this.laneId = laneId;
        this.store = store;
        this.steps = steps;
        this.props = props;
        this.timer = timer;
        this.clock = clock;
        this.events = events;
    }

    public void submit(LaneCommand command) {
        queue.add(command);
    }

    public int queued() {
        return queue.size();
    }

    LaneCommand poll() {
        return queue.poll();
    }

    @Override
    public void run() {
        try {
            while (!stopped) {
                handle(queue.take());
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }

        LaneCommand rest;
        while ((rest = queue.poll()) != null) {
            reject(rest, conflict(ErrorCode.LOT_NOT_LIVE, "Lane is closed"));
        }
    }

    void handle(LaneCommand command) {
        try {
            switch (command) {
                case LaneCommand.Start start -> openLot();
                case LaneCommand.TimerFired fired -> onTimer(fired);
                case LaneCommand.PlaceBid bid -> onBid(bid);
                case LaneCommand.SetMaxBid set -> onSetMaxBid(set);
                case LaneCommand.CancelMaxBid cancel -> onCancelMaxBid(cancel);
                case LaneCommand.Pause pause -> onPause(pause);
                case LaneCommand.Resume resume -> onResume(resume);
                case LaneCommand.Shutdown shutdown -> stopped = true;
                case LaneCommand.StartPaused start -> paused = true;
            }
        } catch (RuntimeException e) {
            log.error("Lane {} failed on {}", laneId, command, e);
            reject(command, e);
            current = null;
            schedule(props.retryDelay());
        }
    }

    private void schedule(Duration delay) {
        long scheduled = ++generation;
        timer.schedule(delay, () -> submit(new LaneCommand.TimerFired(scheduled)));
    }

    private void publish(LaneEvent event) {
        try {
            events.accept(event);
        } catch (RuntimeException e) {
            log.error("Lane {} failed to publish {}", laneId, event, e);
        }
    }

    private void openLot() {
        Instant closesAt = clock.instant().plus(props.openingWindow());

        Optional<LiveLot> liveLot = store.resumeLane(laneId, closesAt);

        if (liveLot.isPresent()) {
            this.current = liveLot.get();
            schedule(props.openingWindow());
            publish(new LaneEvent.LotResumed(laneId, ++seq, clock.instant(), current));

            return;
        }

        Optional<LiveLot> next = store.openNext(laneId, closesAt);

        if (next.isPresent()) {
            this.current = next.get();
            schedule(props.openingWindow());
            publish(new LaneEvent.LotOpened(laneId, ++seq, clock.instant(), current));

            return;
        }

        store.finishLane(laneId);
        this.stopped = true;
        publish(new LaneEvent.LaneFinished(laneId, ++seq, clock.instant()));
    }

    private void onTimer(LaneCommand.TimerFired fired) {
        if (fired.generation() != generation) {
            return;
        }

        if (current == null) {
            openLot();
            return;
        }

        if (current.leaderId() != null && !current.lastChance()) {
            startLastChance();
            return;
        }

        closeLot();
    }

    private void closeLot() {
        LiveLot closed = current;
        LotStatus status = store.close(closed, clock.instant());
        this.current = null;

        schedule(props.breakBetweenLots());
        publish(new LaneEvent.LotClosed(laneId, ++seq, clock.instant(), closed, status));
    }

    private void startLastChance() {
        Instant now = clock.instant();
        Instant closesAt = now.plus(props.lastChance());

        this.current = store.startLastChance(current, closesAt);
        schedule(props.lastChance());

        publish(new LaneEvent.LastChance(laneId, ++seq, now, current));
    }

    private void onBid(LaneCommand.PlaceBid bid) {
        if (bid.reply().isDone()) {
            return;
        }

        Instant now = clock.instant();

        try {
            check(bid, now);

            Instant closesAt = extend(current.closesAt(), now);
            this.current = store.placeBid(current, bid.bidderId(), bid.amount(), closesAt);

            schedule(Duration.between(now, closesAt));

            publish(new LaneEvent.BidPlaced(laneId, ++seq, now, current));
            boolean leading = current.leaderId() == bid.bidderId();
            bid.reply().complete(new BidResult(current.id(), bid.amount(), current.currentBid(), leading, current.closesAt()));
        } catch (ApiException e) {
            reject(bid, e);
        }
    }

    private void checkLive(long lotId, Instant now) {
        if (paused) {
            throw conflict(ErrorCode.LANE_PAUSED, "Lane is paused");
        }
        if (current == null || current.id() != lotId || !now.isBefore(current.closesAt())) {
            throw conflict(ErrorCode.LOT_NOT_LIVE, "Lot is not live");
        }
    }

    private void check(LaneCommand.PlaceBid bid, Instant now) {
        checkLive(bid.lotId(), now);

        if (current.sellerId() == bid.bidderId()) {
            throw conflict(ErrorCode.OWN_LOT, "Its your own lot");
        }
        if (current.leaderId() != null && current.leaderId() == bid.bidderId()) {
            throw conflict(ErrorCode.ALREADY_LEADING, "Already leading");
        }
        if (bid.amount().compareTo(steps.minimumNext(current.startingBid(), current.currentBid())) < 0) {
            throw conflict(ErrorCode.BID_TOO_LOW, "Bid too low");
        }
    }

    private void onSetMaxBid(LaneCommand.SetMaxBid set) {
        if (set.reply().isDone()) {
            return;
        }

        Instant now = clock.instant();
        try {
            checkLive(set.lotId(), now);

            LiveLot before = current;
            this.current = store.setMaxBid(before, set.bidderId(), set.maxAmount(), extend(before.closesAt(), now));

            if (!current.sameBid(before)) {
                schedule(Duration.between(now, current.closesAt()));
                publish(new LaneEvent.BidPlaced(laneId, ++seq, now, current));
            }

            set.reply().complete(null);
        } catch (ApiException e) {
            reject(set, e);
        }
    }

    private void onCancelMaxBid(LaneCommand.CancelMaxBid cancel) {
        if (cancel.reply().isDone()) {
            return;
        }

        Instant now = clock.instant();
        try {
            checkLive(cancel.lotId(), now);

            store.cancelMaxBid(current, cancel.bidderId());
            cancel.reply().complete(null);
        } catch (ApiException e) {
            reject(cancel, e);
        }
    }

    private Instant extend(Instant closesAt, Instant now) {
        Instant extended = now.plus(props.bidExtension());

        if (extended.isAfter(closesAt)) {
            return extended;
        }

        return closesAt;
    }

    private void onPause(LaneCommand.Pause pause) {
        if (this.paused) {
            reject(pause, conflict(ErrorCode.INVALID_LANE_STATUS, "Lane is already paused"));
            return;
        }

        store.pauseLane(laneId);
        this.paused = true;
        this.current = null;
        this.generation++;

        publish(new LaneEvent.LanePaused(laneId, ++seq, clock.instant()));
        pause.reply().complete(null);
    }

    private void onResume(LaneCommand.Resume resume) {
        if (!this.paused) {
            reject(resume, conflict(ErrorCode.INVALID_LANE_STATUS, "Lane is not paused"));
            return;
        }

        this.paused = false;
        openLot();
        resume.reply().complete(null);
    }

    private static void reject(LaneCommand command, RuntimeException e) {
        switch (command) {
            case LaneCommand.PlaceBid bid -> bid.reply().completeExceptionally(e);
            case LaneCommand.SetMaxBid set -> set.reply().completeExceptionally(e);
            case LaneCommand.CancelMaxBid cancel -> cancel.reply().completeExceptionally(e);
            case LaneCommand.Pause pause -> pause.reply().completeExceptionally(e);
            case LaneCommand.Resume resume -> resume.reply().completeExceptionally(e);
            default -> { }
        }
    }

    private static ApiException conflict(ErrorCode code, String detail) {
        return new ApiException(HttpStatus.CONFLICT, code, detail);
    }
}
