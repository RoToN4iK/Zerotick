package me.roton.zerotick.wallet.deposit;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;

public record DepositRequest(
    @NotNull @Positive @Digits(integer = 7, fraction = 2) BigDecimal amount
) { }
