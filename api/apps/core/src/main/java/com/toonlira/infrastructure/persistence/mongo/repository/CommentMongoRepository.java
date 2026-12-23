package com.toonlira.infrastructure.persistence.mongo.repository;

import java.util.Collection;
import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;

import com.toonlira.domain.comment.entity.Comment;
import com.toonlira.domain.comment.valueobject.CommentTarget;

/**
 * Spring Data MongoDB repository para comentários unificados.
 */
public interface CommentMongoRepository extends MongoRepository<Comment, String> {
    List<Comment> findByTargetTypeAndTargetIdAndParentCommentIdIsNull(CommentTarget targetType, String targetId);

    Page<Comment> findByTargetTypeAndTargetIdAndParentCommentIdIsNull(
            CommentTarget targetType, String targetId, Pageable pageable);

    Page<Comment> findByTargetTypeAndTargetIdAndParentCommentIdIsNullAndLanguageIn(
            CommentTarget targetType, String targetId, Collection<String> languages, Pageable pageable);

    List<Comment> findByTargetTypeAndTargetId(CommentTarget targetType, String targetId);

    List<Comment> findByParentCommentId(String parentCommentId);

    Page<Comment> findByParentCommentId(String parentCommentId, Pageable pageable);

    Page<Comment> findByTargetTypeAndTargetId(CommentTarget targetType, String targetId, Pageable pageable);

    Page<Comment> findByTargetTypeAndTargetIdAndLanguageIn(
            CommentTarget targetType, String targetId, Collection<String> languages, Pageable pageable);

    Page<Comment> findByUserIdAndTargetType(String userId, CommentTarget targetType, Pageable pageable);

    long countByUserIdAndTargetType(String userId, CommentTarget targetType);

    long countByTargetTypeAndTargetId(CommentTarget targetType, String targetId);

    void deleteByTargetTypeAndTargetId(CommentTarget targetType, String targetId);
}
