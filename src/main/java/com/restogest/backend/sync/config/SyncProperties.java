package com.restogest.backend.sync.config;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("restogest.sync")
public record SyncProperties(
    boolean enabled,
    String sourceInstanceId,
    String targetUrl,
    String token,
    int batchSize,
    long pollIntervalMs,
    Duration lockDuration,
    Duration initialBackoff,
    Duration maxBackoff,
    int maxAttempts,
    Duration connectTimeout,
    Duration readTimeout,
    boolean allowInsecureHttp
) {
    public SyncProperties {
        sourceInstanceId = defaultText(sourceInstanceId, "restaurant-local");
        batchSize = batchSize <= 0 ? 50 : Math.min(batchSize, 500);
        pollIntervalMs = pollIntervalMs <= 0 ? 5_000 : pollIntervalMs;
        lockDuration = defaultDuration(lockDuration, Duration.ofMinutes(2));
        initialBackoff = defaultDuration(initialBackoff, Duration.ofSeconds(10));
        maxBackoff = defaultDuration(maxBackoff, Duration.ofMinutes(30));
        maxAttempts = maxAttempts <= 0 ? 12 : maxAttempts;
        connectTimeout = defaultDuration(connectTimeout, Duration.ofSeconds(5));
        readTimeout = defaultDuration(readTimeout, Duration.ofSeconds(20));
    }

    private static String defaultText(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value.trim();
    }

    private static Duration defaultDuration(Duration value, Duration fallback) {
        return value == null || value.isNegative() || value.isZero() ? fallback : value;
    }
}
