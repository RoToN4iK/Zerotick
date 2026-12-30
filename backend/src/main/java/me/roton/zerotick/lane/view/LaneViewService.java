package me.roton.zerotick.lane.view;

import me.roton.zerotick.bidding.BidSteps;
import me.roton.zerotick.bidding.BidderAlias;
import me.roton.zerotick.common.error.ApiException;
import me.roton.zerotick.common.error.ErrorCode;
import me.roton.zerotick.lane.Lane;
import me.roton.zerotick.lane.LaneRepository;
import me.roton.zerotick.lane.LaneStatus;
import me.roton.zerotick.lane.engine.LaneProperties;
import me.roton.zerotick.lot.Lot;
import me.roton.zerotick.lot.LotRepository;
import me.roton.zerotick.lot.LotStatus;
import me.roton.zerotick.lot.catalog.BidHistory;
import me.roton.zerotick.lot.catalog.BidView;
import me.roton.zerotick.lot.catalog.LotCard;
import me.roton.zerotick.vehicle.photo.PhotoService;
import me.roton.zerotick.yard.view.YardResponse;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.net.URI;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Service
public class LaneViewService {
    private final LaneRepository lanes;
    private final LotRepository lots;
    private final BidSteps steps;
    private final BidderAlias alias;
    private final BidHistory history;
    private final Clock clock;
    private final LaneProperties props;
    private final PhotoService photoService;

    public LaneViewService(LaneRepository lanes, LotRepository lots, BidSteps steps, BidderAlias alias, BidHistory history, Clock clock, LaneProperties props, PhotoService photoService) {
        this.lanes = lanes;
        this.lots = lots;
        this.steps = steps;
        this.alias = alias;
        this.history = history;
        this.clock = clock;
        this.props = props;
        this.photoService = photoService;
    }

    @Transactional(readOnly = true)
    public List<LaneSummary> list() {
        return lanes.findByStatusNotOrderByStartsAtAscIdAsc(LaneStatus.FINISHED).stream().map(LaneSummary::from).toList();
    }

    @Transactional(readOnly = true)
    public LaneDetails get(Long id, Long viewerId) {
        Optional<Lane> lane = lanes.findWithYardById(id);

        if (lane.isEmpty()) {
            throw new ApiException(HttpStatus.NOT_FOUND, ErrorCode.LANE_NOT_FOUND, "Lane not found");
        }

        return details(lane.get(), lots.findByLaneIdOrderBySequence(id), viewerId);
    }

    private LaneDetails details(Lane lane, List<Lot> queue, Long viewerId) {
        Instant closesAt = null;
        boolean lastChance = false;
        Long roundSeconds = null;
        BigDecimal nextBid = null;
        String leader = null;
        Boolean leading = null;
        List<BidView> bids = List.of();

        List<Long> vehicleIds = queue.stream().map(lot -> lot.getVehicle().getId()).toList();
        Map<Long, URI> covers = photoService.covers(vehicleIds);

        for (Lot lot : queue) {
            if (lot.getStatus() != LotStatus.LIVE) {
                continue;
            }

            closesAt = lot.getClosesAt();
            lastChance = lot.isLastChance();
            roundSeconds = props.round(lot.getLeaderId() != null, lastChance).toSeconds();
            nextBid = steps.minimumNext(lot.getStartingBid(), lot.getCurrentBid());
            leader = alias.ofNullable(lot.getLeaderId());
            leading = viewerId == null ? null : viewerId.equals(lot.getLeaderId());
            bids = history.of(lot.getId());
        }

        return new LaneDetails(
            lane.getId(), lane.getName(), lane.getStatus(), lane.getStartsAt(), YardResponse.from(lane.getYard()),
            lane.getCurrentLotId(), closesAt, lastChance, roundSeconds, nextBid, leader, leading,
            clock.instant(), queue.stream().map(lot -> LotCard.from(lot, covers.get(lot.getVehicle().getId()), alias.ofNullable(lot.getLeaderId()))).toList(), bids
        );
    }
}
