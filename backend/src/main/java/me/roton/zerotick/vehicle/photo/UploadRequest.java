package me.roton.zerotick.vehicle.photo;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;

public record UploadRequest(
    @NotNull @Pattern(regexp = "image/(jpeg|webp)") String contentType,
    @NotNull @Positive @Max(5 * 1024 * 1024) Long size
) {
}
