package me.roton.zerotick.lane.admin;

import me.roton.zerotick.bidding.BidProcessor;
import me.roton.zerotick.common.error.ApiException;
import me.roton.zerotick.common.error.ErrorCode;
import me.roton.zerotick.lane.Lane;
import me.roton.zerotick.lane.LaneRepository;
import me.roton.zerotick.lane.LaneStatus;
import me.roton.zerotick.lot.Lot;
import me.roton.zerotick.lot.LotRepository;
import me.roton.zerotick.lot.LotStatus;
import me.roton.zerotick.yard.Yard;
import me.roton.zerotick.yard.YardService;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class AdminLaneService {
    private final LaneRepository lanes;
    private final LotRepository lots;
    private final YardService yardService;
    private final BidProcessor processor;

    public AdminLaneService(LaneRepository lanes, LotRepository lots, YardService yardService, BidProcessor processor) {
        this.lanes = lanes;
        this.lots = lots;
        this.yardService = yardService;
        this.processor = processor;
    }

    @Transactional
    public Long create(CreateLaneRequest r) {
        Yard yard = yardService.find(r.yardId());
        Lane lane = lanes.save(new Lane(yard, r.name(), r.startsAt()));

        return lane.getId();
    }

    @Transactional
    public void update(Long id, UpdateLaneRequest r) {
        Lane lane = findScheduled(id);

        lane.update(r.name(), r.startsAt());
    }

    @Transactional
    public void delete(Long id) {
        Lane lane = findScheduled(id);

        lots.findByLaneIdOrderBySequence(id).forEach(this::removeFromLane);
        lanes.delete(lane);
    }

    @Transactional
    public void setLots(Long id, List<Long> lotIds) {
        Lane lane = findScheduled(id);

        lots.findByLaneIdOrderBySequence(id).forEach(it -> {
            if (!lotIds.contains(it.getId())) {
                removeFromLane(it);
            }
        });

        Map<Long, Lot> byId = lots.findByIdIn(lotIds).stream()
            .collect(Collectors.toMap(Lot::getId, Function.identity()));

        for (int i = 0; i < lotIds.size(); i++) {
            Lot lot = byId.get(lotIds.get(i));

            if (lot == null) {
                throw new ApiException(HttpStatus.NOT_FOUND, ErrorCode.LOT_NOT_FOUND, "Lot not found");
            }

            if (!lot.getVehicle().getYard().getId().equals(lane.getYard().getId())) {
                throw new ApiException(HttpStatus.CONFLICT, ErrorCode.LOT_IN_OTHER_YARD, "Lot in other yard");
            }

            lot.putInLane(id, i + 1);
        }
    }

    private Lane findScheduled(Long id) {
        Optional<Lane> lane = lanes.findForUpdate(id);
        if (lane.isEmpty()) {
            throw new ApiException(HttpStatus.NOT_FOUND, ErrorCode.LANE_NOT_FOUND, "Lane not found");
        }

        if (lane.get().getStatus() != LaneStatus.SCHEDULED) {
            throw new ApiException(HttpStatus.CONFLICT, ErrorCode.INVALID_LANE_STATUS, "Invalid lane status");
        }

        return lane.get();
    }

    private void removeFromLane(Lot lot) {
        processor.release(lot);
        lot.moveTo(LotStatus.LISTED);
    }
}
