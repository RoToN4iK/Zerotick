package me.roton.zerotick.lot.approval;

import me.roton.zerotick.bidding.BidProcessor;
import me.roton.zerotick.common.error.ApiException;
import me.roton.zerotick.common.error.ErrorCode;
import me.roton.zerotick.lot.Lot;
import me.roton.zerotick.lot.LotRepository;
import me.roton.zerotick.lot.LotStatus;
import me.roton.zerotick.lot.seller.SellerLotResponse;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.Optional;

@Service
public class ApprovalService {
    private final LotRepository lots;
    private final BidProcessor processor;
    private final Clock clock;

    public ApprovalService(LotRepository lots, BidProcessor processor, Clock clock) {
        this.lots = lots;
        this.processor = processor;
        this.clock = clock;
    }

    @Transactional
    public SellerLotResponse approve(Long sellerId, Long lotId) {
        Lot lot = findOwn(sellerId, lotId);
        lot.approve(clock.instant());

        return SellerLotResponse.from(lot);
    }

    @Transactional
    public SellerLotResponse reject(Long sellerId, Long lotId) {
        Lot lot = findOwn(sellerId, lotId);
        lot.reject();

        processor.release(lot);
        return SellerLotResponse.from(lot);
    }

    @Transactional
    public void expire(Long lotId) {
        Lot lot = lots.findForUpdate(lotId).orElseThrow();

        if (lot.getStatus() != LotStatus.ON_APPROVAL) {
            return;
        }

        lot.reject();
        processor.release(lot);
    }

    private Lot findOwn(Long sellerId, Long lotId) {
        Optional<Lot> lot = lots.findForUpdate(lotId);

        if (lot.isEmpty() || !lot.get().getVehicle().getSellerId().equals(sellerId)) {
            throw new ApiException(HttpStatus.NOT_FOUND, ErrorCode.LOT_NOT_FOUND, "Lot not found");
        }

        return lot.get();
    }
}
