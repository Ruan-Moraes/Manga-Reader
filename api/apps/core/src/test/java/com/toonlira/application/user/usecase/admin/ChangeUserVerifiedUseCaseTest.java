package com.toonlira.application.user.usecase.admin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.toonlira.application.user.port.UserRepositoryPort;
import com.toonlira.domain.user.entity.User;
import com.toonlira.shared.exception.ResourceNotFoundException;

@ExtendWith(MockitoExtension.class)
@DisplayName("ChangeUserVerifiedUseCase (DT-48)")
class ChangeUserVerifiedUseCaseTest {

    @Mock
    private UserRepositoryPort userRepository;

    @InjectMocks
    private ChangeUserVerifiedUseCase useCase;

    @Test
    @DisplayName("Deve conceder e revogar selo verificado do usuário")
    void deveAlterarSeloVerificado() {
        UUID userId = UUID.randomUUID();
        User user = User.builder()
                .id(userId)
                .name("Autor")
                .email("autor@toonlira.com")
                .passwordHash("hash")
                .verified(false)
                .build();

        when(userRepository.findByIdForUpdate(userId)).thenReturn(Optional.of(user));
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        User verifiedUser = useCase.execute(userId, true);
        assertThat(verifiedUser.isVerified()).isTrue();

        User unverifiedUser = useCase.execute(userId, false);
        assertThat(unverifiedUser.isVerified()).isFalse();
    }

    @Test
    @DisplayName("Deve lançar ResourceNotFoundException quando usuário não existe")
    void deveLancar404QuandoUsuarioNaoExiste() {
        UUID userId = UUID.randomUUID();
        when(userRepository.findByIdForUpdate(userId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> useCase.execute(userId, true))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
