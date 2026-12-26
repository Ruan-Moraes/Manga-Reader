package com.toonlira.infrastructure.persistence.mongo.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.data.mongodb.repository.MongoRepository;

import com.toonlira.domain.user.entity.UserChapterRead;

/**
 * Spring Data MongoDB repository para leituras de capítulo por usuário.
 */
public interface UserChapterReadMongoRepository extends MongoRepository<UserChapterRead, String> {
    Optional<UserChapterRead> findByUserIdAndTitleIdAndChapterNumber(String userId, String titleId, String chapterNumber);

    List<UserChapterRead> findAllByUserIdOrderByReadAtDesc(String userId);

    Slice<UserChapterRead> findSliceByUserId(String userId, Pageable pageable);

    void deleteAllByUserId(String userId);

    void deleteByTitleId(String titleId);
}
