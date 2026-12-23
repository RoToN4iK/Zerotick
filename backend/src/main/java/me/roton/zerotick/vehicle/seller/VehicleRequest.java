package me.roton.zerotick.vehicle.seller;

import jakarta.validation.constraints.*;
import me.roton.zerotick.vehicle.DamageType;
import me.roton.zerotick.vehicle.TitleType;

public record VehicleRequest(
    @NotBlank String vin,
    @NotBlank @Size(max = 40) String make,
    @NotBlank @Size(max = 60) String model,
    @NotNull @Min(1900) @Max(2100) Integer year,
    @Size(max = 80) String bodyType,
    @Size(max = 80) String engine,
    @Size(max = 80) String fuel,
    @Size(max = 80) String transmission,
    @Size(max = 80) String drive,
    @NotNull @PositiveOrZero Integer odometerKm,
    @NotNull DamageType primaryDamage,
    DamageType secondaryDamage,
    @NotNull TitleType titleType,
    @NotNull Boolean hasKeys,
    @NotNull Boolean runAndDrive,
    @NotNull Long yardId
) { }
