package com.toonlira.infrastructure.persistence.mongo.adapter;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.toonlira.application.shared.outbox.OutboxEnvelope;
import com.toonlira.application.shared.outbox.OutboxStatus;
import com.toonlira.infrastructure.messaging.outbox.OutboxStore;
import com.toonlira.infrastructure.persistence.mongo.document.MongoOutboxDocument;

import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
public class MongoOutboxStoreAdapter implements OutboxStore {
    private static final int MAX_ERROR_LENGTH = 500;

    private final MongoTemplate mongoTemplate;

    @Override
    public String sourceName() {
        return "mongo";
    }

    @Override
    public void enqueue(OutboxEnvelope envelope, Instant availableAt) {
        // Participa automaticamente da ClientSession ativa de @Transactional("mongoTransactionManager").
        mongoTemplate.insert(MongoOutboxDocument.builder()
                .id(envelope.id().toString())
                .destination(envelope.destination())
                .routingKey(envelope.routingKey())
                .payloadType(envelope.payloadType())
                .payloadJson(envelope.payloadJson())
                .status(OutboxStatus.PENDING)
                .attempts(envelope.attempts())
                .nextAttemptAt(availableAt)
                .createdAt(envelope.createdAt())
                .build());
    }

    @Override
    @Transactional(value = "mongoTransactionManager", propagation = Propagation.NOT_SUPPORTED)
    public Optional<OutboxEnvelope> claimByIdIfDue(UUID id, Instant now, Instant lockUntil) {
        Query query = new Query(new Criteria().andOperator(
                Criteria.where("_id").is(id.toString()),
                Criteria.where("status").is(OutboxStatus.PENDING),
                Criteria.where("nextAttemptAt").lte(now),
                unlockedOrExpired(now)
        ));
        MongoOutboxDocument claimed = mongoTemplate.findAndModify(
                query,
                new Update().set("lockedUntil", lockUntil),
                FindAndModifyOptions.options().returnNew(true),
                MongoOutboxDocument.class);
        return Optional.ofNullable(claimed).map(MongoOutboxStoreAdapter::toEnvelope);
    }

    @Override
    @Transactional(value = "mongoTransactionManager", propagation = Propagation.NOT_SUPPORTED)
    public List<OutboxEnvelope> claimDue(Instant now, Instant lockUntil, int limit) {
        List<OutboxEnvelope> claimedBatch = new ArrayList<>();
        for (int i = 0; i < limit; i++) {
            Query query = new Query(new Criteria().andOperator(
                    Criteria.where("status").is(OutboxStatus.PENDING),
                    Criteria.where("nextAttemptAt").lte(now),
                    unlockedOrExpired(now)
            )).with(Sort.by(Sort.Direction.ASC, "nextAttemptAt", "_id"));

            MongoOutboxDocument doc = mongoTemplate.findAndModify(
                    query,
                    new Update().set("lockedUntil", lockUntil),
                    FindAndModifyOptions.options().returnNew(true),
                    MongoOutboxDocument.class);
            if (doc == null) {
                break;
            }
            claimedBatch.add(toEnvelope(doc));
        }
        return claimedBatch;
    }

    @Override
    @Transactional(value = "mongoTransactionManager", propagation = Propagation.NOT_SUPPORTED)
    public void markPublished(UUID id, Instant publishedAt) {
        mongoTemplate.updateFirst(
                Query.query(Criteria.where("_id").is(id.toString())),
                new Update()
                        .set("status", OutboxStatus.PUBLISHED)
                        .set("publishedAt", publishedAt)
                        .unset("lockedUntil")
                        .unset("lastError"),
                MongoOutboxDocument.class);
    }

    @Override
    @Transactional(value = "mongoTransactionManager", propagation = Propagation.NOT_SUPPORTED)
    public void recordFailure(UUID id, int nextAttemptNumber, Instant nextAttemptAt, int maxAttempts, String errorMessage) {
        OutboxStatus nextStatus = nextAttemptNumber >= maxAttempts ? OutboxStatus.FAILED : OutboxStatus.PENDING;
        mongoTemplate.updateFirst(
                Query.query(Criteria.where("_id").is(id.toString())),
                new Update()
                        .set("status", nextStatus)
                        .set("attempts", nextAttemptNumber)
                        .set("nextAttemptAt", nextAttemptAt)
                        .set("lastError", truncate(errorMessage))
                        .unset("lockedUntil"),
                MongoOutboxDocument.class);
    }

    @Override
    @Transactional(value = "mongoTransactionManager", propagation = Propagation.NOT_SUPPORTED)
    public int purgePublishedBefore(Instant cutoff) {
        var result = mongoTemplate.remove(
                Query.query(Criteria.where("status").is(OutboxStatus.PUBLISHED)
                        .and("publishedAt").lt(cutoff)),
                MongoOutboxDocument.class);
        return (int) result.getDeletedCount();
    }

    private static Criteria unlockedOrExpired(Instant now) {
        return new Criteria().orOperator(
                Criteria.where("lockedUntil").is(null),
                Criteria.where("lockedUntil").lte(now)
        );
    }

    private static OutboxEnvelope toEnvelope(MongoOutboxDocument doc) {
        return new OutboxEnvelope(
                UUID.fromString(doc.getId()),
                doc.getDestination(),
                doc.getRoutingKey(),
                doc.getPayloadType(),
                doc.getPayloadJson(),
                doc.getAttempts(),
                doc.getCreatedAt()
        );
    }

    private static String truncate(String message) {
        if (message == null) return null;
        return message.length() <= MAX_ERROR_LENGTH ? message : message.substring(0, MAX_ERROR_LENGTH);
    }
}
