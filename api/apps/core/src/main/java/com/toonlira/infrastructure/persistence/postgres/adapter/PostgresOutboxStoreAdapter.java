package com.toonlira.infrastructure.persistence.postgres.adapter;

import java.io.IOException;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.toonlira.application.shared.outbox.OutboxDestination;
import com.toonlira.application.shared.outbox.OutboxEnvelope;
import com.toonlira.application.shared.outbox.OutboxStatus;
import com.toonlira.infrastructure.messaging.outbox.OutboxStore;
import com.toonlira.infrastructure.persistence.postgres.entity.OutboxEventJpaEntity;
import com.toonlira.infrastructure.persistence.postgres.repository.OutboxEventJpaRepository;

import lombok.RequiredArgsConstructor;

@Component
@RequiredArgsConstructor
public class PostgresOutboxStoreAdapter implements OutboxStore {
    private static final TypeReference<Map<String, Object>> MAP_TYPE = new TypeReference<>() {};
    private static final int MAX_ERROR_LENGTH = 500;

    private final OutboxEventJpaRepository repository;
    private final JdbcTemplate jdbcTemplate;
    private final ObjectMapper objectMapper;

    @Override
    public String sourceName() {
        return "postgres";
    }

    @Override
    @Transactional
    public void enqueue(OutboxEnvelope envelope, Instant availableAt) {
        Map<String, Object> payloadMap = parsePayload(envelope.payloadJson());
        repository.save(OutboxEventJpaEntity.builder()
                .id(envelope.id())
                .destination(envelope.destination())
                .routingKey(envelope.routingKey())
                .payloadType(envelope.payloadType())
                .payload(payloadMap)
                .status(OutboxStatus.PENDING)
                .attempts(envelope.attempts())
                .nextAttemptAt(availableAt)
                .createdAt(envelope.createdAt())
                .build());
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public Optional<OutboxEnvelope> claimByIdIfDue(UUID id, Instant now, Instant lockUntil) {
        List<OutboxEnvelope> claimed = jdbcTemplate.query("""
                UPDATE outbox_events
                SET locked_until = ?
                WHERE id = ?
                  AND status = 'PENDING'
                  AND next_attempt_at <= ?
                  AND (locked_until IS NULL OR locked_until <= ?)
                RETURNING id, destination, routing_key, payload_type, payload::text AS payload_json, attempts, created_at
                """,
                this::mapRow,
                Timestamp.from(lockUntil),
                id,
                Timestamp.from(now),
                Timestamp.from(now));
        return claimed.stream().findFirst();
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public List<OutboxEnvelope> claimDue(Instant now, Instant lockUntil, int limit) {
        return jdbcTemplate.query("""
                UPDATE outbox_events
                SET locked_until = ?
                WHERE id IN (
                    SELECT id FROM outbox_events
                    WHERE status = 'PENDING'
                      AND next_attempt_at <= ?
                      AND (locked_until IS NULL OR locked_until <= ?)
                    ORDER BY next_attempt_at, id
                    LIMIT ?
                    FOR UPDATE SKIP LOCKED
                )
                RETURNING id, destination, routing_key, payload_type, payload::text AS payload_json, attempts, created_at
                """,
                this::mapRow,
                Timestamp.from(lockUntil),
                Timestamp.from(now),
                Timestamp.from(now),
                limit);
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void markPublished(UUID id, Instant publishedAt) {
        repository.markPublished(id, publishedAt);
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordFailure(UUID id, int nextAttemptNumber, Instant nextAttemptAt, int maxAttempts, String errorMessage) {
        OutboxStatus nextStatus = nextAttemptNumber >= maxAttempts ? OutboxStatus.FAILED : OutboxStatus.PENDING;
        repository.recordFailure(id, nextStatus, nextAttemptNumber, nextAttemptAt, truncate(errorMessage));
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public int purgePublishedBefore(Instant cutoff) {
        return repository.purgePublishedBefore(cutoff);
    }

    private OutboxEnvelope mapRow(ResultSet rs, int rowNum) throws SQLException {
        return new OutboxEnvelope(
                rs.getObject("id", UUID.class),
                OutboxDestination.valueOf(rs.getString("destination")),
                rs.getString("routing_key"),
                rs.getString("payload_type"),
                rs.getString("payload_json"),
                rs.getInt("attempts"),
                rs.getTimestamp("created_at").toInstant()
        );
    }

    private Map<String, Object> parsePayload(String json) {
        try {
            return objectMapper.readValue(json, MAP_TYPE);
        } catch (IOException e) {
            throw new IllegalArgumentException("Invalid JSON payload for outbox event", e);
        }
    }

    private static String truncate(String message) {
        if (message == null) return null;
        return message.length() <= MAX_ERROR_LENGTH ? message : message.substring(0, MAX_ERROR_LENGTH);
    }
}
