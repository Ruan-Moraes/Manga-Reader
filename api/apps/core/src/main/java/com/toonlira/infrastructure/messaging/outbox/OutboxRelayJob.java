package com.toonlira.infrastructure.messaging.outbox;

import java.time.Duration;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Component
@Profile("!test")
@RequiredArgsConstructor
@Slf4j
public class OutboxRelayJob {
    private final OutboxRelayService relayService;

    @Value("${app.outbox.batch-size:100}")
    private int batchSize;

    @Value("${app.outbox.retention-days:7}")
    private int retentionDays;

    @Scheduled(fixedDelayString = "${app.outbox.poll-delay:PT5S}")
    public void pollDueEvents() {
        relayService.drainAllDue(batchSize);
    }

    @Scheduled(cron = "${app.outbox.cleanup-cron:0 30 3 * * *}")
    public void purgePublishedEvents() {
        int removed = relayService.purgePublishedOlderThan(Duration.ofDays(retentionDays));
        if (removed > 0) {
            log.info("Purged {} published outbox events older than {} days", removed, retentionDays);
        }
    }
}
