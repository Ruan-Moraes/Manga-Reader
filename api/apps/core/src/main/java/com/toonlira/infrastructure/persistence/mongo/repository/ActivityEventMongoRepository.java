package com.toonlira.infrastructure.persistence.mongo.repository;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.data.mongodb.repository.MongoRepository;

import com.toonlira.domain.user.entity.ActivityEvent;

/**
 * Spring Data MongoDB repository para o feed de atividades.
 */
public interface ActivityEventMongoRepository extends MongoRepository<ActivityEvent, String> {
    Page<ActivityEvent> findByUserIdAndHiddenFalseOrderByOccurredAtDesc(String userId, Pageable pageable);

    List<ActivityEvent> findAllByUserIdOrderByOccurredAtDesc(String userId);

    Slice<ActivityEvent> findSliceByUserId(String userId, Pageable pageable);

    void deleteAllByUserId(String userId);
}
