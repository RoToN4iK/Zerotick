package me.roton.zerotick.bidding;

import me.roton.zerotick.bidding.maxbid.MaxBid;
import me.roton.zerotick.bidding.maxbid.MaxBidRepository;
import me.roton.zerotick.bidding.maxbid.MaxBidStatus;
import me.roton.zerotick.bidding.proxy.*;
import me.roton.zerotick.common.error.ApiException;
import me.roton.zerotick.common.error.ErrorCode;
import me.roton.zerotick.lot.Lot;
import me.roton.zerotick.wallet.WalletService;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class BidProcessor {
    private final MaxBidRepository maxBids;
    private final BidRepository bids;
    private final BidSteps steps;
    private final ProxyResolver resolver;
    private final WalletService walletService;

    public BidProcessor(
        MaxBidRepository maxBids, BidRepository bids, BidSteps steps, ProxyResolver resolver, WalletService walletService
    ) {
        this.maxBids = maxBids;
        this.bids = bids;
        this.steps = steps;
        this.resolver = resolver;
        this.walletService = walletService;
    }

    public MaxBid setMax(Lot lot, Long bidderId, BigDecimal maxAmount) {
        List<MaxBid> active = active(lot);
        Map<Long, BigDecimal> available = lockAvailable(lot, active, bidderId);
        checkMax(lot, bidderId, maxAmount, available.get(bidderId));

        for (MaxBid old : active) {
            if (old.getBidderId().equals(bidderId)) {
                old.finish(MaxBidStatus.CANCELED);
            }
        }
        maxBids.flush();

        MaxBid created = maxBids.save(new MaxBid(lot.getId(), bidderId, maxAmount));
        resolve(lot, state(lot, lot.getCurrentBid(), lot.getLeaderId()), active(lot), available);

        return created;
    }

    public void release(Lot lot) {
        if (lot.getLeaderId() != null) {
            walletService.release(lot.getLeaderId(), lot.getId(), lot.getCurrentBid());
        }

        cancelAll(lot);
    }

    public void placeBid(Lot lot, Long bidderId, BigDecimal amount) {
        List<MaxBid> active = active(lot);
        Map<Long, BigDecimal> available = lockAvailable(lot, active, bidderId);

        if (amount.compareTo(available.get(bidderId)) > 0) {
            throw conflict(ErrorCode.INSUFFICIENT_BUYING_POWER, "Insufficient buying power");
        }

        bids.save(new Bid(lot.getId(), bidderId, amount, BidSource.MANUAL));

        resolve(lot, state(lot, amount, bidderId), active, available);
    }

    public void cancelAll(Lot lot) {
        active(lot).forEach(it -> it.finish(MaxBidStatus.CANCELED));
    }

    public void cancelMax(Lot lot, Long bidderId) {
        for (MaxBid bid : active(lot)) {
            if (bid.getBidderId().equals(bidderId)) {
                bid.finish(MaxBidStatus.CANCELED);
                return;
            }
        }
        throw new ApiException(HttpStatus.NOT_FOUND, ErrorCode.MAX_BID_NOT_FOUND, "Max bid is not found");
    }

    private void checkMax(Lot lot, Long bidderId, BigDecimal maxAmount, BigDecimal available) {
        if (lot.getVehicle().getSellerId().equals(bidderId)) {
            throw conflict(ErrorCode.OWN_LOT, "Its your own lot");
        }

        BigDecimal minimum;
        if (bidderId.equals(lot.getLeaderId())) {
            minimum = lot.getCurrentBid();
        } else {
            minimum = steps.minimumNext(lot.getStartingBid(), lot.getCurrentBid());
        }

        if (maxAmount.compareTo(minimum) < 0) {
            throw conflict(ErrorCode.BID_TOO_LOW, "Minimum is " + minimum);
        }

        if (maxAmount.compareTo(available) > 0) {
            throw conflict(ErrorCode.INSUFFICIENT_BUYING_POWER, "Insufficient buying power");
        }
    }

    private void moveMoney(Lot lot, Resolution result) {
        if (result.leaderId().equals(lot.getLeaderId())) {
            BigDecimal more = result.currentBid().subtract(lot.getCurrentBid());
            if (more.signum() > 0) {
                walletService.reserve(lot.getLeaderId(), lot.getId(), more);
            }
            return;
        }

        if (lot.getLeaderId() != null) {
            walletService.release(lot.getLeaderId(), lot.getId(), lot.getCurrentBid());
        }

        walletService.reserve(result.leaderId(), lot.getId(), result.currentBid());
    }

    private void resolve(Lot lot, AuctionState state, List<MaxBid> active, Map<Long, BigDecimal> available) {
        List<ProxyBid> proxies = active.stream()
            .map(max -> new ProxyBid(max.getBidderId(), max.getMaxAmount(), available.get(max.getBidderId())))
            .toList();

        Resolution result = resolver.resolve(state, proxies);

        if (result.leaderId() != null) {
            moveMoney(lot, result);
            lot.acceptBid(result.leaderId(), result.currentBid(), lot.getClosesAt());
        }

        for (AutoBid bid : result.bids()) {
            bids.save(new Bid(lot.getId(), bid.bidderId(), bid.amount(), BidSource.PROXY));
        }

        for (MaxBid max : active) {
            if (result.outbid().contains(max.getBidderId())) {
                max.finish(MaxBidStatus.OUTBID);
            }
            if (result.exhausted().contains(max.getBidderId())) {
                max.finish(MaxBidStatus.EXHAUSTED);
            }
        }
    }

    private List<MaxBid> active(Lot lot) {
        return maxBids.findByLotIdAndStatusOrderById(lot.getId(), MaxBidStatus.ACTIVE);
    }

    private Map<Long, BigDecimal> lockAvailable(Lot lot, List<MaxBid> active, Long bidderId) {
        Set<Long> users = new HashSet<>();
        users.add(bidderId);
        active.forEach(max -> users.add(max.getBidderId()));
        if (lot.getLeaderId() != null) {
            users.add(lot.getLeaderId());
        }

        Map<Long, BigDecimal> available = walletService.lockAvailable(users);
        if (lot.getLeaderId() != null) {
            available.merge(lot.getLeaderId(), lot.getCurrentBid(), BigDecimal::add);
        }

        return available;
    }

    private static AuctionState state(Lot lot, BigDecimal currentBid, Long leaderId) {
        return new AuctionState(lot.getStartingBid(), lot.getReservePrice(), currentBid, leaderId);
    }

    private static ApiException conflict(ErrorCode code, String detail) {
        return new ApiException(HttpStatus.CONFLICT, code, detail);
    }
}
