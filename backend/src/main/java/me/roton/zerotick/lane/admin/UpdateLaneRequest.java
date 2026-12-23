package me.roton.zerotick.lane.admin;

import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;

public record UpdateLaneRequest(
    @NotBlank @Size(max = 80) String name,
    @NotNull @Future Instant startsAt
) { }
