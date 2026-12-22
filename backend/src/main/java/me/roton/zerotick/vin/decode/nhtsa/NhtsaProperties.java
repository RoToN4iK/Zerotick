package me.roton.zerotick.vin.decode.nhtsa;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("zerotick.vin")
public record NhtsaProperties(String baseUrl) { }
