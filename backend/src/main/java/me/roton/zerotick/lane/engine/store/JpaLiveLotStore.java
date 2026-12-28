package me.roton.zerotick.lane.engine.store;

import me.roton.zerotick.bidding.BidProcessor;
import me.roton.zerotick.bidding.BiddingProperties;
import me.roton.zerotick.lane.LaneRepository;
import me.roton.zerotick.lot.Lot;
import me.roton.zerotick.lot.LotRepository;
import me.roton.zerotick.lot.LotStatus;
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
    private final BidProcessor processor;
    private final BiddingProperties props;

    public JpaLiveLotStore(LaneRepository lanes, LotRepository lots, BidProcessor processor, BiddingProperties props) {
        this.lanes = lanes;
        this.lots = lots;
        this.processor = processor;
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

        processor.placeBid(lot, bidderId, amount);
        lot.extend(closesAt);
        lots.flush();

        return LiveLot.from(lot);
    }

    @Override
    @Transactional
    public LiveLot setMaxBid(LiveLot live, long bidderId, BigDecimal maxAmount, Instant closesAt) {
        Lot lot = find(live);
        processor.setMax(lot, bidderId, maxAmount);

        if (!LiveLot.from(lot).sameBid(live)) {
            lot.extend(closesAt);
        }

        lots.flush();
        return LiveLot.from(lot);
    }

    @Override
    @Transactional
    public void cancelMaxBid(LiveLot live, long bidderId) {
        processor.cancelMax(find(live), bidderId);
    }

    @Override
    @Transactional
    public LiveLot startLastChance(LiveLot live, Instant closesAt) {
        Lot lot = find(live);
        lot.startLastChance(closesAt);

        lots.flush();
        return LiveLot.from(lot);
    }

    @Override
    @Transactional
    public LotStatus close(LiveLot live, Instant now) {
        Lot lot = find(live);

        processor.cancelAll(lot);
        lot.close(now, now.plus(props.approvalWindow()));

        return lot.getStatus();
    }

    @Override
    @Transactional
    public void finishLane(long laneId) {
        lanes.findForUpdate(laneId).orElseThrow().finish();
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
