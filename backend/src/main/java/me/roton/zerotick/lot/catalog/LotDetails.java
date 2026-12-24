package me.roton.zerotick.lot.catalog;

import me.roton.zerotick.lot.Lot;
import me.roton.zerotick.lot.LotStatus;
import me.roton.zerotick.vehicle.seller.VehicleResponse;

import java.math.BigDecimal;
import java.util.List;

public record LotDetails(
    Long id, LotStatus status, BigDecimal price, BigDecimal startingBid, BigDecimal currentBid,
    Boolean reserveMet, VehicleResponse vehicle, List<BidView> bids
) {
    public static LotDetails from(Lot lot, List<BidView> bids) {
        return new LotDetails(
            lot.getId(),
            lot.getStatus(),
            lot.getPrice(),
            lot.getStartingBid(),
            lot.getCurrentBid(),
            reserveMet(lot),
            VehicleResponse.from(lot.getVehicle()),
            bids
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
