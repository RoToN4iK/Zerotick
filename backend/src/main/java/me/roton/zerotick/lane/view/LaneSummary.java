package me.roton.zerotick.lane.view;

import me.roton.zerotick.lane.Lane;
import me.roton.zerotick.lane.LaneStatus;
import me.roton.zerotick.yard.view.YardResponse;

import java.time.Instant;

public record LaneSummary(Long id, String name, LaneStatus status, Instant startsAt, YardResponse yard) {
    public static LaneSummary from(Lane lane) {
        return new LaneSummary(
            lane.getId(), lane.getName(), lane.getStatus(), lane.getStartsAt(), YardResponse.from(lane.getYard())
        );
    }
}
