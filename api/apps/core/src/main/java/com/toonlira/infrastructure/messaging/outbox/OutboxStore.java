package com.toonlira.infrastructure.messaging.outbox;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.toonlira.application.shared.outbox.OutboxEnvelope;

/**
 * Repositório físico de outbox (implementado para PostgreSQL e MongoDB — DT-69).
 */
public interface OutboxStore {
    String sourceName();

    void enqueue(OutboxEnvelope envelope, Instant availableAt);

    Optional<OutboxEnvelope> claimByIdIfDue(UUID id, Instant now, Instant lockUntil);

    List<OutboxEnvelope> claimDue(Instant now, Instant lockUntil, int limit);

    void markPublished(UUID id, Instant publishedAt);

    void recordFailure(UUID id, int nextAttemptNumber, Instant nextAttemptAt, int maxAttempts, String errorMessage);

    int purgePublishedBefore(Instant cutoff);
}
