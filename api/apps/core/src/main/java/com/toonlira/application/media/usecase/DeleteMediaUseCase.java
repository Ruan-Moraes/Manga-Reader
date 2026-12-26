package com.toonlira.application.media.usecase;

import java.util.Arrays;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.MessageSource;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionOperations;
import org.springframework.transaction.support.TransactionTemplate;

import com.toonlira.application.shared.port.MediaStoragePort;
import com.toonlira.application.user.port.UserRepositoryPort;
import com.toonlira.domain.media.valueobject.MediaScope;
import com.toonlira.domain.user.entity.User;
import com.toonlira.domain.user.valueobject.UserRole;
import com.toonlira.shared.dto.ApiErrorCode;
import com.toonlira.shared.exception.BusinessRuleException;
import com.toonlira.shared.exception.ResourceNotFoundException;

/**
 * Remove um objeto previamente enviado ao storage (ex.: limpeza compensatória
 * quando a persistência subsequente de um capítulo/formulário falha — DT-44).
 */
@Service
public class DeleteMediaUseCase {
    private final UserRepositoryPort userRepository;
    private final MediaStoragePort mediaStorage;
    private final TransactionOperations readOnlyTx;
    private final MessageSource messageSource;

    @Autowired
    public DeleteMediaUseCase(
            UserRepositoryPort userRepository,
            MediaStoragePort mediaStorage,
            PlatformTransactionManager transactionManager,
            MessageSource messageSource
    ) {
        this.userRepository = userRepository;
        this.mediaStorage = mediaStorage;
        this.messageSource = messageSource;

        TransactionTemplate template = new TransactionTemplate(transactionManager);
        template.setReadOnly(true);
        template.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        this.readOnlyTx = template;
    }

    public DeleteMediaUseCase(UserRepositoryPort userRepository, MediaStoragePort mediaStorage) {
        this.userRepository = userRepository;
        this.mediaStorage = mediaStorage;
        this.readOnlyTx = TransactionOperations.withoutTransaction();
        this.messageSource = null;
    }

    public void execute(UUID userId, String key) {
        if (userId == null) {
            throw new BusinessRuleException(
                    resolveMessage("media.auth.required", "Autenticação obrigatória para enviar arquivos."),
                    401,
                    ApiErrorCode.AUTH_UNAUTHENTICATED
            );
        }
        if (key == null || key.isBlank() || key.contains("..")) {
            return;
        }

        readOnlyTx.executeWithoutResult(status -> authorizeDelete(userId, key));
        mediaStorage.delete(key);
    }

    private void authorizeDelete(UUID userId, String key) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Usuário", "id", userId));

        if (user.getRole() == UserRole.ADMIN || user.getRole() == UserRole.MODERATOR) {
            return;
        }

        String ownerSegment = "/" + user.getId() + "/";
        boolean ownedKey = Arrays.stream(MediaScope.values())
                .anyMatch(scope -> key.startsWith(scope.getKeyPrefix() + ownerSegment));

        if (!ownedKey) {
            throw new BusinessRuleException(
                    resolveMessage("media.delete.forbidden", "Você não tem permissão para remover este arquivo de mídia."),
                    403,
                    ApiErrorCode.AUTH_ACCESS_DENIED
            );
        }
    }

    private String resolveMessage(String key, String fallback) {
        if (messageSource == null) {
            return fallback;
        }
        return messageSource.getMessage(key, null, fallback, LocaleContextHolder.getLocale());
    }
}
