package me.roton.zerotick.lot.catalog;

import me.roton.zerotick.bidding.BidRepository;
import me.roton.zerotick.bidding.BidderAlias;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class BidHistory {
    private final BidRepository bids;
    private final BidderAlias alias;

    public BidHistory(BidRepository bids, BidderAlias alias) {
        this.bids = bids;
        this.alias = alias;
    }

    public List<BidView> of(Long lotId) {
        return bids.findTop50ByLotIdOrderByIdDesc(lotId).stream()
            .map(bid -> new BidView(bid.getAmount(), alias.of(bid.getBidderId()), bid.getCreatedAt()))
            .toList();
    }
}
