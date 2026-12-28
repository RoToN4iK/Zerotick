package me.roton.zerotick.lane.engine.store;

import me.roton.zerotick.lot.LotStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;

public interface LiveLotStore {
    Optional<LiveLot> openNext(long laneId, Instant closesAt);

    LiveLot placeBid(LiveLot live, long bidderId, BigDecimal amount, Instant closesAt);

    LiveLot setMaxBid(LiveLot lot, long bidderId, BigDecimal maxAmount, Instant closesAt);

    void cancelMaxBid(LiveLot lot, long bidderId);

    LiveLot startLastChance(LiveLot live, Instant closesAt);

    LotStatus close(LiveLot live, Instant now);

    void finishLane(long laneId);

    void pauseLane(long laneId);

    Optional<LiveLot> resumeLane(long laneId, Instant closesAt);
}
