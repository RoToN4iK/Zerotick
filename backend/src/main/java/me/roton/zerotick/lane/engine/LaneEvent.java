package me.roton.zerotick.lane.engine;

import me.roton.zerotick.lane.engine.store.LiveLot;
import me.roton.zerotick.lot.LotStatus;

import java.time.Instant;

public sealed interface LaneEvent {
    long laneId();

    long seq();

    Instant serverTime();

    record LotOpened(long laneId, long seq, Instant serverTime, LiveLot lot) implements LaneEvent { }

    record BidPlaced(long laneId, long seq, Instant serverTime, LiveLot lot) implements LaneEvent { }

    record LastChance(long laneId, long seq, Instant serverTime, LiveLot lot) implements LaneEvent {
    }

    record LotClosed(long laneId, long seq, Instant serverTime, LiveLot lot, LotStatus status) implements LaneEvent { }

    record LotResumed(long laneId, long seq, Instant serverTime, LiveLot lot) implements LaneEvent { }

    record LanePaused(long laneId, long seq, Instant serverTime) implements LaneEvent { }

    record LaneFinished(long laneId, long seq, Instant serverTime) implements LaneEvent { }
}
