package com.toonlira.application.shared.outbox;

/**
 * Destino de entrega de um registro do transactional outbox (DT-69).
 */
public enum OutboxDestination {
    RABBITMQ,
    CROSS_DB
}
