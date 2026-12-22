package com.toonlira.application.shared.outbox;

/**
 * Estado do ciclo de vida de um evento no outbox (DT-69).
 */
public enum OutboxStatus {
    PENDING,
    PUBLISHED,
    FAILED
}
