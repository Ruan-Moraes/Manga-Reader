package com.toonlira.application.auth.usecase;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.toonlira.application.auth.port.RefreshTokenRepositoryPort;
import com.toonlira.application.user.port.UserRepositoryPort;

import lombok.RequiredArgsConstructor;

/**
 * Caso de uso: Logout — revogação server-side da sessão.
 * <p>
 * Revoga a família inteira do refresh token apresentado (a posse do token é
 * a credencial de revogação). Idempotente: token ausente, inválido ou já
 * revogado resulta em no-op — logout nunca falha para o cliente.
 */
@Service
@Transactional
@RequiredArgsConstructor
public class LogoutUseCase {
    private final RefreshTokenRepositoryPort refreshTokenRepository;
    private final UserRepositoryPort userRepository;

    public void execute(String refreshToken) {
        if (refreshToken == null || refreshToken.isBlank()) {
            return;
        }

        refreshTokenRepository.findByToken(refreshToken)
                .ifPresent(stored -> userRepository.findByIdForUpdate(stored.getUserId())
                        .ifPresent(user -> refreshTokenRepository.revokeFamily(stored.getFamilyId())));
    }
}
