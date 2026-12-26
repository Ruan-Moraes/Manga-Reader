package com.toonlira.infrastructure.messaging.outbox;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;

import com.toonlira.application.shared.outbox.CrossDbOutboxHandler;
import com.toonlira.application.shared.outbox.OutboxDestination;
import com.toonlira.application.shared.outbox.OutboxEnvelope;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;

@ExtendWith(MockitoExtension.class)
@DisplayName("OutboxRelayService (DT-69)")
class OutboxRelayServiceTest {
    private static final Instant FIXED_NOW = Instant.parse("2026-12-22T12:00:00Z");

    @Mock
    private OutboxStore store;

    @Mock
    private BrokerTransportPort brokerTransport;

    @Mock
    private ObjectProvider<BrokerTransportPort> brokerProvider;

    private SimpleMeterRegistry meterRegistry;
    private Clock clock;

    @BeforeEach
    void setUp() {
        meterRegistry = new SimpleMeterRegistry();
        clock = Clock.fixed(FIXED_NOW, ZoneOffset.UTC);
        when(brokerProvider.getIfAvailable()).thenReturn(brokerTransport);
        when(store.sourceName()).thenReturn("postgres");
    }

    @Test
    @DisplayName("Deve publicar evento RABBITMQ com confirmação do broker e marcar PUBLISHED")
    void publishesRabbitEventAndMarksPublished() {
        UUID id = UUID.randomUUID();
        OutboxEnvelope env = new OutboxEnvelope(
                id, OutboxDestination.RABBITMQ, "rating.submitted",
                "com.toonlira.application.shared.event.RatingEvent",
                "{\"titleId\":\"t1\",\"userId\":\"u1\"}", 0, FIXED_NOW);
        when(store.claimDue(eq(FIXED_NOW), any(), eq(10))).thenReturn(List.of(env));

        OutboxRelayService service = new OutboxRelayService(
                List.of(store), brokerProvider, List.of(), clock, meterRegistry);

        int delivered = service.drainDue(store, 10);

        assertThat(delivered).isEqualTo(1);
        verify(brokerTransport).sendConfirmed(
                id, "rating.submitted", env.payloadType(), env.payloadJson());
        verify(store).markPublished(id, FIXED_NOW);
    }

    @Test
    @DisplayName("Deve reagendar com backoff exponencial quando broker falha e marcar FAILED no limite")
    void schedulesRetryWithExponentialBackoffOnBrokerFailure() {
        UUID id = UUID.randomUUID();
        OutboxEnvelope env = new OutboxEnvelope(
                id, OutboxDestination.RABBITMQ, "activity.chapter-read",
                "com.toonlira.application.shared.event.ChapterReadEvent",
                "{\"userId\":\"u1\"}", 2, FIXED_NOW);
        when(store.claimByIdIfDue(eq(id), eq(FIXED_NOW), any())).thenReturn(Optional.of(env));
        doThrow(new IllegalStateException("broker unreachable"))
                .when(brokerTransport).sendConfirmed(any(), any(), any(), any());

        OutboxRelayService service = new OutboxRelayService(
                List.of(store), brokerProvider, List.of(), clock, meterRegistry);

        service.relaySingleBestEffort(store, id);

        // attempts = 2 -> backoff = 5s * 2^2 = 20s; nextAttempt = 3
        verify(store, never()).markPublished(any(), any());
        verify(store).recordFailure(
                id, 3, FIXED_NOW.plusSeconds(20), OutboxRelayService.MAX_ATTEMPTS, "broker unreachable");
    }

    @Test
    @DisplayName("Deve despachar comando CROSS_DB para o handler correspondente")
    void dispatchesCrossDbEnvelopeToMatchingHandler() {
        UUID id = UUID.randomUUID();
        OutboxEnvelope env = new OutboxEnvelope(
                id, OutboxDestination.CROSS_DB, "crossdb.title.sync",
                "TitleRelationalSyncCommand", "{\"titleId\":\"t1\"}", 0, FIXED_NOW);
        when(store.claimDue(eq(FIXED_NOW), any(), eq(5))).thenReturn(List.of(env));

        AtomicReference<OutboxEnvelope> handled = new AtomicReference<>();
        CrossDbOutboxHandler handler = new CrossDbOutboxHandler() {
            @Override
            public boolean supports(String routingKey) {
                return "crossdb.title.sync".equals(routingKey);
            }

            @Override
            public void handle(OutboxEnvelope envelope) {
                handled.set(envelope);
            }
        };

        OutboxRelayService service = new OutboxRelayService(
                List.of(store), brokerProvider, List.of(handler), clock, meterRegistry);

        int delivered = service.drainDue(store, 5);

        assertThat(delivered).isEqualTo(1);
        assertThat(handled.get()).isEqualTo(env);
        verify(store).markPublished(id, FIXED_NOW);
    }
}
