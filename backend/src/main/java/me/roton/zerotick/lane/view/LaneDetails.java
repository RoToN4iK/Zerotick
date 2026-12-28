package me.roton.zerotick.lane.view;

import me.roton.zerotick.lane.LaneStatus;
import me.roton.zerotick.lot.catalog.BidView;
import me.roton.zerotick.lot.catalog.LotCard;
import me.roton.zerotick.yard.view.YardResponse;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record LaneDetails(
    Long id, String name, LaneStatus status, Instant startsAt, YardResponse yard,
    Long currentLotId, Instant closesAt, boolean lastChance, Long roundSeconds, BigDecimal nextBid, String leader,
    Boolean leading,
    Instant serverTime, List<LotCard> lots, List<BidView> bids
) {
}
