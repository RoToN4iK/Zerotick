package me.roton.zerotick.bidding.maxbid;

import me.roton.zerotick.bidding.BidProcessor;
import me.roton.zerotick.common.error.ApiException;
import me.roton.zerotick.common.error.ErrorCode;
import me.roton.zerotick.lot.Lot;
import me.roton.zerotick.lot.LotRepository;
import me.roton.zerotick.lot.LotStatus;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Optional;

@Service
public class MaxBidService {
    private final LotRepository lots;
    private final MaxBidRepository maxBids;
    private final BidProcessor processor;

    public MaxBidService(LotRepository lots, MaxBidRepository maxBids, BidProcessor processor) {
        this.lots = lots;
        this.maxBids = maxBids;
        this.processor = processor;
    }

    @Transactional
    MaxBidResponse set(Long lotId, Long bidderId, BigDecimal maxAmount) {
        Lot lot = findLot(lotId);
        if (lot.getStatus() != LotStatus.PRE_BIDDING) {
            throw new ApiException(HttpStatus.CONFLICT, ErrorCode.LOT_NOT_OPEN, "Lot is not open");
        }

        MaxBid created = processor.setMax(lot, bidderId, maxAmount);
        return MaxBidResponse.from(created, lot);
    }

    @Transactional
    void cancel(Long lotId, Long bidderId) {
        Lot lot = findLot(lotId);
        MaxBid mine = findMine(lot.getId(), bidderId);

        if (mine.getStatus() != MaxBidStatus.ACTIVE) {
            throw notFound();
        }

        mine.finish(MaxBidStatus.CANCELED);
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
