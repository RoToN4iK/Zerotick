package me.roton.zerotick.bidding.maxbid;

import me.roton.zerotick.lot.Lot;

import java.math.BigDecimal;

public record MaxBidResponse(Long lotId, BigDecimal maxAmount, MaxBidStatus status, BigDecimal currentBid,
                             boolean leading) {
    public static MaxBidResponse from(MaxBid maxBid, Lot lot) {
        return new MaxBidResponse(
            lot.getId(),
            maxBid.getMaxAmount(),
            maxBid.getStatus(),
            lot.getCurrentBid(),
            maxBid.getBidderId().equals(lot.getLeaderId())
        );
    }
}
