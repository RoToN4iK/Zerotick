package me.roton.zerotick.lot.catalog;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import me.roton.zerotick.lot.LotStatus;
import me.roton.zerotick.vehicle.DamageType;

import java.math.BigDecimal;

public record LotFilter(
    String make,
    String model,
    Integer yearFrom,
    Integer yearTo,
    DamageType damage,
    Long yardId,
    LotStatus status,
    BigDecimal priceFrom,
    BigDecimal priceTo,
    LotSort sort,
    @Min(0) Integer page,
    @Min(1) @Max(60) Integer size
) {
    public LotFilter {
        if (sort == null) sort = LotSort.NEWEST;
        if (page == null) page = 0;
        if (size == null) size = 24;
    }
}
