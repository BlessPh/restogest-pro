package com.restogest.backend.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("restogest.bootstrap")
public record BootstrapProperties(boolean enabled, String username, String password, String secret) {}

