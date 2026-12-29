package me.roton.zerotick.storage;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.net.URI;
import java.time.Duration;

@ConfigurationProperties("zerotick.storage")
public record StorageProperties(
    URI endpoint,
    String accessKey,
    String secretKey,
    String bucket,
    Duration uploadTtl,
    URI publicUrl
) {
}
