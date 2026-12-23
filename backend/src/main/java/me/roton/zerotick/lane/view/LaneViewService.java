package me.roton.zerotick.lane.view;

import me.roton.zerotick.common.error.ApiException;
import me.roton.zerotick.common.error.ErrorCode;
import me.roton.zerotick.lane.Lane;
import me.roton.zerotick.lane.LaneRepository;
import me.roton.zerotick.lane.LaneStatus;
import me.roton.zerotick.lot.LotRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Service
public class LaneViewService {
    private final LaneRepository lanes;
    private final LotRepository lots;

    public LaneViewService(LaneRepository lanes, LotRepository lots) {
        this.lanes = lanes;
        this.lots = lots;
    }

    @Transactional(readOnly = true)
    public List<LaneSummary> list() {
        return lanes.findByStatusNotOrderByStartsAtAscIdAsc(LaneStatus.FINISHED).stream().map(LaneSummary::from).toList();
    }

    @Transactional(readOnly = true)
    public LaneDetails get(Long id) {
        Optional<Lane> lane = lanes.findWithYardById(id);

        if (lane.isEmpty()) {
            throw new ApiException(HttpStatus.NOT_FOUND, ErrorCode.LANE_NOT_FOUND, "Lane not found");
        }

        return LaneDetails.from(lane.get(), lots.findByLaneIdOrderBySequence(id));
    }
}
