package com.toonlira.application.media.usecase;

import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.toonlira.application.media.service.MediaUploadValidator;
import com.toonlira.application.shared.port.MediaStoragePort;
import com.toonlira.application.user.port.UserRepositoryPort;
import com.toonlira.domain.media.valueobject.MediaScope;
import com.toonlira.domain.media.valueobject.StoredMedia;
import com.toonlira.domain.user.entity.User;
import com.toonlira.domain.user.valueobject.UserRole;
import com.toonlira.shared.dto.ApiErrorCode;
import com.toonlira.shared.exception.BusinessRuleException;
import com.toonlira.shared.exception.ResourceNotFoundException;

import lombok.RequiredArgsConstructor;

/**
 * Caso de uso de upload de mídia validada para o object storage (DT-44).
 */
@Service
@RequiredArgsConstructor
public class UploadMediaUseCase {
    private final UserRepositoryPort userRepository;
    private final MediaUploadValidator validator;
    private final MediaStoragePort mediaStorage;

    public record UploadMediaInput(
            UUID userId,
            String rawScope,
            byte[] content,
            String contentType
    ) {
    }

    @Transactional(readOnly = true)
    public StoredMedia execute(UploadMediaInput input) {
        if (input.userId() == null) {
            throw new BusinessRuleException(
                    "Autenticação obrigatória para enviar arquivos.",
                    401,
                    ApiErrorCode.AUTH_UNAUTHENTICATED
            );
        }

        MediaScope scope = MediaScope.fromValue(input.rawScope());

        User user = userRepository.findById(input.userId())
                .orElseThrow(() -> new ResourceNotFoundException("Usuário", "id", input.userId()));

        if (scope.isEditorialOnly() && !isEditorialRole(user.getRole())) {
            throw new BusinessRuleException(
                    "Apenas administradores ou moderadores podem enviar mídia para o escopo " + scope.name() + ".",
                    403,
                    ApiErrorCode.AUTH_ACCESS_DENIED
            );
        }

        MediaUploadValidator.ValidatedMedia validated = validator.validate(
                scope,
                input.content(),
                input.contentType()
        );

        return mediaStorage.store(
                scope,
                user.getId(),
                input.content(),
                validated.contentType(),
                validated.extension()
        );
    }

    private static boolean isEditorialRole(UserRole role) {
        return role == UserRole.ADMIN || role == UserRole.MODERATOR;
    }
}
