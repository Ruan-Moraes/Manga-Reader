package com.toonlira.application.media.usecase;

import java.util.UUID;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.MessageSource;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionOperations;
import org.springframework.transaction.support.TransactionTemplate;

import com.toonlira.application.group.port.GroupRepositoryPort;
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

/**
 * Caso de uso de upload de mídia validada para o object storage (DT-44).
 * <p>
 * Verifica permissões em transação curta somente-leitura e libera a conexão JDBC
 * antes do I/O HTTP para S3/MinIO (conforme {@code docs/orm-persistence.md}).
 */
@Service
public class UploadMediaUseCase {
    private final UserRepositoryPort userRepository;
    private final GroupRepositoryPort groupRepository;
    private final MediaUploadValidator validator;
    private final MediaStoragePort mediaStorage;
    private final TransactionOperations readOnlyTx;
    private final MessageSource messageSource;

    @Autowired
    public UploadMediaUseCase(
            UserRepositoryPort userRepository,
            GroupRepositoryPort groupRepository,
            MediaUploadValidator validator,
            MediaStoragePort mediaStorage,
            PlatformTransactionManager transactionManager,
            MessageSource messageSource
    ) {
        this.userRepository = userRepository;
        this.groupRepository = groupRepository;
        this.validator = validator;
        this.mediaStorage = mediaStorage;
        this.messageSource = messageSource;

        TransactionTemplate template = new TransactionTemplate(transactionManager);
        template.setReadOnly(true);
        template.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        this.readOnlyTx = template;
    }

    public UploadMediaUseCase(
            UserRepositoryPort userRepository,
            GroupRepositoryPort groupRepository,
            MediaUploadValidator validator,
            MediaStoragePort mediaStorage
    ) {
        this.userRepository = userRepository;
        this.groupRepository = groupRepository;
        this.validator = validator;
        this.mediaStorage = mediaStorage;
        this.readOnlyTx = TransactionOperations.withoutTransaction();
        this.messageSource = null;
    }

    public record UploadMediaInput(
            UUID userId,
            String rawScope,
            byte[] content,
            String contentType
    ) {
    }

    public StoredMedia execute(UploadMediaInput input) {
        if (input.userId() == null) {
            throw new BusinessRuleException(
                    resolveMessage("media.auth.required", "Autenticação obrigatória para enviar arquivos."),
                    401,
                    ApiErrorCode.AUTH_UNAUTHENTICATED
            );
        }

        MediaScope scope = parseScope(input.rawScope());

        // 1. Valida permissões em transação readOnly curta — fecha antes de qualquer I/O S3.
        UUID authorizedUserId = readOnlyTx.execute(status -> authorizeUpload(input.userId(), scope));

        // 2. Valida payload binário (tamanho, MIME e magic bytes) em memória.
        MediaUploadValidator.ValidatedMedia validated = validator.validate(
                scope,
                input.content(),
                input.contentType()
        );

        // 3. Executa PUT no S3/MinIO fora de qualquer transação JPA.
        return mediaStorage.store(
                scope,
                authorizedUserId,
                input.content(),
                validated.contentType(),
                validated.extension()
        );
    }

    private UUID authorizeUpload(UUID userId, MediaScope scope) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Usuário", "id", userId));

        if (scope.isEditorialOnly() && !isEditorialRole(user.getRole())) {
            throw new BusinessRuleException(
                    resolveMessage(
                            "media.scope.editorialForbidden",
                            "Apenas administradores ou moderadores podem enviar mídia para o escopo " + scope.name() + ".",
                            scope.name()
                    ),
                    403,
                    ApiErrorCode.AUTH_ACCESS_DENIED
            );
        }

        if (scope == MediaScope.GROUP_MEDIA
                && !isEditorialRole(user.getRole())
                && !groupRepository.existsActiveMemberByUserId(user.getId())) {
            throw new BusinessRuleException(
                    resolveMessage(
                            "media.scope.groupMemberForbidden",
                            "Apenas membros de grupo ou moderadores podem enviar mídia de grupo."
                    ),
                    403,
                    ApiErrorCode.AUTH_ACCESS_DENIED
            );
        }

        return user.getId();
    }

    private MediaScope parseScope(String rawScope) {
        if (rawScope == null || rawScope.isBlank()) {
            throw new BusinessRuleException(
                    resolveMessage("media.scope.required", "Escopo de mídia é obrigatório."),
                    400,
                    ApiErrorCode.VALIDATION_BAD_REQUEST
            );
        }
        try {
            return MediaScope.fromValue(rawScope);
        } catch (BusinessRuleException ex) {
            throw new BusinessRuleException(
                    resolveMessage("media.scope.invalid", "Escopo de mídia inválido: " + rawScope, rawScope),
                    400,
                    ApiErrorCode.VALIDATION_BAD_REQUEST
            );
        }
    }

    private String resolveMessage(String key, String fallback, Object... args) {
        if (messageSource == null) {
            return fallback;
        }
        return messageSource.getMessage(key, args, fallback, LocaleContextHolder.getLocale());
    }

    private static boolean isEditorialRole(UserRole role) {
        return role == UserRole.ADMIN || role == UserRole.MODERATOR;
    }
}
