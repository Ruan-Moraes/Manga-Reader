package com.toonlira.infrastructure.persistence.mongo.repository;

import java.util.Optional;

import org.springframework.data.mongodb.repository.MongoRepository;

import com.toonlira.domain.forum.entity.ForumTopicUserState;

public interface ForumTopicUserStateMongoRepository extends MongoRepository<ForumTopicUserState, String> {
    Optional<ForumTopicUserState> findByTopicIdAndUserId(String topicId, String userId);

    void deleteByTopicIdAndUserId(String topicId, String userId);

    void deleteByTopicId(String topicId);

    void deleteAllByUserId(String userId);
}
