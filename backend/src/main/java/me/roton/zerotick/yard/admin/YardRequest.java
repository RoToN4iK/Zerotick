package me.roton.zerotick.yard.admin;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record YardRequest(
    @NotBlank @Size(max = 80) String name,
    @NotBlank @Size(max = 60) String city,
    @NotNull @Pattern(regexp = "[A-Z]{2}") String country
) {
}
