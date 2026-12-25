package me.roton.zerotick.lane.engine;

import java.math.BigDecimal;
import java.util.concurrent.CompletableFuture;

public sealed interface LaneCommand {
    record Start() implements LaneCommand { }

    record PlaceBid(long lotId, long bidderId, BigDecimal amount, CompletableFuture<BidResult> reply) implements LaneCommand { }

    record SetMaxBid(long lotId, long bidderId, BigDecimal maxAmount,
                     CompletableFuture<Void> reply) implements LaneCommand {
    }

    record CancelMaxBid(long lotId, long bidderId, CompletableFuture<Void> reply) implements LaneCommand {
    }

    record TimerFired(long generation) implements LaneCommand { }

    record Pause(CompletableFuture<Void> reply) implements LaneCommand { }

    record Resume(CompletableFuture<Void> reply) implements LaneCommand { }

    record Shutdown() implements LaneCommand { }

    record StartPaused() implements LaneCommand {
    }
}
