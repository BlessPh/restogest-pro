package com.restogest.backend.security;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("restogest.security")
public record SecurityProperties(String issuer, Duration accessTokenDuration, String jwtSecret) {
    public SecurityProperties {
        if (accessTokenDuration == null) accessTokenDuration = Duration.ofHours(8);
    }
}

