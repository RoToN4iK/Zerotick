package me.roton.zerotick.demo.start;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.Set;

public record DemoRequest(
    @Min(1) @Max(3) int lanes,
    @Min(1) @Max(5) int cars,
    @NotEmpty Set<@NotNull String> bots
) {
}
