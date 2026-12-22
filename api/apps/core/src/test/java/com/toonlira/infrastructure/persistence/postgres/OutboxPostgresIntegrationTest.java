package com.toonlira.infrastructure.persistence.postgres;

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
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.toonlira.application.shared.outbox.OutboxDestination;
import com.toonlira.application.shared.outbox.OutboxEnvelope;
import com.toonlira.infrastructure.persistence.postgres.adapter.PostgresOutboxStoreAdapter;

@DataJpaTest
@Tag("testcontainers")
@ActiveProfiles("test")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import({PostgresTestContainerConfig.class, PostgresOutboxStoreAdapter.class, OutboxPostgresIntegrationTest.JacksonTestConfig.class})
@TestPropertySource(properties = {
        "spring.flyway.enabled=true",
        "spring.jpa.hibernate.ddl-auto=validate",
        "spring.jpa.database-platform=org.hibernate.dialect.PostgreSQLDialect"
})
@Transactional(propagation = Propagation.NOT_SUPPORTED)
@DisplayName("PostgresOutboxStoreAdapter — Transactional Outbox (DT-69)")
class OutboxPostgresIntegrationTest {

    @TestConfiguration
    static class JacksonTestConfig {
        @Bean
        ObjectMapper objectMapper() {
            return new ObjectMapper();
        }
    }

    @Autowired
    private PostgresOutboxStoreAdapter outboxStore;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @BeforeEach
    void cleanTable() {
        jdbc.update("DELETE FROM outbox_events");
    }

    @Test
    @DisplayName("Rollback da transação de origem reverte o registro do outbox sem deixar evento fantasma")
    void rollbackRevertsOutboxRowAtomically() {
        UUID eventId = UUID.randomUUID();
        var tx = new TransactionTemplate(transactionManager);
        tx.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);

        assertThatThrownBy(() -> tx.executeWithoutResult(status -> {
            Instant now = Instant.now();
            outboxStore.enqueue(sampleEnvelope(eventId, now), now);
            throw new IllegalStateException("simulated business failure");
        })).isInstanceOf(IllegalStateException.class);

        Integer count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM outbox_events WHERE id = ?", Integer.class, eventId);
        assertThat(count).isZero();
    }

    @Test
    @DisplayName("Claim concorrente respeita lease (SKIP LOCKED / locked_until) e retry recupera após falha")
    void claimPreventsDuplicateDeliveryAndSupportsRetryAndPurge() {
        Instant now = Instant.now();
        UUID id1 = UUID.randomUUID();
        UUID id2 = UUID.randomUUID();

        var tx = new TransactionTemplate(transactionManager);
        tx.executeWithoutResult(status -> {
            outboxStore.enqueue(sampleEnvelope(id1, now), now);
            outboxStore.enqueue(sampleEnvelope(id2, now), now);
        });

        List<OutboxEnvelope> firstWorker = outboxStore.claimDue(now.plusSeconds(1), now.plusSeconds(60), 1);
        List<OutboxEnvelope> secondWorker = outboxStore.claimDue(now.plusSeconds(1), now.plusSeconds(60), 1);
        List<OutboxEnvelope> thirdWorker = outboxStore.claimDue(now.plusSeconds(1), now.plusSeconds(60), 5);

        assertThat(firstWorker).hasSize(1);
        assertThat(secondWorker).hasSize(1);
        assertThat(firstWorker.get(0).id()).isNotEqualTo(secondWorker.get(0).id());
        assertThat(thirdWorker).isEmpty();

        UUID failedId = firstWorker.get(0).id();
        UUID publishedId = secondWorker.get(0).id();

        Instant retryAt = now.plusSeconds(30);
        outboxStore.recordFailure(failedId, 1, retryAt, 10, "RabbitMQ down");
        outboxStore.markPublished(publishedId, now);

        // Antes do retryAt não é elegível; após retryAt volta a ser drenado.
        assertThat(outboxStore.claimDue(now.plusSeconds(5), now.plusSeconds(65), 10)).isEmpty();
        List<OutboxEnvelope> retried = outboxStore.claimDue(retryAt.plusSeconds(1), retryAt.plusSeconds(61), 10);
        assertThat(retried).extracting(OutboxEnvelope::id).containsExactly(failedId);
        assertThat(retried.get(0).attempts()).isEqualTo(1);

        // Expurgo remove apenas PUBLISHED anteriores ao cutoff.
        int purged = outboxStore.purgePublishedBefore(now.plusSeconds(1));
        assertThat(purged).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM outbox_events WHERE id = ?", Integer.class, failedId))
                .isEqualTo(1);
    }

    private static OutboxEnvelope sampleEnvelope(UUID id, Instant now) {
        return new OutboxEnvelope(
                id,
                OutboxDestination.RABBITMQ,
                "activity.title-completed",
                "com.toonlira.application.shared.event.TitleCompletedEvent",
                "{\"userId\":\"u1\",\"titleId\":\"t1\"}",
                0,
                now);
    }
}
