package me.roton.zerotick.bidding.maxbid;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

public record MaxBidRequest(@NotNull @DecimalMin("1") @Digits(integer = 7, fraction = 2) BigDecimal maxAmount) {
}
