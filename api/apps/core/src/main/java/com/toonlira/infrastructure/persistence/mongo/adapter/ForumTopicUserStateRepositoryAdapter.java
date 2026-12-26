package com.toonlira.infrastructure.persistence.mongo.adapter;

import java.util.Optional;

import org.springframework.stereotype.Component;

import com.toonlira.application.forum.port.ForumTopicUserStateRepositoryPort;
import com.toonlira.domain.forum.entity.ForumTopicUserState;
import com.toonlira.infrastructure.persistence.mongo.repository.ForumTopicUserStateMongoRepository;

import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
public class ForumTopicUserStateRepositoryAdapter implements ForumTopicUserStateRepositoryPort {
    private final ForumTopicUserStateMongoRepository repository;

    @Override
    public Optional<ForumTopicUserState> findByTopicIdAndUserId(String topicId, String userId) {
        return repository.findByTopicIdAndUserId(topicId, userId);
    }

    @Override
    public ForumTopicUserState save(ForumTopicUserState state) {
        return repository.save(state);
    }

    @Override
    public void deleteByTopicIdAndUserId(String topicId, String userId) {
        repository.deleteByTopicIdAndUserId(topicId, userId);
    }

    @Override
    public void deleteByTopicId(String topicId) {
        repository.deleteByTopicId(topicId);
    }

    @Override
    public void deleteAllByUserId(String userId) {
        repository.deleteAllByUserId(userId);
    }
}
