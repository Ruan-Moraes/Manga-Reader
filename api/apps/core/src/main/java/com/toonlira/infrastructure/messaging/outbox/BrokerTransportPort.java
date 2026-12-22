package com.toonlira.infrastructure.messaging.outbox;

import java.util.UUID;

/**
 * Transporte físico de mensagens do outbox para o broker AMQP com confirmação (DT-69).
 */
public interface BrokerTransportPort {
    void sendConfirmed(UUID eventId, String routingKey, String payloadType, String payloadJson);
}
