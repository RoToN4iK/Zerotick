package me.roton.zerotick.auth.token;

public record TokenResponse(String accessToken, long expiresIn) {}
