package me.roton.zerotick.lane.engine.store;

import me.roton.zerotick.bidding.Bid;
import me.roton.zerotick.bidding.BidRepository;
import me.roton.zerotick.bidding.BidSource;
import me.roton.zerotick.bidding.BiddingProperties;
import me.roton.zerotick.lane.LaneRepository;
import me.roton.zerotick.lot.Lot;
import me.roton.zerotick.lot.LotRepository;
import me.roton.zerotick.lot.LotStatus;
import me.roton.zerotick.wallet.WalletService;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;

@Component
public class JpaLiveLotStore implements LiveLotStore {
    private final LaneRepository lanes;
    private final LotRepository lots;
    private final BidRepository bids;
    private final WalletService walletService;
    private final BiddingProperties props;

    public JpaLiveLotStore(LaneRepository lanes, LotRepository lots, BidRepository bids, WalletService walletService, BiddingProperties props) {
        this.lanes = lanes;
        this.lots = lots;
        this.bids = bids;
        this.walletService = walletService;
        this.props = props;
    }

    @Override
    @Transactional
    public Optional<LiveLot> openNext(long laneId, Instant closesAt) {
        Optional<Lot> lot = lots.findFirstByLaneIdAndStatusOrderBySequence(laneId, LotStatus.PRE_BIDDING);
        if (lot.isEmpty()) {
            return Optional.empty();
        }

        lot.get().open(closesAt);
        lanes.findForUpdate(laneId).orElseThrow().showLot(lot.get().getId());
        lots.flush();

        return Optional.of(LiveLot.from(lot.get()));
    }

    @Override
    @Transactional
    public LiveLot placeBid(LiveLot live, long bidderId, BigDecimal amount, Instant closesAt) {
        Lot lot = find(live);
        moveMoney(live, bidderId, amount);
        lot.acceptBid(bidderId, amount, closesAt);

        bids.save(new Bid(lot.getId(), bidderId, amount, BidSource.MANUAL));
        lots.flush();

        return LiveLot.from(lot);
    }

    @Override
    @Transactional
    public LotStatus close(LiveLot live, Instant now) {
        Lot lot = find(live);

        lot.close(now, now.plus(props.approvalWindow()));

        return lot.getStatus();
    }

    @Override
    @Transactional
    public void finishLane(long laneId) {
        lanes.findForUpdate(laneId).orElseThrow().finish();
    }

    private void moveMoney(LiveLot live, long bidderId, BigDecimal amount) {
        if (live.leaderId() == null) {
            walletService.reserve(bidderId, live.id(), amount);
        } else if (live.leaderId() < bidderId) {
            walletService.release(live.leaderId(), live.id(), live.currentBid());
            walletService.reserve(bidderId, live.id(), amount);
        } else {
            walletService.reserve(bidderId, live.id(), amount);
            walletService.release(live.leaderId(), live.id(), live.currentBid());
        }
    }

    @Override
    @Transactional
    public void pauseLane(long laneId) {
        lanes.findForUpdate(laneId).orElseThrow().pause();
    }

    @Override
    @Transactional
    public Optional<LiveLot> resumeLane(long laneId, Instant closesAt) {
        lanes.findForUpdate(laneId).orElseThrow().resume();

        Optional<Lot> lot = lots.findFirstByLaneIdAndStatusOrderBySequence(laneId, LotStatus.LIVE);

        if (lot.isEmpty()) {
            return Optional.empty();
        }

        lot.get().extend(closesAt);
        lots.flush();

        return Optional.of(LiveLot.from(lot.get()));
    }

    private Lot find(LiveLot live) {
        Lot lot = lots.findById(live.id()).orElseThrow();

        if (lot.getVersion() != live.version()) {
            throw new ObjectOptimisticLockingFailureException(Lot.class, live.id());
        }

        return lot;
    }
}
