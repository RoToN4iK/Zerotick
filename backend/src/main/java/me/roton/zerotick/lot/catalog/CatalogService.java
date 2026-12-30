package me.roton.zerotick.lot.catalog;

import me.roton.zerotick.bidding.BidSteps;
import me.roton.zerotick.bidding.BidderAlias;
import me.roton.zerotick.common.error.ApiException;
import me.roton.zerotick.common.error.ErrorCode;
import me.roton.zerotick.lane.engine.LaneProperties;
import me.roton.zerotick.lot.Lot;
import me.roton.zerotick.lot.LotRepository;
import me.roton.zerotick.lot.LotStatus;
import me.roton.zerotick.vehicle.photo.PhotoService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.net.URI;
import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Service
public class CatalogService {
    private final LotRepository lots;
    private final BidHistory history;
    private final BidderAlias alias;
    private final BidSteps steps;
    private final Clock clock;
    private final LaneProperties props;
    private final PhotoService photoService;

    public CatalogService(LotRepository lots, BidHistory history, BidderAlias alias, BidSteps steps, Clock clock, LaneProperties props, PhotoService photoService) {
        this.lots = lots;
        this.history = history;
        this.alias = alias;
        this.steps = steps;
        this.clock = clock;
        this.props = props;
        this.photoService = photoService;
    }

    @Transactional(readOnly = true)
    public Page<LotCard> search(LotFilter filter) {
        PageRequest page = PageRequest.of(filter.page(), filter.size(), filter.sort().toSort());
        Page<Lot> found = lots.findAll(LotSpecifications.matching(filter), page);

        List<Long> vehicleIds = found.stream().map(lot -> lot.getVehicle().getId()).toList();
        Map<Long, URI> covers = photoService.covers(vehicleIds);

        return found.map(lot -> LotCard.from(lot, covers.get(lot.getVehicle().getId()), alias.ofNullable(lot.getLeaderId())));
    }

    @Transactional(readOnly = true)
    public LotDetails get(Long id) {
        Optional<Lot> found = lots.findByIdAndStatusNotIn(id, LotSpecifications.HIDDEN);

        if (found.isEmpty()) {
            throw new ApiException(HttpStatus.NOT_FOUND, ErrorCode.LOT_NOT_FOUND, "Lot not found");
        }

        Lot lot = found.get();
        String leader = alias.ofNullable(lot.getLeaderId());

        return LotDetails.from(
            lot,
            photoService.urls(lot.getVehicle().getId()),
            history.of(id),
            nextBid(lot),
            leader,
            roundSeconds(lot),
            clock.instant()
        );
    }

    private Long roundSeconds(Lot lot) {
        if (lot.getStatus() != LotStatus.LIVE) {
            return null;
        }

        return props.round(lot.getLeaderId() != null, lot.isLastChance()).toSeconds();
    }

    private BigDecimal nextBid(Lot lot) {
        if (lot.getStatus() != LotStatus.PRE_BIDDING && lot.getStatus() != LotStatus.LIVE) {
            return null;
        }

        return steps.minimumNext(lot.getStartingBid(), lot.getCurrentBid());
    }

    @Transactional(readOnly = true)
    public List<String> makes() {
        return lots.findMakes(LotSpecifications.ACTIVE);
    }
}
