package com.toonlira.infrastructure.scheduling;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.toonlira.application.social.port.SocialGraphPort;
import com.toonlira.application.user.port.AccountCleanupQueue;
import com.toonlira.application.user.usecase.ClearDeletedAccountMongoDataUseCase;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
@RequiredArgsConstructor
public class AccountCleanupJob {
    private static final int BATCH_SIZE = 50;
    private static final Duration RETRY_DELAY = Duration.ofMinutes(1);

    private final AccountCleanupQueue cleanupQueue;
    private final ClearDeletedAccountMongoDataUseCase clearMongoData;
    private final SocialGraphPort socialGraph;

    @Scheduled(fixedDelayString = "PT30S")
    public void drainQueue() {
        for (UUID userId : cleanupQueue.findDue(Instant.now(), BATCH_SIZE)) {
            try {
                // A remoção nos dois bancos é idempotente, inclusive entre réplicas.
                clearMongoData.execute(userId);
                socialGraph.removeUser(userId);
                cleanupQueue.complete(userId);
            } catch (RuntimeException e) {
                log.warn("Falha ao limpar dados de conta desativada. A limpeza será repetida.", e);
                cleanupQueue.retryAt(userId, Instant.now().plus(RETRY_DELAY));
            }
        }
    }
}
