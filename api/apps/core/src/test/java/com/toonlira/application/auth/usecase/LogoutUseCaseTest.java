package com.toonlira.application.auth.usecase;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.toonlira.application.auth.port.RefreshTokenRepositoryPort;
import com.toonlira.application.user.port.UserRepositoryPort;
import com.toonlira.domain.auth.entity.RefreshToken;
import com.toonlira.domain.user.entity.User;

@ExtendWith(MockitoExtension.class)
@DisplayName("LogoutUseCase")
class LogoutUseCaseTest {
    @Mock
    private RefreshTokenRepositoryPort refreshTokenRepository;

    @Mock
    private UserRepositoryPort userRepository;

    @InjectMocks
    private LogoutUseCase logoutUseCase;

    private final UUID FAMILY_ID = UUID.randomUUID();
    private final String REFRESH_TOKEN = "refresh.jwt.token";

    @Test
    @DisplayName("Deve revogar a família inteira do token apresentado")
    void deveRevogarFamilia() {
        RefreshToken stored = RefreshToken.builder()
                .userId(UUID.randomUUID())
                .tokenHash("a".repeat(64))
                .familyId(FAMILY_ID)
                .expiresAt(LocalDateTime.now().plusDays(7))
                .build();

        when(refreshTokenRepository.findByToken(REFRESH_TOKEN)).thenReturn(Optional.of(stored));
        when(userRepository.findByIdForUpdate(stored.getUserId())).thenReturn(Optional.of(User.builder().build()));

        logoutUseCase.execute(REFRESH_TOKEN);

        var order = inOrder(userRepository, refreshTokenRepository);
        order.verify(userRepository).findByIdForUpdate(stored.getUserId());
        order.verify(refreshTokenRepository).revokeFamily(FAMILY_ID);
    }

    @Test
    @DisplayName("Token desconhecido deve ser no-op (idempotente)")
    void tokenDesconhecidoNoOp() {
        when(refreshTokenRepository.findByToken(REFRESH_TOKEN)).thenReturn(Optional.empty());

        logoutUseCase.execute(REFRESH_TOKEN);

        verify(refreshTokenRepository, never()).revokeFamily(any());
    }

    @Test
    @DisplayName("Token nulo ou em branco deve ser no-op sem tocar o repositório")
    void tokenAusenteNoOp() {
        logoutUseCase.execute(null);
        logoutUseCase.execute("  ");

        verify(refreshTokenRepository, never()).findByToken(any());
        verify(refreshTokenRepository, never()).revokeFamily(any());
    }
}
