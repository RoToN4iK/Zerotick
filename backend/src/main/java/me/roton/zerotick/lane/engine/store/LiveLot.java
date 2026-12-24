package me.roton.zerotick.lane.engine.store;

import me.roton.zerotick.lot.Lot;

import java.math.BigDecimal;
import java.time.Instant;

public record LiveLot(
    long id, long sellerId, BigDecimal startingBid, BigDecimal reservePrice,
    BigDecimal currentBid, Long leaderId, Instant closesAt, long version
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
            lot.getVersion()
        );
    }
}
