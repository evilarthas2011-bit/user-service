package com.kuleshov.userservice.security;

public record AuthenticatedUser(
        Long userId,
        String login,
        String role
) {
}