package com.kuleshov.userservice.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "jwt")
public record JwtProperties(
        String jwkSetUri,
        String secret,
        String issuer
) {
}
