package me.roton.zerotick.auth;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

@ConfigurationProperties("zerotick.auth")
public record AuthProperties(String jwtSecret, Duration accessTtl) {
}
