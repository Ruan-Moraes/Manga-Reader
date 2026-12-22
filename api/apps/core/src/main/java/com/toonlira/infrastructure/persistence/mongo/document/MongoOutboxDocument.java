package com.toonlira.infrastructure.persistence.mongo.document;

import java.time.Instant;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import com.toonlira.application.shared.outbox.OutboxDestination;
import com.toonlira.application.shared.outbox.OutboxStatus;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Document(collection = MongoOutboxDocument.COLLECTION)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class MongoOutboxDocument {
    public static final String COLLECTION = "outbox_events";

    @Id
    private String id;

    private OutboxDestination destination;
    private String routingKey;
    private String payloadType;
    private String payloadJson;
    private OutboxStatus status;
    private int attempts;
    private Instant nextAttemptAt;
    private Instant lockedUntil;
    private Instant createdAt;
    private Instant publishedAt;
    private String lastError;
}
