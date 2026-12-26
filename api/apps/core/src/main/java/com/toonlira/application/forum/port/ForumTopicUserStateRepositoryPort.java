package com.toonlira.application.forum.port;

import java.util.Optional;

import com.toonlira.domain.forum.entity.ForumTopicUserState;

/**
 * Port de persistência para estado pessoal (follow/bookmark) em tópicos do fórum.
 */
public interface ForumTopicUserStateRepositoryPort {
    Optional<ForumTopicUserState> findByTopicIdAndUserId(String topicId, String userId);

    ForumTopicUserState save(ForumTopicUserState state);

    void deleteByTopicIdAndUserId(String topicId, String userId);

    void deleteByTopicId(String topicId);

    void deleteAllByUserId(String userId);
}
