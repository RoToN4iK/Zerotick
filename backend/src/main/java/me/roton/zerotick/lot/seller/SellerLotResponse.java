package me.roton.zerotick.lot.seller;

import me.roton.zerotick.lot.Lot;
import me.roton.zerotick.lot.LotStatus;
import me.roton.zerotick.vehicle.seller.VehicleResponse;

import java.math.BigDecimal;
import java.time.Instant;

public record SellerLotResponse(
    Long id, LotStatus status, BigDecimal startingBid, BigDecimal reservePrice,
    BigDecimal currentBid, BigDecimal price, VehicleResponse vehicle, Instant approvalDeadline, Instant createdAt
) {
    public static SellerLotResponse from(Lot lot) {
        return new SellerLotResponse(
            lot.getId(),
            lot.getStatus(),
            lot.getStartingBid(),
            lot.getReservePrice(),
            lot.getCurrentBid(),
            lot.getPrice(),
            VehicleResponse.from(lot.getVehicle()),
            lot.getApprovalDeadline(),
            lot.getCreatedAt()
        );
    }
}
