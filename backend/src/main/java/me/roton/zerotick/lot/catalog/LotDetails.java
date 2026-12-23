package me.roton.zerotick.lot.catalog;

import me.roton.zerotick.lot.Lot;
import me.roton.zerotick.lot.LotStatus;
import me.roton.zerotick.vehicle.seller.VehicleResponse;

import java.math.BigDecimal;

public record LotDetails(
    Long id, LotStatus status, BigDecimal price, BigDecimal startingBid, BigDecimal currentBid,
    Boolean reserveMet, VehicleResponse vehicle
) {
    public static LotDetails from(Lot lot) {
        return new LotDetails(
            lot.getId(),
            lot.getStatus(),
            lot.getPrice(),
            lot.getStartingBid(),
            lot.getCurrentBid(),
            reserveMet(lot),
            VehicleResponse.from(lot.getVehicle())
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
