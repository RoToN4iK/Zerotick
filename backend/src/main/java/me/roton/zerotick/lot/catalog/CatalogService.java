package me.roton.zerotick.lot.catalog;

import me.roton.zerotick.bidding.BidRepository;
import me.roton.zerotick.bidding.BidSteps;
import me.roton.zerotick.bidding.BidderAlias;
import me.roton.zerotick.common.error.ApiException;
import me.roton.zerotick.common.error.ErrorCode;
import me.roton.zerotick.lot.Lot;
import me.roton.zerotick.lot.LotRepository;
import me.roton.zerotick.lot.LotStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.util.List;
import java.util.Optional;

@Service
public class CatalogService {
    private final LotRepository lots;
    private final BidRepository bids;
    private final BidderAlias alias;
    private final BidSteps steps;
    private final Clock clock;

    public CatalogService(LotRepository lots, BidRepository bids, BidderAlias alias, BidSteps steps, Clock clock) {
        this.lots = lots;
        this.bids = bids;
        this.alias = alias;
        this.steps = steps;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public Page<Lot> search(LotFilter filter) {
        PageRequest page = PageRequest.of(filter.page(), filter.size(), filter.sort().toSort());

        return lots.findAll(LotSpecifications.matching(filter), page);
    }

    @Transactional(readOnly = true)
    public LotDetails get(Long id) {
        Optional<Lot> found = lots.findByIdAndStatusNotIn(id, LotSpecifications.HIDDEN);

        if (found.isEmpty()) {
            throw new ApiException(HttpStatus.NOT_FOUND, ErrorCode.LOT_NOT_FOUND, "Lot not found");
        }

        Lot lot = found.get();

        List<BidView> history = bids.findTop50ByLotIdOrderByIdDesc(id).stream()
            .map(bid -> new BidView(bid.getAmount(), alias.of(bid.getBidderId()), bid.getCreatedAt()))
            .toList();

        String leader = lot.getLeaderId() == null ? null : alias.of(lot.getLeaderId());

        return LotDetails.from(lot, history, nextBid(lot), leader, clock.instant());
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
