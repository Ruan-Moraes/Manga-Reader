package com.toonlira.application.shared.outbox;

import java.time.Instant;
import java.util.UUID;

/**
 * Envelope imutável de um evento persistido no outbox transacional (DT-69).
 */
public record OutboxEnvelope(
        UUID id,
        OutboxDestination destination,
        String routingKey,
        String payloadType,
        String payloadJson,
        int attempts,
        Instant createdAt
) {}
