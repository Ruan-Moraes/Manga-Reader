package com.toonlira.application.user.usecase;

import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.toonlira.application.auth.port.RefreshTokenRepositoryPort;
import com.toonlira.application.group.port.GroupRepositoryPort;
import com.toonlira.application.user.port.AccountCleanupQueue;
import com.toonlira.application.user.port.UserRepositoryPort;
import com.toonlira.domain.group.entity.Group;
import com.toonlira.domain.user.entity.User;
import com.toonlira.shared.exception.ResourceNotFoundException;

import lombok.RequiredArgsConstructor;

/**
 * Exclui (desativa + anonimiza) a conta do usuário autenticado.
 * <p>
 * Anonimiza a conta e registra a limpeza do MongoDB e Neo4j na mesma
 * transação PostgreSQL que revoga as sessões.
 */
@Service
@RequiredArgsConstructor
public class DeleteAccountUseCase {
    private final UserRepositoryPort userRepository;
    private final AccountCleanupQueue cleanupQueue;
    private final GroupRepositoryPort groupRepository;
    private final RefreshTokenRepositoryPort refreshTokens;

    @Transactional
    public void execute(UUID userId) {
        User user = userRepository.findByIdForUpdate(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", userId));

        if (user.isDeactivated()) {
            return;
        }

        for (Group group : groupRepository.findGroupsByMemberUserId(userId)) {
            group.getGroupUsers().removeIf(gu -> gu.getUser().getId().equals(userId));
            groupRepository.save(group);
        }

        user.deactivate();
        userRepository.save(user);
        userRepository.revokeAccessTokens(userId);
        refreshTokens.revokeAllForUser(userId);
        cleanupQueue.enqueue(userId);
    }
}
