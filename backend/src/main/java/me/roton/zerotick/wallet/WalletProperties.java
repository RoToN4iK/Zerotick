package me.roton.zerotick.wallet;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.math.BigDecimal;
import java.util.List;

@ConfigurationProperties("zerotick.wallet")
public record WalletProperties(
    BigDecimal signupDeposit,
    BigDecimal selfDepositLimit,
    List<BigDecimal> selfDepositSteps,
    BigDecimal buyingPowerMultiplier
) {
}
