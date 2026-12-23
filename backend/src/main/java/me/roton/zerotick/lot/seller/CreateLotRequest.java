package me.roton.zerotick.lot.seller;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

public record CreateLotRequest(
    @NotNull Long vehicleId,
    @NotNull @DecimalMin("1") @Digits(integer = 7, fraction = 2) BigDecimal startingBid,
    @Digits(integer = 7, fraction = 2) BigDecimal reservePrice
) { }
