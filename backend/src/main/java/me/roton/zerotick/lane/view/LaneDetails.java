package me.roton.zerotick.lane.view;

import me.roton.zerotick.lane.Lane;
import me.roton.zerotick.lane.LaneStatus;
import me.roton.zerotick.lot.Lot;
import me.roton.zerotick.lot.catalog.LotCard;
import me.roton.zerotick.yard.view.YardResponse;

import java.time.Instant;
import java.util.List;

public record LaneDetails(
    Long id, String name, LaneStatus status, Instant startsAt, YardResponse yard,
    Long currentLotId, List<LotCard> lots
) {
    public static LaneDetails from(Lane lane, List<Lot> lots) {
        return new LaneDetails(
            lane.getId(),
            lane.getName(),
            lane.getStatus(),
            lane.getStartsAt(),
            YardResponse.from(lane.getYard()),
            lane.getCurrentLotId(),
            lots.stream().map(LotCard::from).toList()
        );
    }
}
