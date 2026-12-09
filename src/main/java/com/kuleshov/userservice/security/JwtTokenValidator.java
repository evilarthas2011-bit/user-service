package com.kuleshov.userservice.security;

import com.kuleshov.userservice.config.JwtProperties;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;

@Component
public class JwtTokenValidator {

    private final SecretKey key;

    public JwtTokenValidator(JwtProperties properties) {
        this.key = Keys.hmacShaKeyFor(Decoders.BASE64.decode(properties.secret()));
    }

    public AuthenticatedUser validate(String token) {
        Claims claims = Jwts.parser()
                .verifyWith(key)
                .build()
                .parseSignedClaims(token)
                .getPayload();

        String type = claims.get("type", String.class);
        if (!"ACCESS".equals(type)) {
            throw new IllegalArgumentException("Only ACCESS tokens are accepted");
        }

        return new AuthenticatedUser(
                Long.valueOf(claims.getSubject()),
                claims.get("login", String.class),
                claims.get("role", String.class)
        );
    }
}