package com.toonlira.infrastructure.messaging.outbox;

import java.time.Clock;
import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import org.springframework.context.annotation.Profile;
import org.springframework.data.mongodb.MongoDatabaseFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.toonlira.application.shared.outbox.OutboxCommandPort;
import com.toonlira.application.shared.outbox.OutboxDestination;
import com.toonlira.application.shared.outbox.OutboxEnvelope;
import com.toonlira.application.shared.port.EventPublisherPort;
import com.toonlira.infrastructure.persistence.mongo.adapter.MongoOutboxStoreAdapter;
import com.toonlira.infrastructure.persistence.postgres.adapter.PostgresOutboxStoreAdapter;

import lombok.RequiredArgsConstructor;

/**
 * Implementação transacional do {@link EventPublisherPort} e {@link OutboxCommandPort} (DT-69).
 * <p>
 * Grava o evento no mesmo banco da transação ativa (MongoDB quando há sessão do
 * {@code mongoTransactionManager}; PostgreSQL caso contrário) e agenda tentativa
 * imediata após o commit, deixando o {@link OutboxRelayJob} como garantia de entrega.
 */
@Service
@Profile("!test")
@RequiredArgsConstructor
public class TransactionalOutboxEventPublisher implements EventPublisherPort, OutboxCommandPort {
    private final PostgresOutboxStoreAdapter postgresOutboxStore;
    private final MongoOutboxStoreAdapter mongoOutboxStore;
    private final MongoDatabaseFactory mongoDatabaseFactory;
    private final OutboxRelayService relayService;
    private final ObjectMapper objectMapper;
    private final Clock clock;

    @Override
    public void publish(String routingKey, Object event) {
        enqueue(OutboxDestination.RABBITMQ, routingKey, event);
    }

    @Override
    public void enqueueCrossDb(String routingKey, Object command) {
        enqueue(OutboxDestination.CROSS_DB, routingKey, command);
    }

    private void enqueue(OutboxDestination destination, String routingKey, Object payload) {
        Instant now = clock.instant();
        OutboxEnvelope envelope = new OutboxEnvelope(
                UUID.randomUUID(),
                destination,
                routingKey,
                payload.getClass().getName(),
                serialize(payload),
                0,
                now
        );

        OutboxStore targetStore = isMongoTransactionActive() ? mongoOutboxStore : postgresOutboxStore;
        targetStore.enqueue(envelope, now);

        Runnable flushAction = () -> {
            if (destination == OutboxDestination.CROSS_DB) {
                // Síncrono após commit para garantir read-your-own-writes na resposta HTTP.
                relayService.relaySingleBestEffort(targetStore, envelope.id());
            } else {
                CompletableFuture.runAsync(() -> relayService.relaySingleBestEffort(targetStore, envelope.id()));
            }
        };

        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    flushAction.run();
                }
            });
        } else {
            flushAction.run();
        }
    }

    private boolean isMongoTransactionActive() {
        return TransactionSynchronizationManager.isActualTransactionActive()
                && TransactionSynchronizationManager.hasResource(mongoDatabaseFactory);
    }

    private String serialize(Object payload) {
        try {
            return objectMapper.writeValueAsString(payload);
        } catch (JsonProcessingException e) {
            throw new IllegalArgumentException("Failed to serialize outbox payload of type " + payload.getClass(), e);
        }
    }
}
