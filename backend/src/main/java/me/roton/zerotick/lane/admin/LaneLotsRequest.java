package me.roton.zerotick.lane.admin;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.hibernate.validator.constraints.UniqueElements;

import java.util.List;

public record LaneLotsRequest(
    @NotNull @Size(max = 100) @UniqueElements List<@NotNull Long> lotIds
) { }
