package com.toonlira.infrastructure.messaging.outbox;

import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import org.springframework.amqp.AmqpException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.connection.CachingConnectionFactory;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.support.converter.DefaultClassMapper;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import com.toonlira.shared.config.RabbitMQConfig;

import lombok.RequiredArgsConstructor;

@Component
@Profile("!test")
@RequiredArgsConstructor
public class RabbitBrokerTransport implements BrokerTransportPort {
    private static final long CONFIRM_TIMEOUT_MS = 5_000L;

    private final RabbitTemplate rabbitTemplate;

    @Override
    public void sendConfirmed(UUID eventId, String routingKey, String payloadType, String payloadJson) {
        MessageProperties props = new MessageProperties();
        props.setContentType(MessageProperties.CONTENT_TYPE_JSON);
        props.setContentEncoding(StandardCharsets.UTF_8.name());
        props.setDeliveryMode(MessageDeliveryMode.PERSISTENT);
        props.setMessageId(eventId.toString());
        props.setHeader(DefaultClassMapper.DEFAULT_CLASSID_FIELD_NAME, payloadType);

        Message message = new Message(payloadJson.getBytes(StandardCharsets.UTF_8), props);
        CorrelationData correlation = new CorrelationData(eventId.toString());

        rabbitTemplate.send(RabbitMQConfig.EXCHANGE, routingKey, message, correlation);

        if (isPublisherConfirmsEnabled()) {
            awaitConfirm(eventId, correlation);
        }
    }

    private boolean isPublisherConfirmsEnabled() {
        var factory = rabbitTemplate.getConnectionFactory();
        if (factory instanceof CachingConnectionFactory caching) {
            return caching.isPublisherConfirms() || caching.isSimplePublisherConfirms();
        }
        return false;
    }

    private static void awaitConfirm(UUID eventId, CorrelationData correlation) {
        try {
            CorrelationData.Confirm confirm = correlation.getFuture().get(CONFIRM_TIMEOUT_MS, TimeUnit.MILLISECONDS);
            if (confirm == null || !confirm.isAck()) {
                String reason = confirm != null ? confirm.getReason() : "null confirm";
                throw new AmqpException("Broker NACK for outbox event " + eventId + ": " + reason);
            }
            if (correlation.getReturned() != null) {
                throw new AmqpException("Broker returned unroutable outbox event " + eventId);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new AmqpException("Interrupted awaiting broker confirm for outbox event " + eventId, e);
        } catch (ExecutionException | TimeoutException e) {
            throw new AmqpException("Timed out or failed awaiting broker confirm for outbox event " + eventId, e);
        }
    }
}
