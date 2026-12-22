package com.toonlira.infrastructure.messaging;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.toonlira.application.shared.outbox.CrossDbOutboxHandler;
import com.toonlira.application.shared.outbox.OutboxCommandPort;
import com.toonlira.application.shared.outbox.OutboxDestination;
import com.toonlira.application.shared.outbox.OutboxEnvelope;
import com.toonlira.application.shared.port.EventPublisherPort;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Implementação no-op do {@link EventPublisherPort} para o profile "test".
 * <p>
 * Para comandos internos {@link OutboxCommandPort}, despacha aos handlers
 * registrados após o commit quando disponíveis no contexto de integração.
 */
@Service
@Profile("test")
@RequiredArgsConstructor
@Slf4j
public class NoopEventPublisher implements EventPublisherPort, OutboxCommandPort {
    private final ObjectProvider<List<CrossDbOutboxHandler>> handlersProvider;
    private final ObjectProvider<ObjectMapper> objectMapperProvider;

    @Override
    public void publish(String routingKey, Object event) {
        log.debug("Noop event [{}]: {}", routingKey, event);
    }

    @Override
    public void enqueueCrossDb(String routingKey, Object command) {
        List<CrossDbOutboxHandler> handlers = handlersProvider.getIfAvailable(List::of);
        ObjectMapper mapper = objectMapperProvider.getIfAvailable(ObjectMapper::new);
        if (handlers.isEmpty()) {
            log.debug("Noop cross-DB command [{}]: {}", routingKey, command);
            return;
        }
        String json;
        try {
            json = mapper.writeValueAsString(command);
        } catch (JsonProcessingException e) {
            throw new IllegalArgumentException("Failed to serialize cross-DB command", e);
        }
        OutboxEnvelope envelope = new OutboxEnvelope(
                UUID.randomUUID(), OutboxDestination.CROSS_DB, routingKey,
                command.getClass().getName(), json, 0, Instant.now());
        Runnable action = () -> handlers.stream()
                .filter(h -> h.supports(routingKey))
                .findFirst()
                .ifPresent(h -> h.handle(envelope));
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    action.run();
                }
            });
        } else {
            action.run();
        }
    }
}
