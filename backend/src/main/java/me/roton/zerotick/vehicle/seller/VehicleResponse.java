package me.roton.zerotick.vehicle.seller;

import me.roton.zerotick.vehicle.DamageType;
import me.roton.zerotick.vehicle.TitleType;
import me.roton.zerotick.vehicle.Vehicle;
import me.roton.zerotick.yard.view.YardResponse;

import java.time.Instant;

public record VehicleResponse(
    Long id, String vin, String make, String model, Integer year,
    String bodyType, String engine, String fuel, String transmission, String drive,
    Integer odometerKm, DamageType primaryDamage, DamageType secondaryDamage, TitleType titleType,
    Boolean hasKeys, Boolean runAndDrive, YardResponse yard, Instant createdAt
) {
    public static VehicleResponse from(Vehicle v) {
        return new VehicleResponse(
            v.getId(), v.getVin(), v.getMake(), v.getModel(), v.getYear(),
            v.getBodyType(), v.getEngine(), v.getFuel(), v.getTransmission(), v.getDrive(),
            v.getOdometerKm(), v.getPrimaryDamage(), v.getSecondaryDamage(), v.getTitleType(),
            v.getHasKeys(), v.getRunAndDrive(), YardResponse.from(v.getYard()), v.getCreatedAt()
        );
    }
}
