package me.roton.zerotick.auth;

public record TokenResponse(String accessToken, long expiresIn) {}
