package me.roton.zerotick.lot.catalog;

import me.roton.zerotick.lot.Lot;
import me.roton.zerotick.lot.LotStatus;
import me.roton.zerotick.vehicle.seller.VehicleResponse;

import java.math.BigDecimal;
import java.net.URI;
import java.time.Instant;
import java.util.List;

public record LotDetails(
    Long id, LotStatus status, BigDecimal price, BigDecimal startingBid, BigDecimal currentBid,
    Boolean reserveMet, VehicleResponse vehicle, List<URI> photos, List<BidView> bids,
    Long laneId, BigDecimal nextBid, String leader, Instant closesAt, boolean lastChance, Long roundSeconds,
    Instant serverTime
) {
    public static LotDetails from(
        Lot lot, List<URI> photos, List<BidView> bids, BigDecimal nextBid,
        String leader, Long roundSeconds, Instant serverTime
    ) {
        return new LotDetails(
            lot.getId(),
            lot.getStatus(),
            lot.getPrice(),
            lot.getStartingBid(),
            lot.getCurrentBid(),
            reserveMet(lot),
            VehicleResponse.from(lot.getVehicle()),
            photos,
            bids,
            lot.getLaneId(),
            nextBid,
            leader,
            lot.getStatus() == LotStatus.LIVE ? lot.getClosesAt() : null,
            lot.isLastChance(),
            roundSeconds,
            serverTime
        );
    }

    private static Boolean reserveMet(Lot lot) {
        if (lot.getReservePrice() == null) {
            return null;
        }

        return lot.getCurrentBid() != null
            && lot.getCurrentBid().compareTo(lot.getReservePrice()) >= 0;
    }
}
