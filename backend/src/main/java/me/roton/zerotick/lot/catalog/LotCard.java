package me.roton.zerotick.lot.catalog;

import me.roton.zerotick.lot.Lot;
import me.roton.zerotick.lot.LotStatus;
import me.roton.zerotick.vehicle.DamageType;
import me.roton.zerotick.vehicle.Vehicle;
import me.roton.zerotick.yard.view.YardResponse;

import java.math.BigDecimal;
import java.net.URI;

public record LotCard(
    Long id, LotStatus status, BigDecimal price, String make, String model, Integer year,
    DamageType primaryDamage, Integer odometerKm, YardResponse yard, URI cover, String leader
) {
    public static LotCard from(Lot lot, URI cover, String leader) {
        Vehicle v = lot.getVehicle();

        return new LotCard(
            lot.getId(),
            lot.getStatus(),
            lot.getPrice(),
            v.getMake(),
            v.getModel(),
            v.getYear(),
            v.getPrimaryDamage(),
            v.getOdometerKm(),
            YardResponse.from(v.getYard()),
            cover,
            leader
        );
    }
}
