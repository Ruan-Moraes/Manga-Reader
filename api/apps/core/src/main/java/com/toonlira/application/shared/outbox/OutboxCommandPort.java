package com.toonlira.application.shared.outbox;

/**
 * Porta para enfileirar comandos internos de sincronização cross-DB na mesma
 * transação da mutação de origem (DT-69, DT-52, DT-72).
 */
public interface OutboxCommandPort {
    void enqueueCrossDb(String routingKey, Object command);
}
