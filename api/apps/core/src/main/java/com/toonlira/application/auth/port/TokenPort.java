package com.toonlira.application.auth.port;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

/**
 * Port de saída — geração e validação de tokens JWT.
 */
public interface TokenPort {
    record AccessIdentity(UUID userId, String email, String role, UUID generation) {}

    String generateAccessToken(UUID userId, String email, String role, UUID generation);

    Optional<AccessIdentity> readAccessToken(String token);

    String generateRefreshToken(UUID userId);

    UUID extractUserId(String token);

    String extractEmail(String token);

    boolean isTokenValid(String token);

    String generatePasswordResetToken(UUID userId, String email, String passwordHash);

    boolean matchesPasswordState(String token, String passwordHash);

    Duration passwordResetExpiration();

    String extractRole(String token);

    String extractType(String token);

    String extractTokenId(String token);

    LocalDateTime extractExpiration(String token);
}
