package me.roton.zerotick.lane.engine.store;

import me.roton.zerotick.lot.Lot;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;

public record LiveLot(
    long id, long sellerId, BigDecimal startingBid, BigDecimal reservePrice,
    BigDecimal currentBid, Long leaderId, Instant closesAt, boolean lastChance, long version
) {
    public static LiveLot from(Lot lot) {
        return new LiveLot(
            lot.getId(),
            lot.getVehicle().getSellerId(),
            lot.getStartingBid(),
            lot.getReservePrice(),
            lot.getCurrentBid(),
            lot.getLeaderId(),
            lot.getClosesAt(),
            lot.isLastChance(),
            lot.getVersion()
        );
    }

    public boolean sameBid(LiveLot other) {
        if (currentBid == null || other.currentBid == null) {
            return currentBid == other.currentBid;
        }
        return Objects.equals(leaderId, other.leaderId) && currentBid.compareTo(other.currentBid) == 0;
    }
}
