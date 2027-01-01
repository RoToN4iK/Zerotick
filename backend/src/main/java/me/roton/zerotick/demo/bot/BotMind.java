package me.roton.zerotick.demo.bot;

import me.roton.zerotick.bidding.BidSteps;
import me.roton.zerotick.lane.engine.store.LiveLot;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.Optional;

@Component
public class BotMind {
    private static final double EAGER = 0.15;
    private static final double DOUBTFUL = 1.6;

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

    // Everybody jumps on a cheap car, and thinks twice once the price gets close to the real one
    public Duration pause(BotProperties.Bot bot, LiveLot lot) {
        double progress = progress(lot);
        double factor = EAGER + (DOUBTFUL - EAGER) * progress * progress;

        return Duration.ofMillis(Math.round(bot.thinks().toMillis() * factor));
    }

    private static double progress(LiveLot lot) {
        if (lot.currentBid() == null || lot.reservePrice() == null) {
            return 0;
        }

        double whole = lot.reservePrice().subtract(lot.startingBid()).doubleValue();
        double passed = lot.currentBid().subtract(lot.startingBid()).doubleValue();

        return whole <= 0 ? 1 : Math.clamp(passed / whole, 0, 1);
    }

    BigDecimal limit(BotProperties.Bot bot, String make, BigDecimal reservePrice) {
        BigDecimal share = bot.loves().contains(make) ? bot.paysForLoved() : bot.pays();

        return reservePrice.multiply(share);
    }
}
