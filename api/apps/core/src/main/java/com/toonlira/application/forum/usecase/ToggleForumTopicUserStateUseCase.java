package com.toonlira.application.forum.usecase;

import java.time.Instant;
import java.util.UUID;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

import com.toonlira.application.forum.port.ForumRepositoryPort;
import com.toonlira.application.forum.port.ForumTopicUserStateRepositoryPort;
import com.toonlira.domain.forum.entity.ForumTopicUserState;
import com.toonlira.shared.exception.ResourceNotFoundException;

import lombok.RequiredArgsConstructor;

/**
 * Alterna o estado persistido de {@code following} ou {@code bookmarked} de um
 * usuário em um tópico do fórum (remove o documento quando ambos ficam falsos).
 * <p>
 * Escrita em documento único no MongoDB já é atômica; em caso de corrida no
 * primeiro toggle simultâneo (ex.: Seguir + Salvar no mesmo instante), captura
 * {@link DuplicateKeyException} no índice único {@code (topicId, userId)} e
 * reaplica sobre o documento recém-criado.
 */
@Service
@RequiredArgsConstructor
public class ToggleForumTopicUserStateUseCase {
    private final ForumRepositoryPort forumRepository;
    private final ForumTopicUserStateRepositoryPort stateRepository;

    public record Result(boolean following, boolean bookmarked) {}

    public Result toggleFollow(String topicId, UUID userId) {
        return toggle(topicId, userId, true);
    }

    public Result toggleBookmark(String topicId, UUID userId) {
        return toggle(topicId, userId, false);
    }

    private Result toggle(String topicId, UUID userId, boolean toggleFollowFlag) {
        forumRepository.findById(topicId)
                .orElseThrow(() -> new ResourceNotFoundException("ForumTopic", "id", topicId));

        String userIdStr = userId.toString();
        try {
            return applyToggle(topicId, userIdStr, toggleFollowFlag);
        } catch (DuplicateKeyException ignored) {
            return applyToggle(topicId, userIdStr, toggleFollowFlag);
        }
    }

    private Result applyToggle(String topicId, String userIdStr, boolean toggleFollowFlag) {
        ForumTopicUserState state = stateRepository.findByTopicIdAndUserId(topicId, userIdStr)
                .orElseGet(() -> ForumTopicUserState.builder()
                        .topicId(topicId)
                        .userId(userIdStr)
                        .following(false)
                        .bookmarked(false)
                        .build());

        if (toggleFollowFlag) {
            state.setFollowing(!state.isFollowing());
        } else {
            state.setBookmarked(!state.isBookmarked());
        }

        if (!state.isFollowing() && !state.isBookmarked()) {
            stateRepository.deleteByTopicIdAndUserId(topicId, userIdStr);
            return new Result(false, false);
        }

        state.setUpdatedAt(Instant.now());
        ForumTopicUserState saved = stateRepository.save(state);
        return new Result(saved.isFollowing(), saved.isBookmarked());
    }
}
