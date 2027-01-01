package me.roton.zerotick.demo.bot;

import me.roton.zerotick.bidding.BidSteps;
import me.roton.zerotick.lane.engine.store.LiveLot;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Optional;

@Component
public class BotMind {
    private final BidSteps steps;

    public BotMind(BidSteps steps) {
        this.steps = steps;
    }

    public Optional<BigDecimal> nextBid(BotProperties.Bot bot, long botId, String make, LiveLot lot) {
        if (lot.leaderId() != null && lot.leaderId() == botId) {
            return Optional.empty();
        }
        if (lot.reservePrice() == null) {
            return Optional.empty();
        }

        BigDecimal next = steps.minimumNext(lot.startingBid(), lot.currentBid());
        if (next.compareTo(limit(bot, make, lot.reservePrice())) > 0) {
            return Optional.empty();
        }

        return Optional.of(next);
    }

    BigDecimal limit(BotProperties.Bot bot, String make, BigDecimal reservePrice) {
        BigDecimal share = bot.loves().contains(make) ? bot.paysForLoved() : bot.pays();

        return reservePrice.multiply(share);
    }
}
