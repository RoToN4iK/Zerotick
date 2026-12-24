package me.roton.zerotick.lane.bid;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

public record BidRequest(
    @NotNull @DecimalMin("1") @Digits(integer = 7, fraction = 2) BigDecimal amount
) {
}
