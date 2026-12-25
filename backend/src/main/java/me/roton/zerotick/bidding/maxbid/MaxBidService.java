package me.roton.zerotick.bidding.maxbid;

import me.roton.zerotick.bidding.BidProcessor;
import me.roton.zerotick.common.error.ApiException;
import me.roton.zerotick.common.error.ErrorCode;
import me.roton.zerotick.lane.runtime.LaneGateway;
import me.roton.zerotick.lot.Lot;
import me.roton.zerotick.lot.LotRepository;
import me.roton.zerotick.lot.LotStatus;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.util.Optional;

@Service
public class MaxBidService {
    private final LotRepository lots;
    private final MaxBidRepository maxBids;
    private final BidProcessor processor;
    private final LaneGateway laneGateway;
    private final TransactionTemplate transaction;

    public MaxBidService(LotRepository lots, MaxBidRepository maxBids, BidProcessor processor, LaneGateway laneGateway, TransactionTemplate transaction) {
        this.lots = lots;
        this.maxBids = maxBids;
        this.processor = processor;
        this.laneGateway = laneGateway;
        this.transaction = transaction;
    }

    MaxBidResponse set(Long lotId, Long bidderId, BigDecimal maxAmount) {
        Lot lot = transaction.execute(status -> setBeforeAuction(lotId, bidderId, maxAmount));

        if (lot.getStatus() == LotStatus.LIVE) {
            laneGateway.setMaxBid(lot.getLaneId(), lotId, bidderId, maxAmount);
        }

        return get(lotId, bidderId);
    }

    private Lot setBeforeAuction(Long lotId, Long bidderId, BigDecimal maxAmount) {
        Lot lot = findLot(lotId);

        if (lot.getStatus() == LotStatus.PRE_BIDDING) {
            processor.setMax(lot, bidderId, maxAmount);
        } else if (lot.getStatus() != LotStatus.LIVE) {
            throw new ApiException(HttpStatus.CONFLICT, ErrorCode.LOT_NOT_OPEN, "Lot not open");
        }

        return lot;
    }

    void cancel(Long lotId, Long bidderId) {
        Lot lot = transaction.execute(status -> cancelBeforeAuction(lotId, bidderId));

        if (lot.getStatus() == LotStatus.LIVE) {
            laneGateway.cancelMaxBid(lot.getLaneId(), lotId, bidderId);
        }
    }

    private Lot cancelBeforeAuction(Long lotId, Long bidderId) {
        Lot lot = findLot(lotId);

        if (lot.getStatus() != LotStatus.LIVE) {
            processor.cancelMax(lot, bidderId);
        }

        return lot;
    }

    @Transactional(readOnly = true)
    MaxBidResponse get(Long lotId, Long bidderId) {
        MaxBid mine = findMine(lotId, bidderId);

        return MaxBidResponse.from(mine, lots.findById(lotId).orElseThrow());
    }

    private Lot findLot(Long lotId) {
        Optional<Lot> lot = lots.findForUpdate(lotId);
        if (lot.isEmpty() || lot.get().getStatus() == LotStatus.DRAFT) {
            throw new ApiException(HttpStatus.NOT_FOUND, ErrorCode.LOT_NOT_FOUND, "Lot not found");
        }

        return lot.get();
    }

    private MaxBid findMine(Long lotId, Long bidderId) {
        return maxBids.findFirstByLotIdAndBidderIdOrderByIdDesc(lotId, bidderId).orElseThrow(MaxBidService::notFound);
    }

    private static ApiException notFound() {
        return new ApiException(HttpStatus.NOT_FOUND, ErrorCode.MAX_BID_NOT_FOUND, "Max bid not found");
    }
}
