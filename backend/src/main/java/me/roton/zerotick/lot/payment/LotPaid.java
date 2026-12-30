package me.roton.zerotick.lot.payment;

import me.roton.zerotick.vehicle.DamageType;

import java.math.BigDecimal;

public record LotPaid(DamageType damage, BigDecimal amount) {
}
