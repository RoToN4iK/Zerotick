package me.roton.zerotick.user.admin;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("zerotick.admin")
public record AdminProperties(String email, String password) {}
