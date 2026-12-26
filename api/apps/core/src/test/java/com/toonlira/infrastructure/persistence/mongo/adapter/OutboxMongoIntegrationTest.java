package com.toonlira.infrastructure.persistence.mongo.adapter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.data.mongo.DataMongoTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.data.mongodb.MongoDatabaseFactory;
import org.springframework.data.mongodb.MongoTransactionManager;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.support.TransactionTemplate;

import com.toonlira.application.shared.outbox.OutboxDestination;
import com.toonlira.application.shared.outbox.OutboxEnvelope;
import com.toonlira.infrastructure.persistence.mongo.MongoTestContainerConfig;
import com.toonlira.infrastructure.persistence.mongo.document.MongoOutboxDocument;

@DataMongoTest
@Tag("testcontainers")
@ActiveProfiles("test")
@Import({MongoTestContainerConfig.class, MongoOutboxStoreAdapter.class, OutboxMongoIntegrationTest.TxConfig.class})
@DisplayName("MongoOutboxStoreAdapter — Transactional Outbox (DT-69)")
class OutboxMongoIntegrationTest {

    @TestConfiguration
    static class TxConfig {
        @Bean
        MongoTransactionManager mongoTransactionManager(MongoDatabaseFactory dbFactory) {
            return new MongoTransactionManager(dbFactory);
        }
    }

    @Autowired
    private MongoOutboxStoreAdapter outboxStore;

    @Autowired
    private MongoTemplate mongoTemplate;

    @Autowired
    private MongoTransactionManager mongoTransactionManager;

    @BeforeEach
    void setUp() {
        mongoTemplate.dropCollection(MongoOutboxDocument.COLLECTION);
        mongoTemplate.createCollection(MongoOutboxDocument.COLLECTION);
    }

    @Test
    @DisplayName("Rollback da sessão MongoTransactionManager desfaz o evento gravado no outbox")
    void mongoRollbackRevertsOutboxDocument() {
        UUID eventId = UUID.randomUUID();
        var tx = new TransactionTemplate(mongoTransactionManager);

        assertThatThrownBy(() -> tx.executeWithoutResult(status -> {
            Instant now = Instant.now();
            outboxStore.enqueue(sampleEnvelope(eventId, now), now);
            throw new IllegalStateException("mongo write aborted");
        })).isInstanceOf(IllegalStateException.class);

        assertThat(mongoTemplate.findById(eventId.toString(), MongoOutboxDocument.class)).isNull();
    }

    @Test
    @DisplayName("Commit persiste documento e findAndModify impede claim duplicado antes de retry")
    void commitPersistsAndAtomicClaimPreventsDuplicateProcessing() {
        Instant now = Instant.now();
        UUID eventId = UUID.randomUUID();
        var tx = new TransactionTemplate(mongoTransactionManager);

        tx.executeWithoutResult(status -> outboxStore.enqueue(sampleEnvelope(eventId, now), now));

        assertThat(outboxStore.claimByIdIfDue(eventId, now.plusSeconds(1), now.plusSeconds(60))).isPresent();
        // Segundo worker tentando o mesmo evento enquanto o lease está ativo recebe vazio.
        assertThat(outboxStore.claimDue(now.plusSeconds(1), now.plusSeconds(60), 10)).isEmpty();

        Instant retryAt = now.plusSeconds(20);
        outboxStore.recordFailure(eventId, 1, retryAt, 10, "broker timeout");
        assertThat(outboxStore.claimDue(now.plusSeconds(5), now.plusSeconds(65), 10)).isEmpty();

        List<OutboxEnvelope> reclaimed = outboxStore.claimDue(retryAt.plusSeconds(1), retryAt.plusSeconds(61), 10);
        assertThat(reclaimed).extracting(OutboxEnvelope::id).containsExactly(eventId);

        outboxStore.markPublished(eventId, retryAt.plusSeconds(2));
        assertThat(outboxStore.claimDue(retryAt.plusSeconds(10), retryAt.plusSeconds(70), 10)).isEmpty();
    }

    private static OutboxEnvelope sampleEnvelope(UUID id, Instant now) {
        return new OutboxEnvelope(
                id,
                OutboxDestination.RABBITMQ,
                "rating.submitted",
                "com.toonlira.application.shared.event.RatingEvent",
                "{\"titleId\":\"t1\",\"userId\":\"u1\"}",
                0,
                now);
    }
}
