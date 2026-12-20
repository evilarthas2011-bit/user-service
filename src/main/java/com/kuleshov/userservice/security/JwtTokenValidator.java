package com.kuleshov.userservice.security;

import com.kuleshov.userservice.config.JwtProperties;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.util.Base64;

/**
 * Validates JWT locally using the Auth Service JWKS endpoint.
 * HMAC secret is kept only as a migration fallback when no JWKS URI is configured.
 */
@Component
public class JwtTokenValidator {

    private final JwtDecoder decoder;

    public JwtTokenValidator(JwtProperties properties) {
        this.decoder = createDecoder(properties);
    }

    public AuthenticatedUser validate(String token) {
        Jwt jwt = decoder.decode(token);

        if (!"ACCESS".equals(jwt.getClaimAsString("type"))) {
            throw new IllegalArgumentException("Only ACCESS tokens are accepted");
        }

        return new AuthenticatedUser(
                Long.valueOf(jwt.getSubject()),
                jwt.getClaimAsString("login"),
                jwt.getClaimAsString("role")
        );
    }

    private static JwtDecoder createDecoder(JwtProperties properties) {
        String issuer = properties.issuer();
        if (StringUtils.hasText(properties.jwkSetUri())) {
            NimbusJwtDecoder decoder = NimbusJwtDecoder.withJwkSetUri(properties.jwkSetUri()).build();
            if (StringUtils.hasText(issuer)) {
                decoder.setJwtValidator(JwtValidators.createDefaultWithIssuer(issuer));
            }
            return decoder;
        }

        if (!StringUtils.hasText(properties.secret())) {
            throw new IllegalStateException(
                    "Configure jwt.jwk-set-uri (JWK_SET_URI) or jwt.secret (JWT_SECRET)");
        }

        byte[] keyBytes = Base64.getDecoder().decode(properties.secret());
        if (keyBytes.length < 32) {
            throw new IllegalStateException("JWT secret must be at least 32 bytes after Base64 decoding");
        }
        SecretKey key = new SecretKeySpec(keyBytes, "HmacSHA256");
        return NimbusJwtDecoder.withSecretKey(key)
                .macAlgorithm(org.springframework.security.oauth2.jose.jws.MacAlgorithm.HS256)
                .build();
    }
}
