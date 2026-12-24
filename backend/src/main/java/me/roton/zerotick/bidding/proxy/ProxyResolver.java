package me.roton.zerotick.bidding.proxy;

import me.roton.zerotick.bidding.BidSteps;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.*;
import java.util.stream.Collectors;

@Component
public class ProxyResolver {
    private final BidSteps steps;

    public ProxyResolver(BidSteps steps) {
        this.steps = steps;
    }

    public Resolution resolve(AuctionState state, List<ProxyBid> proxies) {
        List<Contender> contenders = contenders(state, proxies);
        if (contenders.isEmpty()) {
            Set<Long> everyone = proxies.stream().map(ProxyBid::bidderId).collect(Collectors.toSet());
            return new Resolution(null, null, List.of(), Set.of(), everyone);
        }

        Contender winner = contenders.getFirst();
        Contender second = contenders.size() > 1 ? contenders.get(1) : null;
        BigDecimal price = raiseToReserve(state, winner, price(state, winner, second));

        Set<Long> outbid = new HashSet<>();
        Set<Long> exhausted = new HashSet<>();

        for (ProxyBid proxy : proxies) {
            if (proxy.bidderId() == winner.bidderId) continue;
            if (proxy.maxAmount().compareTo(price) > 0) {
                exhausted.add(proxy.bidderId());
                continue;
            }

            outbid.add(proxy.bidderId());
        }

        return new Resolution(price, winner.bidderId(), history(state, winner, second, price), outbid, exhausted);
    }

    private static List<Contender> contenders(AuctionState state, List<ProxyBid> proxies) {
        BigDecimal floor = state.currentBid() != null ? state.currentBid() : state.startingBid();
        List<Contender> contenders = new ArrayList<>();

        for (ProxyBid proxy : proxies) {
            if (proxy.ceiling().compareTo(floor) >= 0) {
                contenders.add(new Contender(proxy.bidderId(), proxy.ceiling()));
            }
        }
        if (state.leaderId() != null && contenders.stream().noneMatch(c -> c.bidderId() == state.leaderId())) {
            contenders.add(new Contender(state.leaderId(), state.currentBid()));
        }

        contenders.sort(Comparator.comparing(Contender::ceiling).reversed());
        return contenders;
    }

    private static BigDecimal raiseToReserve(AuctionState state, Contender winner, BigDecimal price) {
        BigDecimal reserve = state.reservePrice();

        if (reserve == null) {
            return price;
        }

        if (price.compareTo(reserve) > 0) {
            return price;
        }

        if (winner.ceiling.compareTo(reserve) < 0) {
            return price;
        }

        return reserve;
    }

    private static List<AutoBid> history(AuctionState state, Contender winner, Contender second, BigDecimal price) {
        List<AutoBid> bids = new ArrayList<>();
        BigDecimal current = state.currentBid();

        boolean secondRaised = second != null && (current == null || second.ceiling().compareTo(current) > 0);
        boolean leaderChanged = !Objects.equals(state.leaderId(), winner.bidderId());
        boolean priceChanged = current == null || price.compareTo(current) != 0;

        if (secondRaised) {
            bids.add(new AutoBid(second.bidderId(), second.ceiling()));
        }

        if (leaderChanged || priceChanged) {
            bids.add(new AutoBid(winner.bidderId(), price));
        }

        return bids;
    }

    private BigDecimal price(AuctionState state, Contender winner, Contender second) {
        if (second == null) {
            return state.currentBid() == null ? state.startingBid() : state.currentBid();
        }

        return steps.minimumNext(state.startingBid(), second.ceiling()).min(winner.ceiling());
    }

    private record Contender(long bidderId, BigDecimal ceiling) {
    }
}
