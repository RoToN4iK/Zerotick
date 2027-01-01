package me.roton.zerotick.demo.bot;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;
import java.util.Set;

@ConfigurationProperties("zerotick.demo")
public record BotProperties(boolean enabled, BigDecimal deposit, Seller seller, List<Bot> bots) {
    public record Seller(BigDecimal accepts, Duration answers) {
    }

    public record Bot(String name, BigDecimal pays, Set<String> loves, BigDecimal paysForLoved, Duration thinks) { }
}
