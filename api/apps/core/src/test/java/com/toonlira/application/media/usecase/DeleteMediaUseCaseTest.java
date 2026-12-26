package com.toonlira.application.media.usecase;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.toonlira.application.shared.port.MediaStoragePort;
import com.toonlira.application.user.port.UserRepositoryPort;
import com.toonlira.domain.user.entity.User;
import com.toonlira.domain.user.valueobject.UserRole;
import com.toonlira.shared.exception.BusinessRuleException;

@ExtendWith(MockitoExtension.class)
@DisplayName("DeleteMediaUseCase")
class DeleteMediaUseCaseTest {

    @Mock
    private UserRepositoryPort userRepository;

    @Mock
    private MediaStoragePort mediaStorage;

    private DeleteMediaUseCase useCase;

    @BeforeEach
    void setUp() {
        useCase = new DeleteMediaUseCase(userRepository, mediaStorage);
    }

    @Test
    @DisplayName("Deve permitir que o dono remova o próprio arquivo pelo prefixo do escopo")
    void shouldAllowOwnerToDeleteOwnKey() {
        UUID userId = UUID.randomUUID();
        User member = User.builder().id(userId).role(UserRole.MEMBER).build();
        String key = "avatars/" + userId + "/abc.webp";
        when(userRepository.findById(userId)).thenReturn(Optional.of(member));

        useCase.execute(userId, key);

        verify(mediaStorage).delete(key);
    }

    @Test
    @DisplayName("Deve bloquear usuário comum de remover arquivo de outro usuário")
    void shouldRejectNonOwnerMember() {
        UUID userId = UUID.randomUUID();
        UUID otherId = UUID.randomUUID();
        User member = User.builder().id(userId).role(UserRole.MEMBER).build();
        String key = "avatars/" + otherId + "/abc.webp";
        when(userRepository.findById(userId)).thenReturn(Optional.of(member));

        assertThatThrownBy(() -> useCase.execute(userId, key))
                .isInstanceOf(BusinessRuleException.class);
        verify(mediaStorage, never()).delete(key);
    }

    @Test
    @DisplayName("Deve permitir que ADMIN remova qualquer chave de mídia")
    void shouldAllowAdminToDeleteAnyKey() {
        UUID adminId = UUID.randomUUID();
        User admin = User.builder().id(adminId).role(UserRole.ADMIN).build();
        String key = "chapters/pages/" + UUID.randomUUID() + "/page.webp";
        when(userRepository.findById(adminId)).thenReturn(Optional.of(admin));

        useCase.execute(adminId, key);

        verify(mediaStorage).delete(key);
    }
}
