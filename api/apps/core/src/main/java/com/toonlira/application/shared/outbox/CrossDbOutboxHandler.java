package com.toonlira.application.shared.outbox;

/**
 * Processador idempotente de comandos {@link OutboxDestination#CROSS_DB}
 * drenados do outbox transacional (DT-52, DT-72).
 */
public interface CrossDbOutboxHandler {
    boolean supports(String routingKey);

    void handle(OutboxEnvelope envelope);
}
