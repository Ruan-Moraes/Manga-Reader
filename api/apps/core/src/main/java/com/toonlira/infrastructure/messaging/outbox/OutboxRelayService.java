package com.toonlira.infrastructure.messaging.outbox;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;

import com.toonlira.application.shared.outbox.CrossDbOutboxHandler;
import com.toonlira.application.shared.outbox.OutboxDestination;
import com.toonlira.application.shared.outbox.OutboxEnvelope;

import io.micrometer.core.instrument.MeterRegistry;
import lombok.extern.slf4j.Slf4j;

@Service
@Slf4j
public class OutboxRelayService {
    static final Duration LEASE_DURATION = Duration.ofSeconds(60);
    static final Duration BASE_RETRY_DELAY = Duration.ofSeconds(5);
    static final Duration MAX_RETRY_DELAY = Duration.ofMinutes(15);
    static final int MAX_ATTEMPTS = 10;

    private final List<OutboxStore> stores;
    private final BrokerTransportPort brokerTransport;
    private final List<CrossDbOutboxHandler> crossDbHandlers;
    private final Clock clock;
    private final MeterRegistry meterRegistry;

    public OutboxRelayService(
            List<OutboxStore> stores,
            ObjectProvider<BrokerTransportPort> brokerTransportProvider,
            List<CrossDbOutboxHandler> crossDbHandlers,
            Clock clock,
            MeterRegistry meterRegistry) {
        this.stores = stores;
        this.brokerTransport = brokerTransportProvider.getIfAvailable();
        this.crossDbHandlers = crossDbHandlers;
        this.clock = clock;
        this.meterRegistry = meterRegistry;
    }

    public void relaySingleBestEffort(OutboxStore store, UUID eventId) {
        Instant now = clock.instant();
        try {
            store.claimByIdIfDue(eventId, now, now.plus(LEASE_DURATION))
                    .ifPresent(claimed -> dispatchClaimed(store, claimed));
        } catch (RuntimeException e) {
            log.warn("Best-effort immediate relay skipped for outbox event {} in {}; background relay will retry.",
                    eventId, store.sourceName(), e);
        }
    }

    public int drainDue(OutboxStore store, int batchSize) {
        Instant now = clock.instant();
        List<OutboxEnvelope> claimedBatch = store.claimDue(now, now.plus(LEASE_DURATION), batchSize);
        int delivered = 0;
        for (OutboxEnvelope claimed : claimedBatch) {
            if (dispatchClaimed(store, claimed)) {
                delivered++;
            }
        }
        return delivered;
    }

    public int drainAllDue(int batchSize) {
        int total = 0;
        for (OutboxStore store : stores) {
            try {
                total += drainDue(store, batchSize);
            } catch (RuntimeException e) {
                log.warn("Outbox drain iteration failed for store {}", store.sourceName(), e);
            }
        }
        return total;
    }

    public int purgePublishedOlderThan(Duration retention) {
        Instant cutoff = clock.instant().minus(retention);
        int purged = 0;
        for (OutboxStore store : stores) {
            purged += store.purgePublishedBefore(cutoff);
        }
        return purged;
    }

    private boolean dispatchClaimed(OutboxStore store, OutboxEnvelope envelope) {
        try {
            if (envelope.destination() == OutboxDestination.RABBITMQ) {
                if (brokerTransport == null) {
                    throw new IllegalStateException("No BrokerTransportPort available to deliver RABBITMQ outbox event");
                }
                brokerTransport.sendConfirmed(
                        envelope.id(), envelope.routingKey(), envelope.payloadType(), envelope.payloadJson());
            } else {
                dispatchCrossDb(envelope);
            }
            store.markPublished(envelope.id(), clock.instant());
            recordMetric(store.sourceName(), envelope.destination(), "published");
            return true;
        } catch (RuntimeException e) {
            int nextAttempt = envelope.attempts() + 1;
            Instant nextAttemptAt = clock.instant().plus(computeBackoff(envelope.attempts()));
            store.recordFailure(envelope.id(), nextAttempt, nextAttemptAt, MAX_ATTEMPTS, e.getMessage());
            recordMetric(store.sourceName(), envelope.destination(),
                    nextAttempt >= MAX_ATTEMPTS ? "exhausted" : "retry");
            log.warn("Outbox delivery failed (attempt {}/{}) for event {} [{}] from {}",
                    nextAttempt, MAX_ATTEMPTS, envelope.id(), envelope.routingKey(), store.sourceName(), e);
            return false;
        }
    }

    private void dispatchCrossDb(OutboxEnvelope envelope) {
        CrossDbOutboxHandler handler = crossDbHandlers.stream()
                .filter(candidate -> candidate.supports(envelope.routingKey()))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException(
                        "No CrossDbOutboxHandler registered for routingKey=" + envelope.routingKey()));
        handler.handle(envelope);
    }

    static Duration computeBackoff(int previousAttempts) {
        int shift = Math.min(previousAttempts, 10);
        long delaySeconds = BASE_RETRY_DELAY.toSeconds() * (1L << shift);
        return Duration.ofSeconds(Math.min(delaySeconds, MAX_RETRY_DELAY.toSeconds()));
    }

    private void recordMetric(String store, OutboxDestination destination, String result) {
        meterRegistry.counter("toonlira.outbox.relay",
                "store", store,
                "destination", destination.name(),
                "result", result).increment();
    }
}
