package com.toonlira.infrastructure.persistence.mongo.adapter;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.aggregation.Aggregation;
import org.springframework.data.mongodb.core.aggregation.AggregationResults;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.stereotype.Component;

import com.toonlira.application.comment.port.CommentRepositoryPort;
import com.toonlira.domain.comment.entity.Comment;
import com.toonlira.domain.comment.valueobject.CommentTarget;
import com.toonlira.infrastructure.persistence.mongo.repository.CommentMongoRepository;

import lombok.RequiredArgsConstructor;

/**
 * Adapter que conecta o port de Comment ao Spring Data MongoDB.
 */
@Component
@RequiredArgsConstructor
public class CommentRepositoryAdapter implements CommentRepositoryPort {
    private final CommentMongoRepository repository;
    private final MongoTemplate mongoTemplate;

    private record ParentReplyCount(String parentId, long count) {}

    @Override
    public List<Comment> findByTargetTypeAndTargetIdAndParentCommentIdIsNull(CommentTarget targetType, String targetId) {
        return repository.findByTargetTypeAndTargetIdAndParentCommentIdIsNull(targetType, targetId);
    }

    @Override
    public Page<Comment> findRootsByTargetTypeAndTargetId(CommentTarget targetType, String targetId, Pageable pageable) {
        return repository.findByTargetTypeAndTargetIdAndParentCommentIdIsNull(targetType, targetId, pageable);
    }

    @Override
    public Page<Comment> findRootsByTargetTypeAndTargetIdAndLanguageIn(
            CommentTarget targetType, String targetId, Collection<String> languages, Pageable pageable) {
        return repository.findByTargetTypeAndTargetIdAndParentCommentIdIsNullAndLanguageIn(
                targetType, targetId, languages, pageable);
    }

    @Override
    public List<Comment> findByTargetTypeAndTargetId(CommentTarget targetType, String targetId) {
        return repository.findByTargetTypeAndTargetId(targetType, targetId);
    }

    @Override
    public List<Comment> findByParentCommentId(String parentCommentId) {
        return repository.findByParentCommentId(parentCommentId);
    }

    @Override
    public Page<Comment> findByParentCommentId(String parentCommentId, Pageable pageable) {
        return repository.findByParentCommentId(parentCommentId, pageable);
    }

    @Override
    public Map<String, Long> countByParentCommentIdIn(Collection<String> parentCommentIds) {
        if (parentCommentIds == null || parentCommentIds.isEmpty()) {
            return Map.of();
        }
        Aggregation aggregation = Aggregation.newAggregation(
                Aggregation.match(Criteria.where("parentCommentId").in(parentCommentIds)),
                Aggregation.group("parentCommentId").count().as("count"),
                Aggregation.project("count").and("_id").as("parentId"));

        AggregationResults<ParentReplyCount> results =
                mongoTemplate.aggregate(aggregation, Comment.class, ParentReplyCount.class);

        return results.getMappedResults().stream()
                .filter(item -> item.parentId() != null)
                .collect(Collectors.toMap(ParentReplyCount::parentId, ParentReplyCount::count));
    }

    @Override
    public Optional<Comment> findById(String id) {
        return repository.findById(id);
    }

    @Override
    public Comment save(Comment comment) {
        return repository.save(comment);
    }

    @Override
    public void deleteById(String id) {
        repository.deleteById(id);
    }

    @Override
    public Page<Comment> findByTargetTypeAndTargetId(CommentTarget targetType, String targetId, Pageable pageable) {
        return repository.findByTargetTypeAndTargetId(targetType, targetId, pageable);
    }

    @Override
    public Page<Comment> findByTargetTypeAndTargetIdAndLanguageIn(
            CommentTarget targetType, String targetId, Collection<String> languages, Pageable pageable) {
        return repository.findByTargetTypeAndTargetIdAndLanguageIn(targetType, targetId, languages, pageable);
    }

    @Override
    public Page<Comment> findByUserIdAndTargetType(String userId, CommentTarget targetType, Pageable pageable) {
        return repository.findByUserIdAndTargetType(userId, targetType, pageable);
    }

    @Override
    public long countByUserIdAndTargetType(String userId, CommentTarget targetType) {
        return repository.countByUserIdAndTargetType(userId, targetType);
    }

    @Override
    public long countByTargetTypeAndTargetId(CommentTarget targetType, String targetId) {
        return repository.countByTargetTypeAndTargetId(targetType, targetId);
    }

    @Override
    public void deleteByTargetTypeAndTargetId(CommentTarget targetType, String targetId) {
        repository.deleteByTargetTypeAndTargetId(targetType, targetId);
    }
}
