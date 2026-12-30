package me.roton.zerotick.auth.register;

import jakarta.validation.constraints.*;

public record RegisterRequest(
    @NotBlank @Email @Size(max = 254) String email,
    @NotNull @Size(min = 8) String password,
    @NotBlank @Size(min = 2, max = 40)
    @Pattern(regexp = "[\\p{IsLatin}0-9 .'’-]+", message = "must be written in Latin letters")
    String displayName
) {}
